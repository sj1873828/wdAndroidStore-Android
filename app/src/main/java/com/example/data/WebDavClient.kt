package com.example.data

import com.example.model.DavEntry
import com.example.model.ServerSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.Challenge
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okio.BufferedSink
import okio.source
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class WebDavClient private constructor(
    baseClient: OkHttpClient?,
    initialSettings: ServerSettings
) {

    constructor() : this(baseClient = null, initialSettings = ServerSettings())

    private val currentSettings = AtomicReference(initialSettings)
    private val nonceCounter = AtomicInteger(1)
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val inMemoryCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val hostCookies = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(hostCookies) {
                cookies.forEach { cookie ->
                    hostCookies.removeAll { it.name == cookie.name && it.matches(url) }
                    hostCookies.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val hostCookies = cookieStore[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            return synchronized(hostCookies) {
                hostCookies.removeAll { it.expiresAt < now }
                hostCookies.filter { it.matches(url) }
            }
        }
    }

    val okHttpClient: OkHttpClient = (baseClient?.newBuilder()?.apply {
        interceptors().clear()
    } ?: OkHttpClient.Builder()
        .cookieJar(inMemoryCookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true))
        .addInterceptor { chain ->
            val settings = currentSettings.get()
            val req = chain.request()
            val hasCredentials = settings.username.isNotBlank() || settings.password.isNotBlank()
            if (hasCredentials && req.header("Authorization") == null) {
                val basic = Credentials.basic(settings.username, settings.password, Charsets.UTF_8)
                chain.proceed(req.newBuilder().header("Authorization", basic).build())
            } else {
                chain.proceed(req)
            }
        }
        .authenticator(object : Authenticator {
            override fun authenticate(route: Route?, response: Response): Request? {
                // Prevent infinite auth retry loops while still allowing auth after redirects
                if (prior401Count(response) >= 2) return null

                val settings = currentSettings.get()
                val existingAuth = response.request.header("Authorization")
                val parsedChallenges = response.challenges()
                val rawChallenges = response.headers("WWW-Authenticate")

                val digestChallenge = parsedChallenges.firstOrNull {
                    it.scheme.equals("Digest", ignoreCase = true)
                }
                val rawDigestHeader = rawChallenges.firstOrNull {
                    it.trim().startsWith("Digest ", ignoreCase = true)
                }
                if ((digestChallenge != null || rawDigestHeader != null) &&
                    (existingAuth == null || !existingAuth.startsWith("Digest ", ignoreCase = true))
                ) {
                    val authValue = buildDigestHeader(
                        challenge = digestChallenge,
                        rawDigestHeader = rawDigestHeader,
                        method = response.request.method,
                        uri = response.request.url.encodedPath +
                            (response.request.url.encodedQuery?.let { "?$it" } ?: ""),
                        username = settings.username,
                        password = settings.password
                    )
                    if (authValue != null) {
                        return response.request.newBuilder()
                            .header("Authorization", authValue)
                            .build()
                    }
                }

                // Answer Basic challenges when no Authorization header was sent yet
                // (e.g. after redirects or servers requiring explicit empty Basic ":" auth)
                val hasBasicChallenge = parsedChallenges.any {
                    it.scheme.equals("Basic", ignoreCase = true)
                } || rawChallenges.any {
                    it.trim().startsWith("Basic", ignoreCase = true)
                }
                if (hasBasicChallenge && existingAuth == null) {
                    val basic = Credentials.basic(settings.username, settings.password, Charsets.UTF_8)
                    return response.request.newBuilder()
                        .header("Authorization", basic)
                        .build()
                }

                return null
            }
        })
        .build()

    fun updateSettings(settings: ServerSettings) {
        currentSettings.set(settings)
    }

    fun withSettings(settings: ServerSettings): WebDavClient {
        val current = currentSettings.get()
        if (current.username == settings.username && current.password == settings.password) {
            return this
        }
        return WebDavClient(baseClient = okHttpClient, initialSettings = settings)
    }

    fun reconnect() {
        runCatching {
            okHttpClient.connectionPool.evictAll()
        }
    }

    suspend fun testConnection(settings: ServerSettings): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            updateSettings(settings)
            val entries = propfind(settings.normalizedBaseUrl)
            entries.size
        }
    }

    suspend fun propfind(url: String): List<DavEntry> = withContext(Dispatchers.IO) {
        val propfindXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:propfind xmlns:D="DAV:">
              <D:prop>
                <D:resourcetype/>
                <D:getlastmodified/>
                <D:getcontentlength/>
              </D:prop>
            </D:propfind>
        """.trimIndent()

        val request = Request.Builder()
            .url(url)
            .method("PROPFIND", propfindXml.toRequestBody("application/xml; charset=utf-8".toMediaType()))
            .header("Depth", "1")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 207) {
                throw IOException(formatWebDavError("PROPFIND", url, response))
            }
            val body = response.body?.string() ?: ""
            parsePropfindXml(body, url)
        }
    }

    suspend fun mkcol(url: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .method("MKCOL", null)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            // 200, 201, 204 = created; 405 = already exists; 301 = exists without slash
            if (!response.isSuccessful && response.code != 405 && response.code != 301) {
                throw IOException(formatWebDavError("MKCOL", url, response))
            }
        }
    }

    suspend fun putBytes(url: String, bytes: ByteArray, contentType: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .put(bytes.toRequestBody(contentType.toMediaType()))
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(formatWebDavError("PUT", url, response))
            }
        }
    }

    suspend fun putFileStreaming(
        url: String,
        file: File,
        contentType: String,
        onProgress: (Long, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val total = file.length()
        val job = coroutineContext[Job]
        val body = object : RequestBody() {
            override fun contentType() = contentType.toMediaType()
            override fun contentLength() = total
            override fun writeTo(sink: BufferedSink) {
                file.source().use { source ->
                    var uploaded = 0L
                    val buffer = okio.Buffer()
                    var read: Long
                    while (source.read(buffer, 32 * 1024L).also { read = it } != -1L) {
                        if (job?.isCancelled == true) {
                            throw CancellationException("Subida cancelada")
                        }
                        sink.write(buffer, read)
                        uploaded += read
                        onProgress(uploaded, total)
                    }
                }
            }
        }
        val request = Request.Builder()
            .url(url)
            .put(body)
            .build()

        executeCancellable(okHttpClient.newCall(request)) { response ->
            if (!response.isSuccessful) {
                throw IOException(formatWebDavError("subir archivo", url, response))
            }
        }
    }

    suspend fun getText(url: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        executeCancellable(okHttpClient.newCall(request)) { response ->
            if (response.code == 404) return@executeCancellable null
            if (!response.isSuccessful) {
                throw IOException("Error WebDAV GET (${response.code}): ${response.message}")
            }
            response.body?.string() ?: ""
        }
    }

    suspend fun downloadToOutputStream(
        url: String,
        outputProvider: suspend () -> OutputStream,
        onProgress: (Long, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        val job = coroutineContext[Job]
        executeCancellable(okHttpClient.newCall(request)) { response ->
            if (!response.isSuccessful) {
                throw IOException("Error al descargar (${response.code}): ${response.message}")
            }
            val body = response.body ?: throw IOException("Respuesta vacía del servidor")
            val total = body.contentLength()
            body.byteStream().use { input ->
                outputProvider().use { output ->
                    copyStream(input, output, total, job, onProgress)
                }
            }
        }
    }

    suspend fun move(sourceUrl: String, destUrl: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(sourceUrl)
            .method("MOVE", null)
            .header("Destination", destUrl)
            .header("Overwrite", "T")
            .build()
        executeCancellable(okHttpClient.newCall(request)) { response ->
            response.isSuccessful
        }
    }

    suspend fun delete(url: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .delete()
            .build()
        executeCancellable(okHttpClient.newCall(request)) { response ->
            if (!response.isSuccessful && response.code != 404) {
                throw IOException("Error WebDAV DELETE (${response.code}): ${response.message}")
            }
        }
    }

    private suspend inline fun <T> executeCancellable(
        call: Call,
        crossinline block: suspend (Response) -> T
    ): T {
        val job = kotlin.coroutines.coroutineContext[Job]
        val handle = job?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        return try {
            job?.ensureActive()
            call.execute().use { response ->
                job?.ensureActive()
                block(response)
            }
        } finally {
            handle?.dispose()
        }
    }

    private fun copyStream(
        input: InputStream,
        output: OutputStream,
        total: Long,
        job: Job?,
        onProgress: (Long, Long) -> Unit
    ) {
        val buffer = ByteArray(32 * 1024)
        var downloaded = 0L
        var lastEmit = 0L
        while (true) {
            if (job?.isCancelled == true) {
                throw CancellationException("Transferencia cancelada")
            }
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloaded += read
            if (downloaded - lastEmit >= 64 * 1024 || downloaded == total) {
                lastEmit = downloaded
                onProgress(downloaded, total)
            }
        }
        output.flush()
        onProgress(downloaded, total)
    }

    private fun parsePropfindXml(xml: String, baseUrl: String): List<DavEntry> {
        if (xml.isBlank()) return emptyList()
        val baseUri = URI(baseUrl)
        val basePath = decodePath(baseUri.rawPath ?: "/").trimEnd('/')
        val results = mutableListOf<DavEntry>()

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inResponse = false
        var href: String? = null
        var isCollection = false
        var lastModified: String? = null
        var contentLength: String? = null
        var currentTag: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT)
                    currentTag = tag
                    when (tag) {
                        "response" -> {
                            inResponse = true
                            href = null
                            isCollection = false
                            lastModified = null
                            contentLength = null
                        }
                        "collection" -> if (inResponse) isCollection = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inResponse) {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when (currentTag) {
                                "href" -> href = (href ?: "") + text
                                "getlastmodified" -> lastModified = text
                                "getcontentlength" -> contentLength = text
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT)
                    currentTag = null
                    if (tag == "response" && inResponse) {
                        inResponse = false
                        val rawHref = href
                        if (!rawHref.isNullOrBlank()) {
                            runCatching {
                                val resolvedUri = baseUri.resolve(rawHref)
                                val entryPath = decodePath(resolvedUri.rawPath ?: "/").trimEnd('/')
                                if (entryPath != basePath && entryPath.isNotEmpty()) {
                                    val entryName = entryPath.substringAfterLast('/')
                                    val isDir = isCollection || rawHref.endsWith("/")
                                    val normalizedUrl = resolvedUri.toString().let { u ->
                                        if (isDir && !u.endsWith("/")) "$u/" else u
                                    }
                                    results.add(
                                        DavEntry(
                                            name = entryName,
                                            url = normalizedUrl,
                                            isDir = isDir,
                                            lastModifiedMillis = parseHttpDate(lastModified),
                                            sizeBytes = contentLength?.toLongOrNull() ?: 0L
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun decodePath(rawPath: String): String {
        return runCatching { URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8") }
            .getOrDefault(rawPath)
    }

    private fun parseHttpDate(dateStr: String?): Long {
        if (dateStr.isNullOrBlank()) return 0L
        val formats = arrayOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEEE, dd-MMM-yy HH:mm:ss zzz",
            "EEE MMM d HH:mm:ss yyyy",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                }
                sdf.parse(dateStr)?.time?.let { return it }
            }
        }
        return 0L
    }

    private fun formatWebDavError(operation: String, url: String, response: Response): String {
        val wwwAuth = response.header("WWW-Authenticate")?.takeIf { it.isNotBlank() }
        val baseMsg = "Error WebDAV $operation (${response.code})"
        val msgDetail = response.message.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
        return if (response.code == 401 || response.code == 403) {
            val schemeInfo = wwwAuth?.let { " [$it]" }.orEmpty()
            "$baseMsg en $url$msgDetail$schemeInfo"
        } else {
            "$baseMsg$msgDetail"
        }
    }

    private fun prior401Count(response: Response): Int {
        var count = 0
        var cur: Response? = response
        while (cur != null) {
            if (cur.code == 401) count++
            cur = cur.priorResponse
        }
        return count
    }

    private fun buildDigestHeader(
        challenge: Challenge?,
        rawDigestHeader: String?,
        method: String,
        uri: String,
        username: String,
        password: String
    ): String? {
        val params = mutableMapOf<String, String>()
        challenge?.authParams?.forEach { (k, v) ->
            if (!k.isNullOrBlank()) params[k.lowercase(Locale.ROOT)] = v
        }
        if (params["realm"].isNullOrBlank() && challenge?.realm != null) {
            params["realm"] = challenge.realm!!
        }
        if (rawDigestHeader != null && (params["realm"].isNullOrBlank() || params["nonce"].isNullOrBlank())) {
            val regex = Regex("""(\w+)=("([^"]*)"|([^,\s]+))""")
            for (match in regex.findAll(rawDigestHeader)) {
                val k = match.groupValues[1].lowercase(Locale.ROOT)
                val v = match.groupValues[3].ifEmpty { match.groupValues[4] }
                params.putIfAbsent(k, v)
            }
        }
        val realm = params["realm"] ?: return null
        val nonce = params["nonce"] ?: return null
        val qop = params["qop"]?.split(",")?.map { it.trim() }?.firstOrNull { it == "auth" }
        val opaque = params["opaque"]
        val algo = params["algorithm"] ?: "MD5"
        val hashAlg = if (algo.contains("SHA-256", ignoreCase = true)) "SHA-256" else "MD5"

        val ha1 = mdHash("$username:$realm:$password", hashAlg)
        val ha2 = mdHash("$method:$uri", hashAlg)
        val nc = String.format(Locale.US, "%08x", nonceCounter.getAndIncrement())
        val cnonce = mdHash("${System.nanoTime()}:$nc", "MD5").take(16)

        val responseHash = if (qop != null) {
            mdHash("$ha1:$nonce:$nc:$cnonce:$qop:$ha2", hashAlg)
        } else {
            mdHash("$ha1:$nonce:$ha2", hashAlg)
        }

        val sb = StringBuilder()
        sb.append("""Digest username="$username", realm="$realm", nonce="$nonce", uri="$uri", response="$responseHash"""")
        if (qop != null) {
            sb.append(""", qop=$qop, nc=$nc, cnonce="$cnonce"""")
        }
        if (opaque != null) {
            sb.append(""", opaque="$opaque"""")
        }
        sb.append(""", algorithm=$algo""")
        return sb.toString()
    }

    private fun mdHash(input: String, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
