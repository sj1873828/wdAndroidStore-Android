package com.example.data

import android.content.Context
import android.os.Build
import android.text.Html
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.RepoApkAsset
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoConfig
import com.example.model.RepoVersionCompareUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.zip.ZipInputStream

data class RepoSyncResult(
    val apps: List<RepoApp>,
    val syncedRepoCounts: Map<String, Int>,
    val repoDescriptions: Map<String, String>,
    val failedRepos: List<Pair<String, String>>,
    val gitHubProjectsMetadata: Map<String, GitHubRepoProject> = emptyMap(),
    val targetSourceId: String? = null
)

class FdroidRepoRepository(
    private val context: Context,
    private val gitHubApiBaseUrl: String = "https://api.github.com"
) {

    val publicHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cacheFile: File
        get() = File(context.filesDir, "fdroid_repo_cache.json")

    suspend fun loadCachedApps(
        enabledRepos: List<RepoConfig>,
        enabledGitHubRepos: List<GitHubRepoProject> = emptyList()
    ): List<RepoApp> = withContext(Dispatchers.IO) {
        val file = cacheFile
        if (!file.exists() || file.length() == 0L) return@withContext emptyList()
        val enabledIds = buildSet {
            enabledRepos.filter { it.enabled }.forEach { add(it.id) }
            enabledGitHubRepos.filter { it.enabled }.forEach { add(it.repoId) }
        }
        runCatching {
            val loaded = mutableListOf<RepoApp>()
            JsonReader(InputStreamReader(BufferedInputStream(FileInputStream(file)), Charsets.UTF_8)).use { reader ->
                reader.beginArray()
                while (reader.hasNext()) {
                    val app = readCachedRepoApp(reader)
                    if (app != null && app.repoId in enabledIds) {
                        loaded.add(app)
                    }
                }
                reader.endArray()
            }
            loaded
        }.getOrDefault(emptyList())
    }

    suspend fun saveCachedApps(apps: List<RepoApp>) = withContext(Dispatchers.IO) {
        val tmp = File(context.filesDir, "fdroid_repo_cache.json.tmp")
        runCatching {
            JsonWriter(OutputStreamWriter(BufferedOutputStream(FileOutputStream(tmp)), Charsets.UTF_8)).use { writer ->
                writer.beginArray()
                for (app in apps) {
                    writeCachedRepoApp(writer, app)
                }
                writer.endArray()
            }
            if (cacheFile.exists()) cacheFile.delete()
            tmp.renameTo(cacheFile)
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    suspend fun removeRepoFromCache(
        repoId: String,
        currentRepos: List<RepoConfig>,
        enabledGitHubRepos: List<GitHubRepoProject> = emptyList()
    ): List<RepoApp> {
        val allCached = loadAllCachedIgnoringEnabled()
        val filtered = allCached.filterNot { it.repoId == repoId }
        saveCachedApps(filtered)
        val enabledIds = buildSet {
            currentRepos.filter { it.enabled && it.id != repoId }.forEach { add(it.id) }
            enabledGitHubRepos.filter { it.enabled && it.repoId != repoId }.forEach { add(it.repoId) }
        }
        return filtered.filter { it.repoId in enabledIds }
    }

    private suspend fun loadAllCachedIgnoringEnabled(): List<RepoApp> = withContext(Dispatchers.IO) {
        val file = cacheFile
        if (!file.exists() || file.length() == 0L) return@withContext emptyList()
        runCatching {
            val loaded = mutableListOf<RepoApp>()
            JsonReader(InputStreamReader(BufferedInputStream(FileInputStream(file)), Charsets.UTF_8)).use { reader ->
                reader.beginArray()
                while (reader.hasNext()) {
                    readCachedRepoApp(reader)?.let { loaded.add(it) }
                }
                reader.endArray()
            }
            loaded
        }.getOrDefault(emptyList())
    }

    suspend fun syncRepositories(
        repos: List<RepoConfig>,
        gitHubProjects: List<GitHubRepoProject> = emptyList(),
        targetSourceId: String? = null,
        onProgress: (percent: Int, statusText: String) -> Unit
    ): RepoSyncResult = coroutineScope {
        val allEnabledFdroid = repos.filter { it.enabled }
        val allEnabledGitHub = gitHubProjects.filter { it.enabled }

        val enabled = when (targetSourceId) {
            null -> allEnabledFdroid
            GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> emptyList()
            else -> allEnabledFdroid.filter { it.id == targetSourceId }
        }
        val enabledGitHub = when (targetSourceId) {
            null -> allEnabledGitHub
            GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> allEnabledGitHub
            else -> allEnabledGitHub.filter { it.repoId == targetSourceId }
        }

        val existingCache = loadAllCachedIgnoringEnabled().groupBy { it.repoId }
        val totalSources = enabled.size + enabledGitHub.size
        if (totalSources == 0) {
            if (targetSourceId == null) {
                saveCachedApps(emptyList())
                onProgress(100, "Sin repositorios activos")
                return@coroutineScope RepoSyncResult(
                    apps = emptyList(),
                    syncedRepoCounts = emptyMap(),
                    repoDescriptions = emptyMap(),
                    failedRepos = emptyList(),
                    targetSourceId = targetSourceId
                )
            } else {
                val allEnabledIds = buildSet {
                    allEnabledFdroid.forEach { add(it.id) }
                    allEnabledGitHub.forEach { add(it.repoId) }
                }
                val preservedEnabled = existingCache.filterKeys { it in allEnabledIds }.values.flatten()
                onProgress(100, "Sin repositorios seleccionados para sincronizar")
                return@coroutineScope RepoSyncResult(
                    apps = preservedEnabled,
                    syncedRepoCounts = emptyMap(),
                    repoDescriptions = emptyMap(),
                    failedRepos = emptyList(),
                    targetSourceId = targetSourceId
                )
            }
        }

        val syncedCounts = mutableMapOf<String, Int>()
        val repoDescriptions = mutableMapOf<String, String>()
        val updatedGitHubMeta = mutableMapOf<String, GitHubRepoProject>()
        val failed = mutableListOf<Pair<String, String>>()
        val allResultApps = mutableListOf<RepoApp>()

        val sourcePercents = AtomicIntegerArray(totalSources)
        val publishOverall: (String) -> Unit = { label ->
            var sum = 0
            for (i in 0 until totalSources) {
                sum += sourcePercents.get(i)
            }
            val overall = (sum * 95 / (totalSources * 100)).coerceIn(1, 95)
            onProgress(overall, label)
        }

        onProgress(1, "Conectando con $totalSources repositorio(s)…")

        val fdroidDeferred = enabled.mapIndexed { index, repo ->
            async(Dispatchers.IO) {
                onProgress(1, "Sincronizando ${repo.name}…")
                runCatching {
                    fetchSingleRepository(repo) { repoPct, phase ->
                        val clamped = repoPct.coerceIn(0, 100)
                        val prev = sourcePercents.get(index)
                        if (clamped > prev) {
                            sourcePercents.set(index, clamped)
                            publishOverall("${repo.name}: $phase")
                        }
                    }
                }.also {
                    sourcePercents.set(index, 100)
                    publishOverall("${repo.name} procesado")
                }
            }
        }

        val githubOffset = enabled.size
        val githubDeferred = enabledGitHub.mapIndexed { index, project ->
            val slot = githubOffset + index
            async(Dispatchers.IO) {
                onProgress(1, "Sincronizando ${project.displayRepoName}…")
                runCatching {
                    fetchSingleGitHubRepo(project) { repoPct, phase ->
                        val clamped = repoPct.coerceIn(0, 100)
                        val prev = sourcePercents.get(slot)
                        if (clamped > prev) {
                            sourcePercents.set(slot, clamped)
                            publishOverall("${project.displayRepoName}: $phase")
                        }
                    }
                }.also {
                    sourcePercents.set(slot, 100)
                    publishOverall("${project.displayRepoName} procesado")
                }
            }
        }

        val fdroidResults = fdroidDeferred.awaitAll()
        val githubResults = githubDeferred.awaitAll()

        enabled.forEachIndexed { index, repo ->
            val res = fdroidResults[index]
            res.onSuccess { (apps, desc) ->
                syncedCounts[repo.id] = apps.size
                if (!desc.isNullOrBlank()) repoDescriptions[repo.id] = desc
                allResultApps.addAll(apps)
            }.onFailure { err ->
                failed.add(repo.name to (err.message ?: "Error de red"))
                existingCache[repo.id]?.let { cached -> allResultApps.addAll(cached) }
            }
        }

        enabledGitHub.forEachIndexed { index, project ->
            val res = githubResults[index]
            res.onSuccess { (apps, updatedProj) ->
                syncedCounts[project.repoId] = apps.size
                updatedGitHubMeta[project.id] = updatedProj
                allResultApps.addAll(apps)
            }.onFailure { err ->
                failed.add(project.displayRepoName to (err.message ?: "Error de GitHub"))
                existingCache[project.repoId]?.let { cached -> allResultApps.addAll(cached) }
            }
        }

        val syncedIds = buildSet {
            enabled.forEach { add(it.id) }
            enabledGitHub.forEach { add(it.repoId) }
        }
        val untouchedEnabledIds = buildSet {
            allEnabledFdroid.filter { it.id !in syncedIds }.forEach { add(it.id) }
            allEnabledGitHub.filter { it.repoId !in syncedIds }.forEach { add(it.repoId) }
        }
        val preservedUntouchedEnabled = existingCache
            .filterKeys { it in untouchedEnabledIds }
            .values
            .flatten()
        val mergedEnabledApps = allResultApps + preservedUntouchedEnabled

        onProgress(96, "Guardando caché de ${mergedEnabledApps.size} apps…")

        val disabledIds = buildSet {
            repos.filter { !it.enabled }.forEach { add(it.id) }
            gitHubProjects.filter { !it.enabled }.forEach { add(it.repoId) }
        }
        val preservedDisabled = existingCache.filterKeys { it in disabledIds }.values.flatten()
        saveCachedApps(mergedEnabledApps + preservedDisabled)

        onProgress(100, "Sincronización completada")

        RepoSyncResult(
            apps = mergedEnabledApps,
            syncedRepoCounts = syncedCounts,
            repoDescriptions = repoDescriptions,
            failedRepos = failed,
            gitHubProjectsMetadata = updatedGitHubMeta,
            targetSourceId = targetSourceId
        )
    }

    internal fun fetchSingleGitHubRepo(
        project: GitHubRepoProject,
        onRepoProgress: (Int, String) -> Unit
    ): Pair<List<RepoApp>, GitHubRepoProject> {
        val apiBase = gitHubApiBaseUrl.trimEnd('/')
        val releasesUrl = "$apiBase/repos/${project.owner}/${project.repo}/releases?per_page=10"
        val request = Request.Builder()
            .url(releasesUrl)
            .header("User-Agent", "wdAndroidStore/1.0 (Obtainium-compatible)")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()

        onRepoProgress(15, "Consultando releases en GitHub")

        publicHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub HTTP ${response.code}")
            }
            val rawBody = response.body?.string().orEmpty()
            if (rawBody.isBlank()) {
                throw IOException("Respuesta vacía de GitHub")
            }
            onRepoProgress(65, "Procesando APKs de GitHub")
            val releasesArray = JSONArray(rawBody)
            val versions = mutableListOf<RepoAppVersion>()
            var latestTag = project.latestVersionTag
            var latestSummary = ""
            var latestDescription = project.description
            var avatarIcon = project.iconUrl ?: "https://github.com/${project.owner}.png?size=128"
            var authorName = project.owner
            var earliestAdded = Long.MAX_VALUE
            var newestUpdated = 0L

            for (i in 0 until releasesArray.length()) {
                val rel = releasesArray.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue

                val assetsArr = rel.optJSONArray("assets") ?: continue
                val sortedApkAssets = collectSortedApkAssetsForDevice(assetsArr)
                val primaryApkAsset = sortedApkAssets.firstOrNull() ?: continue

                val tagName = rel.optString("tag_name", "").trim()
                val releaseTitle = rel.optString("name", "").trim()
                val rawVersion = RepoVersionCompareUtil.cleanVersionTag(
                    tagName.ifBlank { releaseTitle.ifBlank { primaryApkAsset.fileName } }
                )
                val publishedMillis = parseIsoDateMillis(
                    rel.optString("published_at", "").ifBlank { rel.optString("created_at", "") }
                )
                if (publishedMillis > 0L) {
                    earliestAdded = minOf(earliestAdded, publishedMillis)
                    newestUpdated = maxOf(newestUpdated, publishedMillis)
                }

                val relAuthor = rel.optJSONObject("author")
                val relAvatar = relAuthor?.optString("avatar_url", "")?.trim().orEmpty()
                if (relAvatar.isNotBlank() && avatarIcon.isNullOrBlank()) {
                    avatarIcon = relAvatar
                }
                val relAuthorLogin = relAuthor?.optString("login", "")?.trim().orEmpty()
                if (relAuthorLogin.isNotBlank() && authorName == project.owner) {
                    authorName = relAuthorLogin
                }

                val relBody = cleanGitHubMarkdown(rel.optString("body", ""))
                if (i == 0 || versions.isEmpty()) {
                    latestTag = tagName.ifBlank { rawVersion }
                    latestSummary = releaseTitle.ifBlank { "Release $rawVersion desde GitHub" }
                    if (relBody.isNotBlank()) {
                        latestDescription = relBody
                    }
                }

                versions.add(
                    RepoAppVersion(
                        versionName = rawVersion,
                        versionCode = RepoVersionCompareUtil.syntheticVersionCodeFromTag(rawVersion),
                        apkName = primaryApkAsset.fileName,
                        apkUrl = primaryApkAsset.downloadUrl,
                        sizeBytes = primaryApkAsset.sizeBytes,
                        addedMillis = publishedMillis,
                        minSdk = 0,
                        targetSdk = 0,
                        permissions = emptyList(),
                        hash = primaryApkAsset.sha256,
                        nativeCode = emptyList(),
                        signerSha256 = project.knownSignerSha256,
                        isSyntheticVersionCode = true,
                        apkAssets = sortedApkAssets
                    )
                )
            }

            if (versions.isEmpty()) {
                throw IOException("Sin archivos .apk en las releases de ${project.owner}/${project.repo}")
            }

            val sortedVersions = versions.sortedWith { a, b ->
                val cmp = RepoVersionCompareUtil.compareVersionNames(b.versionName, a.versionName)
                if (cmp != 0) cmp else b.addedMillis.compareTo(a.addedMillis)
            }
            val latest = sortedVersions.first()
            val effectivePkg = project.knownPackageName.ifBlank {
                "github.${project.owner.lowercase(Locale.ROOT)}.${project.repo.lowercase(Locale.ROOT)}"
            }
            val app = RepoApp(
                key = "${project.repoId}::$effectivePkg",
                repoId = project.repoId,
                repoName = project.displayRepoName,
                repoBaseUrl = project.url,
                packageName = effectivePkg,
                name = project.name.ifBlank { project.repo },
                summary = latestSummary.ifBlank { "Instalación directa desde GitHub (${project.owner}/${project.repo})" },
                description = latestDescription.ifBlank { "Proyecto de GitHub: ${project.url}" },
                iconUrl = avatarIcon,
                fallbackIconUrl = "https://github.com/${project.owner}.png?size=128",
                authorName = authorName,
                license = "GitHub Release",
                categories = listOf("GitHub"),
                addedMillis = if (earliestAdded != Long.MAX_VALUE) earliestAdded else project.addedAtMillis,
                lastUpdatedMillis = maxOf(newestUpdated, latest.addedMillis),
                sourceCodeUrl = project.url,
                webSiteUrl = project.url,
                issueTrackerUrl = "${project.url}/issues",
                changelogUrl = "${project.url}/releases",
                donateUrl = "",
                screenshots = emptyList(),
                versions = sortedVersions,
                latest = latest
            )
            val updatedProject = project.copy(
                lastSyncedMillis = System.currentTimeMillis(),
                latestVersionTag = latestTag,
                iconUrl = avatarIcon,
                description = latestDescription
            )
            onRepoProgress(100, "Completado")
            return listOf(app) to updatedProject
        }
    }

    private fun collectSortedApkAssetsForDevice(assetsArr: JSONArray): List<RepoApkAsset> {
        val candidates = mutableListOf<RepoApkAsset>()
        for (i in 0 until assetsArr.length()) {
            val a = assetsArr.optJSONObject(i) ?: continue
            val name = a.optString("name", "").trim()
            val url = a.optString("browser_download_url", "").trim()
            if (url.isBlank()) continue
            if (!name.endsWith(".apk", ignoreCase = true) && !url.endsWith(".apk", ignoreCase = true)) {
                continue
            }
            val size = a.optLong("size", 0L)
            val digest = a.optString("digest", "").removePrefix("sha256:").trim()
            candidates.add(
                RepoApkAsset(
                    fileName = name.ifBlank { url.substringAfterLast('/') },
                    downloadUrl = url,
                    sizeBytes = size,
                    sha256 = digest
                )
            )
        }
        if (candidates.size <= 1) return candidates

        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        fun scoreAsset(name: String): Int {
            val lower = name.lowercase(Locale.ROOT)
            var score = 0
            if (lower.contains("debug") || lower.contains("unsigned")) score -= 100
            if (lower.contains("universal") || lower.contains("allabi") || lower.contains("-all")) score += 20
            val primaryAbi = supportedAbis.firstOrNull()?.lowercase(Locale.ROOT)
            if (primaryAbi == "arm64-v8a" && (lower.contains("arm64") || lower.contains("aarch64"))) score += 80
            if (primaryAbi == "armeabi-v7a" && (lower.contains("armeabi") || lower.contains("armv7"))) score += 80
            if (primaryAbi == "x86_64" && (lower.contains("x86_64") || lower.contains("x64"))) score += 80
            if (primaryAbi == "x86" && lower.contains("x86") && !lower.contains("x86_64")) score += 80
            val mentionsAnyAbi = lower.contains("arm64") || lower.contains("aarch64") ||
                lower.contains("armeabi") || lower.contains("armv7") ||
                lower.contains("x86_64") || lower.contains("x86")
            if (!mentionsAnyAbi) score += 15
            return score
        }

        return candidates.sortedByDescending { scoreAsset(it.fileName) }
    }

    private fun parseIsoDateMillis(raw: String): Long {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(cleaned)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun cleanGitHubMarkdown(raw: String): String {
        return raw
            .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
            .replace(Regex("#{1,6}\\s*"), "")
            .replace("**", "")
            .replace("__", "")
            .trim()
    }

    private fun fetchSingleRepository(
        repo: RepoConfig,
        onRepoProgress: (Int, String) -> Unit
    ): Pair<List<RepoApp>, String?> {
        val base = repo.normalizedBaseUrl
        // 1. Try index-v1.jar first (compact ZIP supported by F-Droid, IzzyOnDroid, and standard fdroidserver repos)
        val v1Url = "$base/index-v1.jar"
        val v1Request = Request.Builder()
            .url(v1Url)
            .header("User-Agent", "wdAndroidStore/1.0 (F-Droid compatible)")
            .get()
            .build()

        onRepoProgress(5, "Conectando")

        return try {
            publicHttpClient.newCall(v1Request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body ?: throw IOException("Respuesta vacía")
                    val totalBytes = body.contentLength()
                    onRepoProgress(10, "Descargando índice")
                    val countingStream = ProgressInputStream(
                        BufferedInputStream(body.byteStream(), 32 * 1024),
                        totalBytes = totalBytes
                    ) { pct ->
                        // Scale 0..100 stream read to 10..95 repo progress
                        onRepoProgress(10 + (pct * 85 / 100), "Descargando e indexando")
                    }
                    ZipInputStream(countingStream).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (entry.name == "index-v1.json") {
                                return parseIndexV1Stream(zis, repo).also {
                                    onRepoProgress(100, "Completado")
                                }
                            }
                            entry = zis.nextEntry
                        }
                    }
                    throw IOException("index-v1.json no encontrado en index-v1.jar")
                } else if (response.code != 404) {
                    throw IOException("HTTP ${response.code}")
                } else {
                    fetchIndexV2(repo, onRepoProgress)
                }
            }
        } catch (err: Exception) {
            // Fall through to index-v2.json if v1 failed
            val v2Attempt = runCatching { fetchIndexV2(repo, onRepoProgress) }
            if (v2Attempt.isSuccess) {
                v2Attempt.getOrThrow()
            } else {
                throw err
            }
        }
    }

    private fun fetchIndexV2(
        repo: RepoConfig,
        onRepoProgress: (Int, String) -> Unit
    ): Pair<List<RepoApp>, String?> {
        val base = repo.normalizedBaseUrl
        val v2Url = "$base/index-v2.json"
        val request = Request.Builder()
            .url(v2Url)
            .header("User-Agent", "wdAndroidStore/1.0 (F-Droid compatible)")
            .get()
            .build()

        onRepoProgress(10, "Leyendo index-v2")
        publicHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Error HTTP ${response.code} al leer repositorio")
            }
            val body = response.body ?: throw IOException("Índice vacío")
            val totalBytes = body.contentLength()
            val countingStream = ProgressInputStream(
                BufferedInputStream(body.byteStream(), 32 * 1024),
                totalBytes = totalBytes
            ) { pct ->
                onRepoProgress(10 + (pct * 85 / 100), "Descargando index-v2")
            }
            return parseIndexV2Stream(countingStream, repo).also {
                onRepoProgress(100, "Completado")
            }
        }
    }

    private class ProgressInputStream(
        input: InputStream,
        private val totalBytes: Long,
        private val onPercent: (Int) -> Unit
    ) : FilterInputStream(input) {
        private var bytesRead = 0L
        private var lastReportedPct = -1

        private fun report(delta: Int) {
            if (delta <= 0) return
            bytesRead += delta
            val pct = if (totalBytes > 0L) {
                ((bytesRead * 100L) / totalBytes).toInt().coerceIn(0, 100)
            } else {
                // Smooth asymptotic progress if server omits Content-Length (reaches ~90% around 10 MB)
                val mbProgress = (bytesRead.toDouble() / (bytesRead.toDouble() + 2_000_000.0)) * 95.0
                mbProgress.toInt().coerceIn(1, 95)
            }
            if (pct > lastReportedPct) {
                lastReportedPct = pct
                onPercent(pct)
            }
        }

        override fun read(): Int {
            val b = super.read()
            if (b >= 0) report(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) report(n)
            return n
        }
    }

    internal fun parseIndexV1Stream(
        inputStream: InputStream,
        repo: RepoConfig
    ): Pair<List<RepoApp>, String?> {
        val base = repo.normalizedBaseUrl
        var repoDescription: String? = null
        val appsMeta = mutableListOf<RawV1App>()
        val packagesMap = HashMap<String, List<RepoAppVersion>>(512)

        val reader = JsonReader(InputStreamReader(inputStream, Charsets.UTF_8))
        reader.isLenient = true
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "repo" -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "description" -> repoDescription = nextStringOrNull(reader)
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
                "apps" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        readV1App(reader)?.let { appsMeta.add(it) }
                    }
                    reader.endArray()
                }
                "packages" -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val pkgName = reader.nextName()
                        val versions = mutableListOf<RepoAppVersion>()
                        reader.beginArray()
                        while (reader.hasNext()) {
                            readV1PackageVersion(reader, base)?.let { versions.add(it) }
                        }
                        reader.endArray()
                        if (versions.isNotEmpty()) {
                            packagesMap[pkgName] = versions.sortedByDescending { it.versionCode }
                        }
                    }
                    reader.endObject()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        val result = appsMeta.mapNotNull { raw ->
            val versions = packagesMap[raw.packageName] ?: return@mapNotNull null
            val latest = versions.first()
            val primaryIcon = when {
                !raw.localizedIconPath.isNullOrBlank() -> "$base/${raw.packageName}/${raw.localizedIconPath}"
                !raw.icon.isNullOrBlank() -> "$base/icons-320/${raw.icon}"
                else -> null
            }
            val fallbackIcon = if (!raw.icon.isNullOrBlank()) "$base/icons/${raw.icon}" else null

            val effectiveUpdated = maxOf(raw.lastUpdated, latest.addedMillis)
            val effectiveAdded = if (raw.added > 0L) raw.added else latest.addedMillis

            RepoApp(
                key = "${repo.id}::${raw.packageName}",
                repoId = repo.id,
                repoName = repo.name,
                repoBaseUrl = base,
                packageName = raw.packageName,
                name = raw.name.ifBlank { raw.packageName },
                summary = raw.summary,
                description = cleanHtmlText(raw.description),
                iconUrl = primaryIcon,
                fallbackIconUrl = fallbackIcon,
                authorName = raw.authorName,
                license = raw.license,
                categories = raw.categories,
                addedMillis = effectiveAdded,
                lastUpdatedMillis = effectiveUpdated,
                sourceCodeUrl = raw.sourceCode,
                webSiteUrl = raw.webSite,
                issueTrackerUrl = raw.issueTracker,
                changelogUrl = raw.changelog,
                donateUrl = raw.donate,
                screenshots = raw.screenshots.map { "$base/${raw.packageName}/$it" },
                versions = versions,
                latest = latest
            )
        }
        return result to repoDescription
    }

    private fun readV1App(reader: JsonReader): RawV1App? {
        var pkg = ""
        var name = ""
        var summary = ""
        var description = ""
        var icon: String? = null
        var authorName = ""
        var license = ""
        var webSite = ""
        var sourceCode = ""
        var issueTracker = ""
        var changelog = ""
        var donate = ""
        var added = 0L
        var lastUpdated = 0L
        val categories = mutableListOf<String>()

        var locName: String? = null
        var locSummary: String? = null
        var locDesc: String? = null
        var locIconPath: String? = null
        var locScreenshots: List<String> = emptyList()
        var bestLocaleRank = Int.MAX_VALUE

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "packageName" -> pkg = nextStringOrNull(reader).orEmpty()
                "name" -> name = nextStringOrNull(reader).orEmpty()
                "summary" -> summary = nextStringOrNull(reader).orEmpty()
                "description" -> description = nextStringOrNull(reader).orEmpty()
                "icon" -> icon = nextStringOrNull(reader)
                "authorName" -> authorName = nextStringOrNull(reader).orEmpty()
                "license" -> license = nextStringOrNull(reader).orEmpty()
                "webSite" -> webSite = nextStringOrNull(reader).orEmpty()
                "sourceCode" -> sourceCode = nextStringOrNull(reader).orEmpty()
                "issueTracker" -> issueTracker = nextStringOrNull(reader).orEmpty()
                "changelog" -> changelog = nextStringOrNull(reader).orEmpty()
                "donate" -> donate = nextStringOrNull(reader).orEmpty()
                "added" -> added = nextLongOrZero(reader)
                "lastUpdated" -> lastUpdated = nextLongOrZero(reader)
                "categories" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            nextStringOrNull(reader)?.let { categories.add(it) }
                        }
                        reader.endArray()
                    } else reader.skipValue()
                }
                "localized" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val localeKey = reader.nextName()
                            val rank = localePriority(localeKey)
                            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                var lName: String? = null
                                var lSummary: String? = null
                                var lDesc: String? = null
                                var lIcon: String? = null
                                val lScreens = mutableListOf<String>()
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    when (reader.nextName()) {
                                        "name" -> lName = nextStringOrNull(reader)
                                        "summary" -> lSummary = nextStringOrNull(reader)
                                        "description" -> lDesc = nextStringOrNull(reader)
                                        "icon" -> lIcon = nextStringOrNull(reader)
                                        "phoneScreenshots" -> {
                                            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                                reader.beginArray()
                                                while (reader.hasNext()) {
                                                    nextStringOrNull(reader)?.let { file ->
                                                        lScreens.add("$localeKey/phoneScreenshots/$file")
                                                    }
                                                }
                                                reader.endArray()
                                            } else reader.skipValue()
                                        }
                                        else -> reader.skipValue()
                                    }
                                }
                                reader.endObject()

                                if (rank < bestLocaleRank) {
                                    bestLocaleRank = rank
                                    if (!lName.isNullOrBlank()) locName = lName
                                    if (!lSummary.isNullOrBlank()) locSummary = lSummary
                                    if (!lDesc.isNullOrBlank()) locDesc = lDesc
                                    if (!lIcon.isNullOrBlank()) locIconPath = "$localeKey/$lIcon"
                                    if (lScreens.isNotEmpty()) locScreenshots = lScreens
                                } else if (locScreenshots.isEmpty() && lScreens.isNotEmpty()) {
                                    locScreenshots = lScreens
                                }
                                if (locIconPath == null && !lIcon.isNullOrBlank()) {
                                    locIconPath = "$localeKey/$lIcon"
                                }
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (pkg.isBlank()) return null
        return RawV1App(
            packageName = pkg,
            name = (locName?.takeIf { it.isNotBlank() } ?: name),
            summary = (locSummary?.takeIf { it.isNotBlank() } ?: summary),
            description = (locDesc?.takeIf { it.isNotBlank() } ?: description),
            icon = icon,
            localizedIconPath = locIconPath,
            authorName = authorName,
            license = license,
            webSite = webSite,
            sourceCode = sourceCode,
            issueTracker = issueTracker,
            changelog = changelog,
            donate = donate,
            added = added,
            lastUpdated = lastUpdated,
            categories = categories,
            screenshots = locScreenshots
        )
    }

    private fun readV1PackageVersion(reader: JsonReader, baseUrl: String): RepoAppVersion? {
        var apkName = ""
        var versionName = ""
        var versionCode = 0L
        var size = 0L
        var added = 0L
        var minSdk = 0
        var targetSdk = 0
        var hash = ""
        var signerSha256 = ""
        val permissions = mutableListOf<String>()
        val nativeCode = mutableListOf<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "apkName" -> apkName = nextStringOrNull(reader).orEmpty()
                "versionName" -> versionName = nextStringOrNull(reader).orEmpty()
                "versionCode" -> versionCode = nextLongOrZero(reader)
                "size" -> size = nextLongOrZero(reader)
                "added" -> added = nextLongOrZero(reader)
                "minSdkVersion" -> minSdk = nextLongOrZero(reader).toInt()
                "targetSdkVersion" -> targetSdk = nextLongOrZero(reader).toInt()
                "hash" -> hash = nextStringOrNull(reader).orEmpty()
                "signer" -> signerSha256 = nextStringOrNull(reader).orEmpty().trim().lowercase(Locale.ROOT)
                "uses-permission" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                val permName = if (reader.hasNext()) nextStringOrNull(reader) else null
                                while (reader.hasNext()) reader.skipValue()
                                reader.endArray()
                                if (!permName.isNullOrBlank()) permissions.add(permName)
                            } else {
                                nextStringOrNull(reader)?.let { permissions.add(it) }
                            }
                        }
                        reader.endArray()
                    } else reader.skipValue()
                }
                "nativecode" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            nextStringOrNull(reader)?.let { nativeCode.add(it) }
                        }
                        reader.endArray()
                    } else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (apkName.isBlank()) return null
        val cleanApk = apkName.trimStart('/')
        return RepoAppVersion(
            versionName = versionName.ifBlank { versionCode.toString() },
            versionCode = versionCode,
            apkName = cleanApk,
            apkUrl = "$baseUrl/$cleanApk",
            sizeBytes = size,
            addedMillis = added,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = permissions.distinct(),
            hash = hash,
            nativeCode = nativeCode,
            signerSha256 = signerSha256
        )
    }

    internal fun parseIndexV2Stream(
        inputStream: InputStream,
        repo: RepoConfig
    ): Pair<List<RepoApp>, String?> {
        val base = repo.normalizedBaseUrl
        var repoDesc: String? = null
        val apps = mutableListOf<RepoApp>()

        val reader = JsonReader(InputStreamReader(inputStream, Charsets.UTF_8))
        reader.isLenient = true
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "repo" -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "description" -> repoDesc = readLocalizedStringMap(reader)
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
                "packages" -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val pkgName = reader.nextName()
                        readV2PackageEntry(reader, pkgName, repo, base)?.let { apps.add(it) }
                    }
                    reader.endObject()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return apps to repoDesc
    }

    private fun readV2PackageEntry(
        reader: JsonReader,
        pkgName: String,
        repo: RepoConfig,
        base: String
    ): RepoApp? {
        var name = pkgName
        var summary = ""
        var description = ""
        var iconRelPath: String? = null
        var authorName = ""
        var license = ""
        var webSite = ""
        var sourceCode = ""
        var issueTracker = ""
        var changelog = ""
        var donate = ""
        var added = 0L
        var lastUpdated = 0L
        val categories = mutableListOf<String>()
        val screenshots = mutableListOf<String>()
        val versions = mutableListOf<RepoAppVersion>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "metadata" -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "name" -> name = readLocalizedStringMap(reader) ?: pkgName
                            "summary" -> summary = readLocalizedStringMap(reader).orEmpty()
                            "description" -> description = readLocalizedStringMap(reader).orEmpty()
                            "icon" -> iconRelPath = readLocalizedFileMap(reader)
                            "authorName" -> authorName = nextStringOrNull(reader).orEmpty()
                            "license" -> license = nextStringOrNull(reader).orEmpty()
                            "webSite" -> webSite = nextStringOrNull(reader).orEmpty()
                            "sourceCode" -> sourceCode = nextStringOrNull(reader).orEmpty()
                            "issueTracker" -> issueTracker = nextStringOrNull(reader).orEmpty()
                            "changelog" -> changelog = nextStringOrNull(reader).orEmpty()
                            "donate" -> donate = nextStringOrNull(reader).orEmpty()
                            "added" -> added = nextLongOrZero(reader)
                            "lastUpdated" -> lastUpdated = nextLongOrZero(reader)
                            "categories" -> {
                                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        nextStringOrNull(reader)?.let { categories.add(it) }
                                    }
                                    reader.endArray()
                                } else reader.skipValue()
                            }
                            "screenshots" -> {
                                if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        if (reader.nextName() == "phone" && reader.peek() == JsonToken.BEGIN_OBJECT) {
                                            screenshots.addAll(readLocalizedScreenshotList(reader))
                                        } else {
                                            reader.skipValue()
                                        }
                                    }
                                    reader.endObject()
                                } else reader.skipValue()
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
                "versions" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val hash = reader.nextName()
                            readV2VersionObject(reader, hash, base)?.let { versions.add(it) }
                        }
                        reader.endObject()
                    } else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (versions.isEmpty()) return null
        val sortedVersions = versions.sortedByDescending { it.versionCode }
        val latest = sortedVersions.first()
        val iconUrl = iconRelPath?.let { path ->
            if (path.startsWith("/")) "$base$path" else "$base/$path"
        }
        return RepoApp(
            key = "${repo.id}::$pkgName",
            repoId = repo.id,
            repoName = repo.name,
            repoBaseUrl = base,
            packageName = pkgName,
            name = name.ifBlank { pkgName },
            summary = summary,
            description = cleanHtmlText(description),
            iconUrl = iconUrl,
            fallbackIconUrl = null,
            authorName = authorName,
            license = license,
            categories = categories,
            addedMillis = if (added > 0L) added else latest.addedMillis,
            lastUpdatedMillis = maxOf(lastUpdated, latest.addedMillis),
            sourceCodeUrl = sourceCode,
            webSiteUrl = webSite,
            issueTrackerUrl = issueTracker,
            changelogUrl = changelog,
            donateUrl = donate,
            screenshots = screenshots.map { p -> if (p.startsWith("/")) "$base$p" else "$base/$p" },
            versions = sortedVersions,
            latest = latest
        )
    }

    private fun readV2VersionObject(reader: JsonReader, hashKey: String, base: String): RepoAppVersion? {
        var added = 0L
        var fileName = ""
        var size = 0L
        var sha256 = hashKey
        var versionName = ""
        var versionCode = 0L
        var minSdk = 0
        var targetSdk = 0
        var signerSha256 = ""
        val permissions = mutableListOf<String>()
        val nativeCode = mutableListOf<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "added" -> added = nextLongOrZero(reader)
                "file" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "name" -> fileName = nextStringOrNull(reader).orEmpty()
                                "size" -> size = nextLongOrZero(reader)
                                "sha256" -> sha256 = nextStringOrNull(reader) ?: sha256
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else reader.skipValue()
                }
                "manifest" -> {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "versionName" -> versionName = nextStringOrNull(reader).orEmpty()
                                "versionCode" -> versionCode = nextLongOrZero(reader)
                                "signer" -> {
                                    when (reader.peek()) {
                                        JsonToken.BEGIN_OBJECT -> {
                                            reader.beginObject()
                                            while (reader.hasNext()) {
                                                if (reader.nextName() == "sha256" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                                                    reader.beginArray()
                                                    while (reader.hasNext()) {
                                                        val candidate = nextStringOrNull(reader).orEmpty().trim().lowercase(Locale.ROOT)
                                                        if (signerSha256.isBlank() && candidate.isNotBlank()) {
                                                            signerSha256 = candidate
                                                        }
                                                    }
                                                    reader.endArray()
                                                } else reader.skipValue()
                                            }
                                            reader.endObject()
                                        }
                                        JsonToken.STRING -> {
                                            signerSha256 = nextStringOrNull(reader).orEmpty().trim().lowercase(Locale.ROOT)
                                        }
                                        else -> reader.skipValue()
                                    }
                                }
                                "usesSdk" -> {
                                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            when (reader.nextName()) {
                                                "minSdkVersion" -> minSdk = nextLongOrZero(reader).toInt()
                                                "targetSdkVersion" -> targetSdk = nextLongOrZero(reader).toInt()
                                                else -> reader.skipValue()
                                            }
                                        }
                                        reader.endObject()
                                    } else reader.skipValue()
                                }
                                "usesPermission" -> {
                                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                                reader.beginObject()
                                                while (reader.hasNext()) {
                                                    if (reader.nextName() == "name") {
                                                        nextStringOrNull(reader)?.let { permissions.add(it) }
                                                    } else reader.skipValue()
                                                }
                                                reader.endObject()
                                            } else reader.skipValue()
                                        }
                                        reader.endArray()
                                    } else reader.skipValue()
                                }
                                "nativecode" -> {
                                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            nextStringOrNull(reader)?.let { nativeCode.add(it) }
                                        }
                                        reader.endArray()
                                    } else reader.skipValue()
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (fileName.isBlank()) return null
        val cleanName = fileName.trimStart('/')
        return RepoAppVersion(
            versionName = versionName.ifBlank { versionCode.toString() },
            versionCode = versionCode,
            apkName = cleanName,
            apkUrl = "$base/$cleanName",
            sizeBytes = size,
            addedMillis = added,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = permissions.distinct(),
            hash = sha256,
            nativeCode = nativeCode,
            signerSha256 = signerSha256
        )
    }

    private fun readLocalizedStringMap(reader: JsonReader): String? {
        if (reader.peek() == JsonToken.STRING) return reader.nextString()
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var best: String? = null
        var bestRank = Int.MAX_VALUE
        reader.beginObject()
        while (reader.hasNext()) {
            val locale = reader.nextName()
            val value = nextStringOrNull(reader)
            val rank = localePriority(locale)
            if (!value.isNullOrBlank() && rank < bestRank) {
                bestRank = rank
                best = value
            }
        }
        reader.endObject()
        return best
    }

    private fun readLocalizedFileMap(reader: JsonReader): String? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var best: String? = null
        var bestRank = Int.MAX_VALUE
        reader.beginObject()
        while (reader.hasNext()) {
            val locale = reader.nextName()
            var path: String? = null
            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                reader.beginObject()
                while (reader.hasNext()) {
                    if (reader.nextName() == "name") path = nextStringOrNull(reader) else reader.skipValue()
                }
                reader.endObject()
            } else reader.skipValue()
            val rank = localePriority(locale)
            if (!path.isNullOrBlank() && rank < bestRank) {
                bestRank = rank
                best = path
            }
        }
        reader.endObject()
        return best
    }

    private fun readLocalizedScreenshotList(reader: JsonReader): List<String> {
        var best: List<String> = emptyList()
        var bestRank = Int.MAX_VALUE
        reader.beginObject()
        while (reader.hasNext()) {
            val locale = reader.nextName()
            val items = mutableListOf<String>()
            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                reader.beginArray()
                while (reader.hasNext()) {
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "name") {
                                nextStringOrNull(reader)?.let { items.add(it) }
                            } else reader.skipValue()
                        }
                        reader.endObject()
                    } else reader.skipValue()
                }
                reader.endArray()
            } else reader.skipValue()
            val rank = localePriority(locale)
            if (items.isNotEmpty() && rank < bestRank) {
                bestRank = rank
                best = items
            }
        }
        reader.endObject()
        return best
    }

    private fun localePriority(locale: String): Int {
        val norm = locale.lowercase(Locale.ROOT)
        return when {
            norm == "es-es" || norm == "es" -> 0
            norm.startsWith("es-") -> 1
            norm == "en-us" || norm == "en" -> 2
            norm.startsWith("en-") -> 3
            else -> 10
        }
    }

    private fun nextStringOrNull(reader: JsonReader): String? {
        return when (reader.peek()) {
            JsonToken.NULL -> {
                reader.nextNull()
                null
            }
            JsonToken.STRING -> reader.nextString()
            JsonToken.NUMBER -> reader.nextString()
            JsonToken.BOOLEAN -> reader.nextBoolean().toString()
            else -> {
                reader.skipValue()
                null
            }
        }
    }

    private fun nextLongOrZero(reader: JsonReader): Long {
        return when (reader.peek()) {
            JsonToken.NULL -> {
                reader.nextNull()
                0L
            }
            JsonToken.NUMBER -> runCatching { reader.nextLong() }.getOrDefault(0L)
            JsonToken.STRING -> reader.nextString().toLongOrNull() ?: 0L
            else -> {
                reader.skipValue()
                0L
            }
        }
    }

    private fun nextBoolOrFalse(reader: JsonReader): Boolean {
        return when (reader.peek()) {
            JsonToken.NULL -> {
                reader.nextNull()
                false
            }
            JsonToken.BOOLEAN -> runCatching { reader.nextBoolean() }.getOrDefault(false)
            JsonToken.STRING -> reader.nextString().equals("true", ignoreCase = true)
            else -> {
                reader.skipValue()
                false
            }
        }
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        val trimmed = raw.trim()
        if (!trimmed.contains("<") && !trimmed.contains("&")) return trimmed
        val withNewlines = trimmed
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</p>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "\n• ")
        return Html.fromHtml(withNewlines, Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun writeCachedRepoApp(writer: JsonWriter, app: RepoApp) {
        writer.beginObject()
        writer.name("key").value(app.key)
        writer.name("repoId").value(app.repoId)
        writer.name("repoName").value(app.repoName)
        writer.name("repoBaseUrl").value(app.repoBaseUrl)
        writer.name("packageName").value(app.packageName)
        writer.name("name").value(app.name)
        writer.name("summary").value(app.summary)
        writer.name("description").value(app.description)
        writer.name("iconUrl").value(app.iconUrl)
        writer.name("fallbackIconUrl").value(app.fallbackIconUrl)
        writer.name("authorName").value(app.authorName)
        writer.name("license").value(app.license)
        writer.name("addedMillis").value(app.addedMillis)
        writer.name("lastUpdatedMillis").value(app.lastUpdatedMillis)
        writer.name("sourceCodeUrl").value(app.sourceCodeUrl)
        writer.name("webSiteUrl").value(app.webSiteUrl)
        writer.name("issueTrackerUrl").value(app.issueTrackerUrl)
        writer.name("changelogUrl").value(app.changelogUrl)
        writer.name("donateUrl").value(app.donateUrl)
        writer.name("categories").beginArray()
        app.categories.forEach { writer.value(it) }
        writer.endArray()
        writer.name("screenshots").beginArray()
        app.screenshots.forEach { writer.value(it) }
        writer.endArray()
        writer.name("versions").beginArray()
        app.versions.forEach { v ->
            writer.beginObject()
            writer.name("versionName").value(v.versionName)
            writer.name("versionCode").value(v.versionCode)
            writer.name("apkName").value(v.apkName)
            writer.name("apkUrl").value(v.apkUrl)
            writer.name("sizeBytes").value(v.sizeBytes)
            writer.name("addedMillis").value(v.addedMillis)
            writer.name("minSdk").value(v.minSdk)
            writer.name("targetSdk").value(v.targetSdk)
            writer.name("hash").value(v.hash)
            writer.name("signerSha256").value(v.signerSha256)
            writer.name("isSyntheticVersionCode").value(v.isSyntheticVersionCode)
            writer.name("permissions").beginArray()
            v.permissions.forEach { writer.value(it) }
            writer.endArray()
            if (v.apkAssets.isNotEmpty()) {
                writer.name("apkAssets").beginArray()
                v.apkAssets.forEach { asset ->
                    writer.beginObject()
                    writer.name("fileName").value(asset.fileName)
                    writer.name("downloadUrl").value(asset.downloadUrl)
                    writer.name("sizeBytes").value(asset.sizeBytes)
                    writer.name("sha256").value(asset.sha256)
                    writer.endObject()
                }
                writer.endArray()
            }
            writer.endObject()
        }
        writer.endArray()
        writer.endObject()
    }

    private fun readCachedRepoApp(reader: JsonReader): RepoApp? {
        var key = ""
        var repoId = ""
        var repoName = ""
        var repoBaseUrl = ""
        var packageName = ""
        var name = ""
        var summary = ""
        var description = ""
        var iconUrl: String? = null
        var fallbackIconUrl: String? = null
        var authorName = ""
        var license = ""
        var addedMillis = 0L
        var lastUpdatedMillis = 0L
        var sourceCodeUrl = ""
        var webSiteUrl = ""
        var issueTrackerUrl = ""
        var changelogUrl = ""
        var donateUrl = ""
        val categories = mutableListOf<String>()
        val screenshots = mutableListOf<String>()
        val versions = mutableListOf<RepoAppVersion>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "key" -> key = nextStringOrNull(reader).orEmpty()
                "repoId" -> repoId = nextStringOrNull(reader).orEmpty()
                "repoName" -> repoName = nextStringOrNull(reader).orEmpty()
                "repoBaseUrl" -> repoBaseUrl = nextStringOrNull(reader).orEmpty()
                "packageName" -> packageName = nextStringOrNull(reader).orEmpty()
                "name" -> name = nextStringOrNull(reader).orEmpty()
                "summary" -> summary = nextStringOrNull(reader).orEmpty()
                "description" -> description = nextStringOrNull(reader).orEmpty()
                "iconUrl" -> iconUrl = nextStringOrNull(reader)
                "fallbackIconUrl" -> fallbackIconUrl = nextStringOrNull(reader)
                "authorName" -> authorName = nextStringOrNull(reader).orEmpty()
                "license" -> license = nextStringOrNull(reader).orEmpty()
                "addedMillis" -> addedMillis = nextLongOrZero(reader)
                "lastUpdatedMillis" -> lastUpdatedMillis = nextLongOrZero(reader)
                "sourceCodeUrl" -> sourceCodeUrl = nextStringOrNull(reader).orEmpty()
                "webSiteUrl" -> webSiteUrl = nextStringOrNull(reader).orEmpty()
                "issueTrackerUrl" -> issueTrackerUrl = nextStringOrNull(reader).orEmpty()
                "changelogUrl" -> changelogUrl = nextStringOrNull(reader).orEmpty()
                "donateUrl" -> donateUrl = nextStringOrNull(reader).orEmpty()
                "categories" -> {
                    reader.beginArray()
                    while (reader.hasNext()) nextStringOrNull(reader)?.let { categories.add(it) }
                    reader.endArray()
                }
                "screenshots" -> {
                    reader.beginArray()
                    while (reader.hasNext()) nextStringOrNull(reader)?.let { screenshots.add(it) }
                    reader.endArray()
                }
                "versions" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        var vName = ""
                        var vCode = 0L
                        var apkName = ""
                        var apkUrl = ""
                        var size = 0L
                        var vAdded = 0L
                        var minSdk = 0
                        var targetSdk = 0
                        var hash = ""
                        var signerSha256 = ""
                        var isSyntheticVersionCode = false
                        val perms = mutableListOf<String>()
                        val apkAssetsList = mutableListOf<RepoApkAsset>()
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "versionName" -> vName = nextStringOrNull(reader).orEmpty()
                                "versionCode" -> vCode = nextLongOrZero(reader)
                                "apkName" -> apkName = nextStringOrNull(reader).orEmpty()
                                "apkUrl" -> apkUrl = nextStringOrNull(reader).orEmpty()
                                "sizeBytes" -> size = nextLongOrZero(reader)
                                "addedMillis" -> vAdded = nextLongOrZero(reader)
                                "minSdk" -> minSdk = nextLongOrZero(reader).toInt()
                                "targetSdk" -> targetSdk = nextLongOrZero(reader).toInt()
                                "hash" -> hash = nextStringOrNull(reader).orEmpty()
                                "signerSha256" -> signerSha256 = nextStringOrNull(reader).orEmpty().lowercase(Locale.ROOT)
                                "isSyntheticVersionCode" -> isSyntheticVersionCode = nextBoolOrFalse(reader)
                                "permissions" -> {
                                    reader.beginArray()
                                    while (reader.hasNext()) nextStringOrNull(reader)?.let { perms.add(it) }
                                    reader.endArray()
                                }
                                "apkAssets" -> {
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        var aFile = ""
                                        var aUrl = ""
                                        var aSize = 0L
                                        var aHash = ""
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            when (reader.nextName()) {
                                                "fileName" -> aFile = nextStringOrNull(reader).orEmpty()
                                                "downloadUrl" -> aUrl = nextStringOrNull(reader).orEmpty()
                                                "sizeBytes" -> aSize = nextLongOrZero(reader)
                                                "sha256" -> aHash = nextStringOrNull(reader).orEmpty()
                                                else -> reader.skipValue()
                                            }
                                        }
                                        reader.endObject()
                                        if (aUrl.isNotBlank()) {
                                            apkAssetsList.add(
                                                RepoApkAsset(
                                                    fileName = aFile.ifBlank { aUrl.substringAfterLast('/') },
                                                    downloadUrl = aUrl,
                                                    sizeBytes = aSize,
                                                    sha256 = aHash
                                                )
                                            )
                                        }
                                    }
                                    reader.endArray()
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                        if (apkUrl.isNotBlank()) {
                            versions.add(
                                RepoAppVersion(
                                    versionName = vName,
                                    versionCode = vCode,
                                    apkName = apkName,
                                    apkUrl = apkUrl,
                                    sizeBytes = size,
                                    addedMillis = vAdded,
                                    minSdk = minSdk,
                                    targetSdk = targetSdk,
                                    permissions = perms,
                                    hash = hash,
                                    signerSha256 = signerSha256,
                                    isSyntheticVersionCode = isSyntheticVersionCode,
                                    apkAssets = apkAssetsList
                                )
                            )
                        }
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (key.isBlank() || versions.isEmpty()) return null
        return RepoApp(
            key = key,
            repoId = repoId,
            repoName = repoName,
            repoBaseUrl = repoBaseUrl,
            packageName = packageName,
            name = name,
            summary = summary,
            description = description,
            iconUrl = iconUrl,
            fallbackIconUrl = fallbackIconUrl,
            authorName = authorName,
            license = license,
            categories = categories,
            addedMillis = addedMillis,
            lastUpdatedMillis = lastUpdatedMillis,
            sourceCodeUrl = sourceCodeUrl,
            webSiteUrl = webSiteUrl,
            issueTrackerUrl = issueTrackerUrl,
            changelogUrl = changelogUrl,
            donateUrl = donateUrl,
            screenshots = screenshots,
            versions = versions,
            latest = versions.first()
        )
    }

    private data class RawV1App(
        val packageName: String,
        val name: String,
        val summary: String,
        val description: String,
        val icon: String?,
        val localizedIconPath: String?,
        val authorName: String,
        val license: String,
        val webSite: String,
        val sourceCode: String,
        val issueTracker: String,
        val changelog: String,
        val donate: String,
        val added: Long,
        val lastUpdated: Long,
        val categories: List<String>,
        val screenshots: List<String>
    )
}
