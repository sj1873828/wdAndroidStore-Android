package com.example.data

import com.example.model.BackupTimestampUtil
import com.example.model.DavEntry
import com.example.model.FavoriteAppEntry
import com.example.model.FavoritesUtil
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.ServerSettings
import com.example.model.StoreApp
import com.example.model.StoreVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StoreRepository(
    private val webDavClient: WebDavClient,
    private val settingsRepository: SettingsRepository
) {

    private val imageRegex = Regex("""\.(png|jpe?g|webp|gif|svg|bmp|avif)$""", RegexOption.IGNORE_CASE)
    private val apkRegex = Regex("""\.apk$""", RegexOption.IGNORE_CASE)

    companion object {
        const val FAVORITES_FILE_NAME = "favoritos.json"
        const val GITHUB_REPOS_FILE_NAME = "repositorio_github.json"
    }

    fun favoritesFileUrl(settings: ServerSettings): String {
        return "${settings.normalizedBaseUrl}$FAVORITES_FILE_NAME"
    }

    fun gitHubReposFileUrl(settings: ServerSettings): String {
        return "${settings.normalizedBaseUrl}$GITHUB_REPOS_FILE_NAME"
    }

    suspend fun loadFavorites(settings: ServerSettings): List<FavoriteAppEntry>? {
        webDavClient.updateSettings(settings)
        val text = webDavClient.getText(favoritesFileUrl(settings)) ?: return null
        return FavoritesUtil.parseFavoritesJson(text)
    }

    suspend fun saveFavorites(settings: ServerSettings, favorites: List<FavoriteAppEntry>) {
        webDavClient.updateSettings(settings)
        val json = FavoritesUtil.serializeFavoritesJson(favorites)
        webDavClient.putBytes(
            url = favoritesFileUrl(settings),
            bytes = json.toByteArray(Charsets.UTF_8),
            contentType = "application/json; charset=utf-8"
        )
    }

    suspend fun loadGitHubRepos(settings: ServerSettings): List<GitHubRepoProject>? {
        webDavClient.updateSettings(settings)
        val text = webDavClient.getText(gitHubReposFileUrl(settings)) ?: return null
        return GitHubReposUtil.parseGitHubReposJson(text)
    }

    suspend fun saveGitHubRepos(settings: ServerSettings, projects: List<GitHubRepoProject>) {
        webDavClient.updateSettings(settings)
        val json = GitHubReposUtil.serializeGitHubReposJson(projects)
        webDavClient.putBytes(
            url = gitHubReposFileUrl(settings),
            bytes = json.toByteArray(Charsets.UTF_8),
            contentType = "application/json; charset=utf-8"
        )
    }

    suspend fun loadStore(settings: ServerSettings): List<StoreApp> = coroutineScope {
        webDavClient.updateSettings(settings)

        val rootEntries = webDavClient.propfind(settings.normalizedBaseUrl)
        // Create missing base folders apks/ and md/ only if absent (tolerant if server restricts MKCOL)
        if (rootEntries.none { it.isDir && it.name == "apks" }) {
            runCatching { webDavClient.mkcol(settings.apksBaseUrl) }
        }
        if (rootEntries.none { it.isDir && it.name == "md" }) {
            runCatching { webDavClient.mkcol(settings.mdBaseUrl) }
        }
        val rootFiles = rootEntries.filter { !it.isDir }
        val localHints = settingsRepository.getApkHints()

        // Legacy store.txt mapping support
        val legacyMappings = mutableMapOf<String, String>()
        if (rootFiles.any { it.name == "store.txt" }) {
            runCatching {
                val txt = webDavClient.getText("${settings.normalizedBaseUrl}store.txt")
                txt?.lineSequence()?.forEach { line ->
                    val parts = line.split("⇄")
                    if (parts.size >= 2) {
                        legacyMappings[parts[1].trim()] = parts[0].trim()
                    }
                }
            }
        }

        val appBuilders = mutableMapOf<String, MutableAppBuilder>()
        fun getOrCreateBuilder(name: String): MutableAppBuilder {
            val key = name.lowercase(Locale.ROOT)
            return appBuilders.getOrPut(key) {
                MutableAppBuilder(
                    key = key,
                    name = name,
                    mdUrl = buildMdUrl(settings, name)
                )
            }
        }

        // Standard structure: apks/<appName>/<version>.apk + icon.* + meta.json
        if (rootEntries.any { it.isDir && it.name == "apks" }) {
            val appDirs = webDavClient.propfind(settings.apksBaseUrl).filter { it.isDir }
            val semaphore = Semaphore(4)
            appDirs.map { dir ->
                async {
                    semaphore.withPermit {
                        val files = runCatching {
                            webDavClient.propfind(dir.url).filter { !it.isDir }
                        }.getOrDefault(emptyList())

                        val metaJson = files.firstOrNull { it.name == "meta.json" }?.let { metaFile ->
                            runCatching { webDavClient.getText(metaFile.url) }.getOrNull()
                                ?.let { parseMetaJson(it) }
                        }

                        val apkFiles = files.filter { apkRegex.containsMatchIn(it.name) }
                        val iconFile = files.firstOrNull {
                            it.name.startsWith("icon.", ignoreCase = true) && imageRegex.containsMatchIn(it.name)
                        } ?: files.firstOrNull { imageRegex.containsMatchIn(it.name) }

                        Triple(dir, apkFiles to iconFile, metaJson)
                    }
                }
            }.awaitAll().forEach { (dir, pair, meta) ->
                val (apkFiles, iconFile) = pair
                if (apkFiles.isNotEmpty()) {
                    val builder = getOrCreateBuilder(dir.name)
                    builder.dirUrl = dir.url
                    if (iconFile != null) builder.iconUrl = iconFile.url
                    if (meta != null) {
                        builder.packageName = meta.packageName
                        if (meta.minSdk > 0) builder.minSdk = meta.minSdk
                    }
                    apkFiles.forEach { file ->
                        val vMeta = meta?.versions?.get(file.name)
                        val hint = localHints[file.url]
                        val minSdk = vMeta?.minSdk?.takeIf { it > 0 }
                            ?: hint?.second?.takeIf { it > 0 }
                            ?: meta?.minSdk?.takeIf { it > 0 }
                            ?: 0
                        val pkg = meta?.packageName?.takeIf { it.isNotBlank() }
                            ?: hint?.first?.takeIf { it.isNotBlank() }
                        val vCode = vMeta?.versionCode?.takeIf { it > 0L }
                            ?: hint?.third?.takeIf { it > 0L }
                            ?: 0L
                        val rawLabel = file.name.replace(apkRegex, "")
                        val label = if (rawLabel.equals(dir.name, ignoreCase = true)) "Inicial" else rawLabel
                        builder.versions.add(
                            StoreVersion(
                                fileName = file.name,
                                label = label,
                                url = file.url,
                                sizeBytes = file.sizeBytes,
                                lastModifiedMillis = file.lastModifiedMillis,
                                isLegacyRoot = false,
                                packageName = pkg,
                                versionName = vMeta?.versionName ?: label,
                                versionCode = vCode,
                                minSdk = minSdk
                            )
                        )
                    }
                }
            }
        }

        // Legacy root APKs compatibility
        rootFiles.filter { apkRegex.containsMatchIn(it.name) }.forEach { file ->
            val base = file.name.replace(apkRegex, "")
            val builder = getOrCreateBuilder(base)
            val hint = localHints[file.url]
            builder.versions.add(
                StoreVersion(
                    fileName = file.name,
                    label = "Inicial",
                    url = file.url,
                    sizeBytes = file.sizeBytes,
                    lastModifiedMillis = file.lastModifiedMillis,
                    isLegacyRoot = true,
                    packageName = hint?.first?.takeIf { it.isNotBlank() },
                    versionName = base,
                    versionCode = hint?.third ?: 0L,
                    minSdk = hint?.second ?: 0
                )
            )
            if (builder.iconUrl == null) {
                val mapped = legacyMappings[file.name]
                val img = rootFiles.firstOrNull { it.name == mapped }
                    ?: rootFiles.firstOrNull {
                        imageRegex.containsMatchIn(it.name) &&
                            it.name.replace(imageRegex, "").equals(base, ignoreCase = true)
                    }
                if (img != null) builder.iconUrl = img.url
            }
        }

        // Fetch Markdown descriptions in parallel (bounded concurrency) for full-text search
        val mdEntriesMap = if (rootEntries.any { it.isDir && it.name == "md" }) {
            runCatching { webDavClient.propfind(settings.mdBaseUrl).filter { !it.isDir } }
                .getOrDefault(emptyList())
                .associateBy { it.name.lowercase(Locale.ROOT) }
        } else emptyMap()

        val mdSemaphore = Semaphore(4)
        val builtApps = appBuilders.values
            .filter { it.versions.isNotEmpty() }
            .map { builder ->
                val sorted = builder.versions.sortedWith(::compareVersionsDesc)
                val latest = sorted.first()
                val resolvedMinSdk = latest.minSdk.takeIf { it > 0 }
                    ?: sorted.firstOrNull { it.minSdk > 0 }?.minSdk
                    ?: builder.minSdk
                val resolvedPkg = builder.packageName
                    ?: sorted.firstNotNullOfOrNull { it.packageName }

                StoreApp(
                    key = builder.key,
                    name = builder.name,
                    packageName = resolvedPkg,
                    iconUrl = builder.iconUrl,
                    mdUrl = builder.mdUrl,
                    markdownText = null,
                    dirUrl = builder.dirUrl,
                    versions = sorted,
                    latest = latest,
                    minSdk = resolvedMinSdk
                )
            }

        builtApps.map { app ->
            async {
                val mdFileName = "${app.name}.md".lowercase(Locale.ROOT)
                val mdEntry = mdEntriesMap[mdFileName]
                val mdText = if (mdEntry != null) {
                    mdSemaphore.withPermit {
                        runCatching { webDavClient.getText(mdEntry.url) }.getOrNull()
                    }
                } else null
                app.copy(markdownText = mdText)
            }
        }.awaitAll()
    }

    suspend fun uploadApkToStore(
        settings: ServerSettings,
        appNameRaw: String,
        versionRaw: String,
        apkFile: File,
        packageName: String,
        versionCode: Long,
        minSdk: Int,
        iconPngBytes: ByteArray?,
        customMarkdown: String?,
        allowDuplicateRename: Boolean,
        onProgress: (Long, Long) -> Unit
    ): String {
        webDavClient.updateSettings(settings)
        val cleanAppName = sanitizeFilePart(appNameRaw).ifBlank { packageName }
        val cleanVersion = sanitizeVersionPart(versionRaw).ifBlank {
            SimpleDateFormat("yyyy.MM.dd-HHmmss", Locale.US).format(Date())
        }

        val appDirUrl = buildAppDirUrl(settings, cleanAppName)
        val mdUrl = buildMdUrl(settings, cleanAppName)

        // Check via PROPFIND first so existing folders never trigger redundant MKCOL calls
        var appEntries: List<DavEntry>? = try {
            webDavClient.propfind(appDirUrl)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }

        var deferredMkcolError: Throwable? = null
        if (appEntries == null) {
            runCatching { ensureCollectionIfMissing(webDavClient, settings.apksBaseUrl) }
                .onFailure { if (it is CancellationException) throw it }
            runCatching { ensureCollectionIfMissing(webDavClient, settings.mdBaseUrl) }
                .onFailure { if (it is CancellationException) throw it }

            val mkcolErr = runCatching { webDavClient.mkcol(appDirUrl) }.exceptionOrNull()
            if (mkcolErr != null) {
                if (mkcolErr is CancellationException) throw mkcolErr
                appEntries = runCatching { webDavClient.propfind(appDirUrl) }.getOrNull()
                if (appEntries == null) {
                    // Server may disallow MKCOL while auto-creating directories on PUT;
                    // try PUT and rethrow the original MKCOL error if PUT fails too.
                    deferredMkcolError = mkcolErr
                }
            } else {
                appEntries = runCatching { webDavClient.propfind(appDirUrl) }.getOrDefault(emptyList())
            }
        } else {
            runCatching { ensureCollectionIfMissing(webDavClient, settings.mdBaseUrl) }
        }

        val existingFiles = appEntries.orEmpty().filter { !it.isDir }

        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        var targetFileName = if (allowDuplicateRename && BackupTimestampUtil.extractTimestampMillis(cleanVersion) == 0L) {
            "$cleanVersion-$stamp.apk"
        } else {
            "$cleanVersion.apk"
        }
        if (existingFiles.any { it.name.equals(targetFileName, ignoreCase = true) }) {
            if (allowDuplicateRename) {
                var counter = 1
                var candidate = "$cleanVersion-$stamp-$counter.apk"
                while (existingFiles.any { it.name.equals(candidate, ignoreCase = true) }) {
                    counter++
                    candidate = "$cleanVersion-$stamp-$counter.apk"
                }
                targetFileName = candidate
            } else {
                throw IllegalStateException("La versión «$cleanVersion» ya existe en el servidor.")
            }
        }

        val apkUrl = appDirUrl + encodePathSegment(targetFileName)
        try {
            webDavClient.putFileStreaming(
                url = apkUrl,
                file = apkFile,
                contentType = "application/vnd.android.package-archive",
                onProgress = onProgress
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (putErr: Throwable) {
            throw (deferredMkcolError ?: putErr)
        }

        // Upload icon if missing or provided
        val hasIcon = existingFiles.any {
            it.name.startsWith("icon.", ignoreCase = true) && imageRegex.containsMatchIn(it.name)
        }
        if (iconPngBytes != null && (!hasIcon || customMarkdown != null)) {
            runCatching {
                webDavClient.putBytes("${appDirUrl}icon.png", iconPngBytes, "image/png")
            }
        }

        // Update meta.json with packageName, minSdk, and version details
        val existingMeta = existingFiles.firstOrNull { it.name == "meta.json" }?.let {
            runCatching { webDavClient.getText(it.url) }.getOrNull()?.let { txt -> parseMetaJson(txt) }
        }
        val updatedMetaJson = buildUpdatedMetaJson(
            existing = existingMeta,
            appName = cleanAppName,
            packageName = packageName,
            minSdk = minSdk,
            fileName = targetFileName,
            versionName = cleanVersion,
            versionCode = versionCode,
            sizeBytes = apkFile.length()
        )
        runCatching {
            webDavClient.putBytes("${appDirUrl}meta.json", updatedMetaJson.toByteArray(Charsets.UTF_8), "application/json; charset=utf-8")
        }

        // Create or update markdown description
        if (!customMarkdown.isNullOrBlank()) {
            runCatching {
                webDavClient.putBytes(mdUrl, customMarkdown.toByteArray(Charsets.UTF_8), "text/markdown; charset=utf-8")
            }
        } else {
            val existingMd = runCatching { webDavClient.getText(mdUrl) }.getOrNull()
            if (existingMd == null) {
                val defaultMd = "# $cleanAppName\n\n- **Paquete:** `$packageName`\n- **Versión:** $cleanVersion\n- **Android mínimo:** ${com.example.model.SdkVersionUtil.formatMinSdk(minSdk)}\n"
                runCatching {
                    webDavClient.putBytes(mdUrl, defaultMd.toByteArray(Charsets.UTF_8), "text/markdown; charset=utf-8")
                }
            }
        }

        return targetFileName
    }

    suspend fun loadOrCreateMarkdown(settings: ServerSettings, app: StoreApp): String {
        webDavClient.updateSettings(settings)
        val existing = webDavClient.getText(app.mdUrl)
        if (existing != null) return existing

        val defaultMd = "# ${app.name}\n\nAñade aquí la descripción de **${app.name}** en Markdown.\n"
        runCatching {
            webDavClient.putBytes(app.mdUrl, defaultMd.toByteArray(Charsets.UTF_8), "text/markdown; charset=utf-8")
        }
        return defaultMd
    }

    suspend fun saveMarkdown(settings: ServerSettings, app: StoreApp, markdown: String) {
        webDavClient.updateSettings(settings)
        webDavClient.putBytes(app.mdUrl, markdown.toByteArray(Charsets.UTF_8), "text/markdown; charset=utf-8")
    }

    suspend fun deleteVersion(settings: ServerSettings, version: StoreVersion) {
        webDavClient.updateSettings(settings)
        webDavClient.delete(version.url)
    }

    suspend fun deleteAllOldVersions(settings: ServerSettings, apps: List<StoreApp>): Pair<Int, Long> {
        webDavClient.updateSettings(settings)
        var deletedCount = 0
        var freedBytes = 0L
        for (app in apps) {
            if (app.versions.size > 1) {
                val oldVersions = app.versions.drop(1)
                for (old in oldVersions) {
                    webDavClient.delete(old.url)
                    deletedCount++
                    freedBytes += old.sizeBytes
                }
            }
        }
        return deletedCount to freedBytes
    }

    suspend fun moveOrCopyStoreToTarget(
        sourceSettings: ServerSettings,
        destSettings: ServerSettings,
        copyOnly: Boolean,
        tempCacheDir: File,
        onProgress: (detail: String, movedCount: Int, totalCount: Int) -> Unit
    ): Int {
        val sourceClient = webDavClient.withSettings(sourceSettings)
        val destClient = webDavClient.withSettings(destSettings)
        val destRoot = destSettings.normalizedBaseUrl
        if (isSameWebDavHostAndAuth(sourceSettings, destSettings) && destRoot == sourceSettings.normalizedBaseUrl) {
            throw IllegalArgumentException("La ruta de destino es igual a la ruta actual.")
        }

        val sameServer = isSameWebDavHostAndAuth(sourceSettings, destSettings)
        val destApksRoot = destSettings.apksBaseUrl
        val destMdRoot = destSettings.mdBaseUrl

        runCatching { ensureCollectionIfMissing(destClient, destRoot) }
        ensureCollectionIfMissing(destClient, destApksRoot)
        ensureCollectionIfMissing(destClient, destMdRoot)

        val rootEntries = sourceClient.propfind(sourceSettings.normalizedBaseUrl)
        val appDirs = if (rootEntries.any { it.isDir && it.name == "apks" }) {
            sourceClient.propfind(sourceSettings.apksBaseUrl).filter { it.isDir }
        } else emptyList()

        val mdFiles = if (rootEntries.any { it.isDir && it.name == "md" }) {
            sourceClient.propfind(sourceSettings.mdBaseUrl).filter { !it.isDir }
        } else emptyList()

        val legacyRootApks = rootEntries.filter { !it.isDir && apkRegex.containsMatchIn(it.name) }
        val totalItems = appDirs.size + mdFiles.size + legacyRootApks.size
        var processed = 0
        val verb = if (copyOnly) "Copiando" else "Moviendo"
        val verbPast = if (copyOnly) "Copiado" else "Movido"

        // Move/Copy each apks/<appName>/ folder
        for (dir in appDirs) {
            onProgress("$verb apks/${dir.name}/…", processed, totalItems)
            val destAppDir = "${destApksRoot}${encodePathSegment(dir.name)}/"
            val movedDirectly = if (sameServer && !copyOnly) {
                runCatching { sourceClient.move(dir.url, destAppDir) }.getOrDefault(false)
            } else false

            if (!movedDirectly) {
                ensureCollectionIfMissing(destClient, destAppDir)
                val files = sourceClient.propfind(dir.url).filter { !it.isDir }
                for (f in files) {
                    val destFileUrl = "${destAppDir}${encodePathSegment(f.name)}"
                    val movedFile = if (sameServer && !copyOnly) {
                        runCatching { sourceClient.move(f.url, destFileUrl) }.getOrDefault(false)
                    } else false
                    if (!movedFile) {
                        transferWebDavFile(
                            sourceClient = sourceClient,
                            destClient = destClient,
                            sourceUrl = f.url,
                            destUrl = destFileUrl,
                            deleteSource = !copyOnly,
                            tempCacheDir = tempCacheDir
                        )
                    }
                }
                if (!copyOnly) {
                    runCatching { sourceClient.delete(dir.url) }
                }
            }
            processed++
            onProgress("$verbPast apks/${dir.name}/", processed, totalItems)
        }

        // Move/Copy each md/<appName>.md file
        for (mdFile in mdFiles) {
            onProgress("$verb md/${mdFile.name}…", processed, totalItems)
            val destMdUrl = "${destMdRoot}${encodePathSegment(mdFile.name)}"
            val movedDirectly = if (sameServer && !copyOnly) {
                runCatching { sourceClient.move(mdFile.url, destMdUrl) }.getOrDefault(false)
            } else false
            if (!movedDirectly) {
                transferWebDavFile(
                    sourceClient = sourceClient,
                    destClient = destClient,
                    sourceUrl = mdFile.url,
                    destUrl = destMdUrl,
                    deleteSource = !copyOnly,
                    tempCacheDir = tempCacheDir
                )
            }
            processed++
            onProgress("$verbPast md/${mdFile.name}", processed, totalItems)
        }

        // Move/Copy legacy root APKs into dest root/apks/<appName>/
        for (legacy in legacyRootApks) {
            val baseName = legacy.name.replace(apkRegex, "")
            onProgress("$verb ${legacy.name}…", processed, totalItems)
            val destAppDir = "${destApksRoot}${encodePathSegment(baseName)}/"
            destClient.mkcol(destAppDir)
            val destApkUrl = "${destAppDir}${encodePathSegment(legacy.name)}"
            val movedDirectly = if (sameServer && !copyOnly) {
                runCatching { sourceClient.move(legacy.url, destApkUrl) }.getOrDefault(false)
            } else false
            if (!movedDirectly) {
                transferWebDavFile(
                    sourceClient = sourceClient,
                    destClient = destClient,
                    sourceUrl = legacy.url,
                    destUrl = destApkUrl,
                    deleteSource = !copyOnly,
                    tempCacheDir = tempCacheDir
                )
            }
            processed++
            onProgress("$verbPast ${legacy.name}", processed, totalItems)
        }

        return processed
    }

    suspend fun moveOrCopyAppToTarget(
        app: StoreApp,
        sourceSettings: ServerSettings,
        destSettings: ServerSettings,
        copyOnly: Boolean,
        tempCacheDir: File,
        onProgress: (detail: String, bytesDone: Long, bytesTotal: Long) -> Unit
    ) {
        val sourceClient = webDavClient.withSettings(sourceSettings)
        val destClient = webDavClient.withSettings(destSettings)
        val sameServer = isSameWebDavHostAndAuth(sourceSettings, destSettings)
        if (sameServer && destSettings.normalizedBaseUrl == sourceSettings.normalizedBaseUrl) {
            throw IllegalArgumentException("El destino es igual a la ruta actual.")
        }

        runCatching { ensureCollectionIfMissing(destClient, destSettings.normalizedBaseUrl) }
        ensureCollectionIfMissing(destClient, destSettings.apksBaseUrl)
        ensureCollectionIfMissing(destClient, destSettings.mdBaseUrl)

        val destAppDir = buildAppDirUrl(destSettings, app.name)
        val destMdUrl = buildMdUrl(destSettings, app.name)
        val totalBytes = app.versions.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        var completedBytes = 0L

        val dirUrl = app.dirUrl
        if (dirUrl != null) {
            onProgress("${if (copyOnly) "Copiando" else "Moviendo"} ${app.name}…", 0L, totalBytes)
            val movedDirDirectly = if (sameServer && !copyOnly) {
                runCatching { sourceClient.move(dirUrl, destAppDir) }.getOrDefault(false)
            } else false

            if (!movedDirDirectly) {
                ensureCollectionIfMissing(destClient, destAppDir)
                val files = sourceClient.propfind(dirUrl).filter { !it.isDir }
                for (f in files) {
                    val destFileUrl = "${destAppDir}${encodePathSegment(f.name)}"
                    val movedFile = if (sameServer && !copyOnly) {
                        runCatching { sourceClient.move(f.url, destFileUrl) }.getOrDefault(false)
                    } else false
                    if (!movedFile) {
                        val baseCompleted = completedBytes
                        transferWebDavFile(
                            sourceClient = sourceClient,
                            destClient = destClient,
                            sourceUrl = f.url,
                            destUrl = destFileUrl,
                            deleteSource = !copyOnly,
                            tempCacheDir = tempCacheDir,
                            onByteProgress = { fileDone, _ ->
                                val shownTotal = if (totalBytes > 0L) totalBytes else (baseCompleted + fileDone)
                                onProgress("${if (copyOnly) "Copiando" else "Moviendo"} ${f.name}", baseCompleted + fileDone, shownTotal)
                            }
                        )
                    }
                    completedBytes += f.sizeBytes.coerceAtLeast(0L)
                    onProgress("${if (copyOnly) "Copiado" else "Movido"} ${f.name}", completedBytes, totalBytes)
                }
                if (!copyOnly) {
                    runCatching { sourceClient.delete(dirUrl) }
                }
            }
        } else {
            destClient.mkcol(destAppDir)
            for (v in app.versions) {
                val destFileUrl = "${destAppDir}${encodePathSegment(v.fileName)}"
                val movedFile = if (sameServer && !copyOnly) {
                    runCatching { sourceClient.move(v.url, destFileUrl) }.getOrDefault(false)
                } else false
                if (!movedFile) {
                    val baseCompleted = completedBytes
                    transferWebDavFile(
                        sourceClient = sourceClient,
                        destClient = destClient,
                        sourceUrl = v.url,
                        destUrl = destFileUrl,
                        deleteSource = !copyOnly,
                        tempCacheDir = tempCacheDir,
                        onByteProgress = { fileDone, _ ->
                            val shownTotal = if (totalBytes > 0L) totalBytes else (baseCompleted + fileDone)
                            onProgress("${if (copyOnly) "Copiando" else "Moviendo"} ${v.fileName}", baseCompleted + fileDone, shownTotal)
                        }
                    )
                }
                completedBytes += v.sizeBytes.coerceAtLeast(0L)
            }
        }

        // Also move/copy markdown description if it exists on source
        val sourceMdText = runCatching { sourceClient.getText(app.mdUrl) }.getOrNull()
        if (sourceMdText != null) {
            val movedMdDirectly = if (sameServer && !copyOnly) {
                runCatching { sourceClient.move(app.mdUrl, destMdUrl) }.getOrDefault(false)
            } else false
            if (!movedMdDirectly) {
                destClient.putBytes(destMdUrl, sourceMdText.toByteArray(Charsets.UTF_8), "text/markdown; charset=utf-8")
                if (!copyOnly) {
                    runCatching { sourceClient.delete(app.mdUrl) }
                }
            }
        }
    }

    private suspend fun ensureCollectionIfMissing(client: WebDavClient, dirUrl: String) {
        val exists = try {
            client.propfind(dirUrl)
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            false
        }
        if (!exists) {
            client.mkcol(dirUrl)
        }
    }

    private fun isSameWebDavHostAndAuth(a: ServerSettings, b: ServerSettings): Boolean {
        val uriA = runCatching { URI(a.normalizedBaseUrl) }.getOrNull() ?: return false
        val uriB = runCatching { URI(b.normalizedBaseUrl) }.getOrNull() ?: return false
        val portA = if (uriA.port > 0) uriA.port else if (uriA.scheme.equals("https", true)) 443 else 80
        val portB = if (uriB.port > 0) uriB.port else if (uriB.scheme.equals("https", true)) 443 else 80
        return uriA.scheme.equals(uriB.scheme, true) &&
            uriA.host.equals(uriB.host, true) &&
            portA == portB &&
            a.username == b.username &&
            a.password == b.password
    }

    private suspend fun transferWebDavFile(
        sourceClient: WebDavClient,
        destClient: WebDavClient,
        sourceUrl: String,
        destUrl: String,
        deleteSource: Boolean,
        tempCacheDir: File,
        onByteProgress: (Long, Long) -> Unit = { _, _ -> }
    ) {
        val tmpDir = File(tempCacheDir, "move_tmp").apply { mkdirs() }
        val tmpFile = File(tmpDir, "move_${System.nanoTime()}.bin")
        try {
            sourceClient.downloadToOutputStream(
                url = sourceUrl,
                outputProvider = { tmpFile.outputStream() },
                onProgress = { _, _ -> }
            )
            val contentType = when {
                sourceUrl.endsWith(".apk", true) -> "application/vnd.android.package-archive"
                sourceUrl.endsWith(".md", true) -> "text/markdown; charset=utf-8"
                sourceUrl.endsWith(".json", true) -> "application/json; charset=utf-8"
                sourceUrl.endsWith(".png", true) -> "image/png"
                else -> "application/octet-stream"
            }
            destClient.putFileStreaming(destUrl, tmpFile, contentType, onByteProgress)
            if (deleteSource) {
                sourceClient.delete(sourceUrl)
            }
        } finally {
            runCatching { tmpFile.delete() }
        }
    }

    private fun compareVersionsDesc(a: StoreVersion, b: StoreVersion): Int {
        val partsA = extractVersionNumbers(BackupTimestampUtil.stripTrailingTimestamp(a.label))
        val partsB = extractVersionNumbers(BackupTimestampUtil.stripTrailingTimestamp(b.label))
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val numA = partsA.getOrElse(i) { 0L }
            val numB = partsB.getOrElse(i) { 0L }
            if (numB != numA) return numB.compareTo(numA)
        }
        if (a.versionCode > 0L && b.versionCode > 0L && b.versionCode != a.versionCode) {
            return b.versionCode.compareTo(a.versionCode)
        }
        val tsCmp = b.backupTimestampMillis.compareTo(a.backupTimestampMillis)
        if (tsCmp != 0) return tsCmp
        val modCmp = b.lastModifiedMillis.compareTo(a.lastModifiedMillis)
        if (modCmp != 0) return modCmp
        return b.fileName.compareTo(a.fileName, ignoreCase = true)
    }

    private fun extractVersionNumbers(label: String): List<Long> {
        val match = Regex("""\d+(\.\d+)*""").find(label)?.value ?: return listOf(0L)
        return match.split(".").mapNotNull { it.toLongOrNull() }
    }

    private fun buildAppDirUrl(settings: ServerSettings, appName: String): String {
        return "${settings.apksBaseUrl}${encodePathSegment(appName)}/"
    }

    private fun buildMdUrl(settings: ServerSettings, appName: String): String {
        return "${settings.mdBaseUrl}${encodePathSegment("$appName.md")}"
    }

    private fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }

    private fun sanitizeFilePart(s: String): String {
        return s.trim().replace(Regex("""[\\/:*?"<>|]"""), "").replace(Regex("""\s+"""), " ")
    }

    private fun sanitizeVersionPart(s: String): String {
        return s.trim().replace(Regex("""[\\/:*?"<>|]"""), "").replace(Regex("""\s+"""), "-")
    }

    private class MutableAppBuilder(
        val key: String,
        val name: String,
        val mdUrl: String,
        var dirUrl: String? = null,
        var iconUrl: String? = null,
        var packageName: String? = null,
        var minSdk: Int = 0,
        val versions: MutableList<StoreVersion> = mutableListOf()
    )

    private data class ParsedMeta(
        val appName: String,
        val packageName: String,
        val minSdk: Int,
        val versions: Map<String, ParsedVersionMeta>
    )

    private data class ParsedVersionMeta(
        val versionName: String,
        val versionCode: Long,
        val minSdk: Int,
        val sizeBytes: Long
    )

    private fun parseMetaJson(jsonText: String): ParsedMeta? {
        return runCatching {
            val root = JSONObject(jsonText)
            val versionsObj = root.optJSONObject("versions")
            val versionsMap = mutableMapOf<String, ParsedVersionMeta>()
            if (versionsObj != null) {
                val keys = versionsObj.keys()
                while (keys.hasNext()) {
                    val fileName = keys.next()
                    val vObj = versionsObj.optJSONObject(fileName) ?: continue
                    versionsMap[fileName] = ParsedVersionMeta(
                        versionName = vObj.optString("versionName", ""),
                        versionCode = vObj.optLong("versionCode", 0L),
                        minSdk = vObj.optInt("minSdk", 0),
                        sizeBytes = vObj.optLong("sizeBytes", 0L)
                    )
                }
            }
            ParsedMeta(
                appName = root.optString("appName", ""),
                packageName = root.optString("packageName", ""),
                minSdk = root.optInt("minSdk", 0),
                versions = versionsMap
            )
        }.getOrNull()
    }

    private fun buildUpdatedMetaJson(
        existing: ParsedMeta?,
        appName: String,
        packageName: String,
        minSdk: Int,
        fileName: String,
        versionName: String,
        versionCode: Long,
        sizeBytes: Long
    ): String {
        val versionsJson = JSONObject()
        existing?.versions?.forEach { (k, v) ->
            versionsJson.put(
                k,
                JSONObject().apply {
                    put("versionName", v.versionName)
                    put("versionCode", v.versionCode)
                    put("minSdk", v.minSdk)
                    put("sizeBytes", v.sizeBytes)
                }
            )
        }
        versionsJson.put(
            fileName,
            JSONObject().apply {
                put("versionName", versionName)
                put("versionCode", versionCode)
                put("minSdk", minSdk)
                put("sizeBytes", sizeBytes)
            }
        )
        return JSONObject().apply {
            put("appName", appName)
            put("packageName", packageName.ifBlank { existing?.packageName.orEmpty() })
            put("minSdk", if (minSdk > 0) minSdk else (existing?.minSdk ?: 0))
            put("versions", versionsJson)
        }.toString(2)
    }
}
