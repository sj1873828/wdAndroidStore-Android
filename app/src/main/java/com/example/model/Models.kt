package com.example.model

enum class AppThemeMode(val label: String) {
    DARK("Oscuro"),
    LIGHT("Claro"),
    SYSTEM("Sistema")
}

enum class UiFormFactorMode(val label: String) {
    AUTO("Automático"),
    MOBILE("Móvil"),
    TV("Android TV")
}

enum class SortMode(val label: String) {
    DATE_DESC("Fecha ↓ (recientes)"),
    DATE_ASC("Fecha ↑ (antiguas)"),
    NAME_ASC("Nombre (A–Z)"),
    NAME_DESC("Nombre (Z–A)"),
    SIZE_DESC("Tamaño ↓ (mayor)"),
    SIZE_ASC("Tamaño ↑ (menor)"),
    CACHE_DESC("Caché ↓ (mayor)"),
    CACHE_ASC("Caché ↑ (menor)")
}

enum class StoreFilterMode(val label: String) {
    ALL("Todas"),
    INSTALLED("Instaladas"),
    NOT_INSTALLED("No instaladas"),
    UPDATES("Con actualización"),
    FAVORITES("Favoritos")
}

enum class InstalledFilterMode(val label: String) {
    USER("Usuario"),
    ALL("Todas"),
    BACKED_UP("Con backup"),
    NOT_BACKED_UP("Sin backup")
}

enum class InstalledStoreStatus {
    NOT_IN_STORE,
    BACKED_UP_SAME_VERSION,
    UPDATE_AVAILABLE_FOR_STORE
}

data class WebDavServerProfile(
    val id: String,
    val name: String,
    val activeRootUrl: String = ServerSettings.DEFAULT_WEBDAV_URL,
    val rootUrls: List<String> = listOf(ServerSettings.DEFAULT_WEBDAV_URL),
    val username: String = "",
    val password: String = ""
) {
    val normalizedActiveRootUrl: String
        get() = ServerSettings.normalizeRootUrl(activeRootUrl)

    fun toServerSettingsForRoot(rootUrl: String = activeRootUrl): ServerSettings {
        val norm = ServerSettings.normalizeRootUrl(rootUrl)
        val roots = (rootUrls.map { ServerSettings.normalizeRootUrl(it) } + norm).distinct()
        return ServerSettings(
            activeServerId = id,
            servers = listOf(copy(activeRootUrl = norm, rootUrls = roots))
        )
    }
}

data class MoveDestinationOption(
    val serverId: String,
    val serverName: String,
    val rootUrl: String,
    val isSameServer: Boolean
)

data class ServerSettings(
    val activeServerId: String = DEFAULT_SERVER_ID,
    val servers: List<WebDavServerProfile> = listOf(defaultServerProfile()),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val uiMode: UiFormFactorMode = UiFormFactorMode.AUTO,
    val storeSortMode: SortMode = SortMode.DATE_DESC,
    val installedSortMode: SortMode = SortMode.DATE_DESC,
    val hasRequestedInitialPermissions: Boolean = false,
    val repositories: List<RepoConfig> = RepoConfig.defaultRepositories(),
    val repoSortMode: RepoSortMode = RepoSortMode.RECENTLY_UPDATED,
    val unattendedInstallEnabled: Boolean = false,
    val libreTranslateUrl: String = DEFAULT_LIBRETRANSLATE_URL,
    val libreTranslateApiKey: String = ""
) {
    val activeServer: WebDavServerProfile
        get() = servers.firstOrNull { it.id == activeServerId }
            ?: servers.firstOrNull()
            ?: defaultServerProfile()

    val baseUrl: String
        get() = activeServer.normalizedActiveRootUrl

    val savedRootUrls: List<String>
        get() = activeServer.rootUrls

    val username: String
        get() = activeServer.username

    val password: String
        get() = activeServer.password

    val normalizedBaseUrl: String
        get() = activeServer.normalizedActiveRootUrl

    val apksBaseUrl: String
        get() = "${normalizedBaseUrl}apks/"

    val mdBaseUrl: String
        get() = "${normalizedBaseUrl}md/"

    fun allMoveDestinations(): List<MoveDestinationOption> {
        val currentServerId = activeServer.id
        val currentRoot = normalizedBaseUrl
        val out = mutableListOf<MoveDestinationOption>()
        // Same server other roots first
        activeServer.rootUrls
            .map { normalizeRootUrl(it) }
            .distinct()
            .filter { it != currentRoot }
            .forEach { root ->
                out.add(
                    MoveDestinationOption(
                        serverId = activeServer.id,
                        serverName = activeServer.name,
                        rootUrl = root,
                        isSameServer = true
                    )
                )
            }
        // Other servers and all their roots
        servers.filter { it.id != currentServerId }.forEach { srv ->
            val roots = (srv.rootUrls + srv.activeRootUrl)
                .map { normalizeRootUrl(it) }
                .distinct()
            roots.forEach { root ->
                out.add(
                    MoveDestinationOption(
                        serverId = srv.id,
                        serverName = srv.name,
                        rootUrl = root,
                        isSameServer = false
                    )
                )
            }
        }
        return out
    }

    fun libreTranslateEndpoint(): String {
        val base = normalizeLibreTranslateUrl(libreTranslateUrl).trimEnd('/')
        return "$base/translate"
    }

    companion object {
        const val DEFAULT_SERVER_ID = "default"
        const val DEFAULT_WEBDAV_URL = "http://192.168.1.116/dav/store/android/"
        const val DEFAULT_LIBRETRANSLATE_URL = "http://192.168.1.116:5001/"

        fun defaultServerProfile(): WebDavServerProfile = WebDavServerProfile(
            id = DEFAULT_SERVER_ID,
            name = "Servidor Principal",
            activeRootUrl = DEFAULT_WEBDAV_URL,
            rootUrls = listOf(DEFAULT_WEBDAV_URL)
        )

        fun normalizeRootUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return DEFAULT_WEBDAV_URL
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        fun normalizeLibreTranslateUrl(raw: String): String {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return DEFAULT_LIBRETRANSLATE_URL
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed = "http://$trimmed"
            }
            var clean = trimmed.trimEnd('/')
            if (clean.endsWith("/translate", ignoreCase = true)) {
                clean = clean.dropLast("/translate".length).trimEnd('/')
            }
            return if (clean.isBlank()) DEFAULT_LIBRETRANSLATE_URL else "$clean/"
        }
    }
}

data class DavEntry(
    val name: String,
    val url: String,
    val isDir: Boolean,
    val lastModifiedMillis: Long,
    val sizeBytes: Long
)

data class StoreVersion(
    val fileName: String,
    val label: String,
    val url: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val isLegacyRoot: Boolean = false,
    val packageName: String? = null,
    val versionName: String? = null,
    val versionCode: Long = 0L,
    val minSdk: Int = 0
) {
    val backupTimestampMillis: Long
        get() = BackupTimestampUtil.extractTimestampMillis(fileName).takeIf { it > 0L }
            ?: lastModifiedMillis
}

data class StoreApp(
    val key: String,
    val name: String,
    val packageName: String? = null,
    val iconUrl: String? = null,
    val mdUrl: String,
    val markdownText: String? = null,
    val dirUrl: String? = null,
    val versions: List<StoreVersion>,
    val latest: StoreVersion,
    val minSdk: Int = 0
) {
    val latestBackupTimestampMillis: Long
        get() = versions.maxOfOrNull { it.backupTimestampMillis } ?: latest.backupTimestampMillis
}

object BackupTimestampUtil {
    private val dateTimePatterns = listOf(
        // 20261120-163143 or 20261120_163143 or 20261120T163143
        Regex("""(?<!\d)((?:19|20)\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])[-_.T ]([01]\d|2[0-3])([0-5]\d)([0-5]\d)(?!\d)"""),
        // 2026-11-20-16-31-43, 2026.11.20-163143, 2026-11-20_16:31:43, 2026.11.20_16.31.43
        Regex("""(?<!\d)((?:19|20)\d{2})[._-](0[1-9]|1[0-2])[._-](0[1-9]|[12]\d|3[01])[-_.T ]([01]\d|2[0-3])[._:-]?([0-5]\d)[._:-]?([0-5]\d)(?!\d)"""),
        // 20261120163143
        Regex("""(?<!\d)((?:19|20)\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])([01]\d|2[0-3])([0-5]\d)([0-5]\d)(?!\d)""")
    )

    private val dateOnlyPatterns = listOf(
        Regex("""(?<!\d)((?:19|20)\d{2})[._-](0[1-9]|1[0-2])[._-](0[1-9]|[12]\d|3[01])(?!\d)"""),
        Regex("""(?<!\d)((?:19|20)\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])(?!\d)""")
    )

    private val trailingStampRegex = Regex(
        """[-_ ](?:(?:19|20)\d{2}[._-]?(?:0[1-9]|1[0-2])[._-]?(?:0[1-9]|[12]\d|3[01])(?:[-_.T ]?(?:[01]\d|2[0-3])[._:-]?[0-5]\d[._:-]?[0-5]\d)?)(?:-\d+)?$"""
    )

    fun extractTimestampMillis(fileNameOrLabel: String): Long {
        if (fileNameOrLabel.isBlank()) return 0L
        val base = fileNameOrLabel.removeSuffix(".apk").removeSuffix(".APK")

        var bestMillis = 0L
        for (regex in dateTimePatterns) {
            for (match in regex.findAll(base)) {
                val millis = parseCalendarMillis(
                    year = match.groupValues[1].toInt(),
                    month = match.groupValues[2].toInt(),
                    day = match.groupValues[3].toInt(),
                    hour = match.groupValues[4].toInt(),
                    minute = match.groupValues[5].toInt(),
                    second = match.groupValues[6].toInt()
                )
                if (millis > bestMillis) bestMillis = millis
            }
        }
        if (bestMillis > 0L) return bestMillis

        for (regex in dateOnlyPatterns) {
            for (match in regex.findAll(base)) {
                val millis = parseCalendarMillis(
                    year = match.groupValues[1].toInt(),
                    month = match.groupValues[2].toInt(),
                    day = match.groupValues[3].toInt(),
                    hour = 0,
                    minute = 0,
                    second = 0
                )
                if (millis > bestMillis) bestMillis = millis
            }
        }
        return bestMillis
    }

    fun stripTrailingTimestamp(label: String): String {
        return label.replace(trailingStampRegex, "").trim()
    }

    private fun parseCalendarMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int
    ): Long {
        return runCatching {
            java.util.Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(year, month - 1, day, hour, minute, second)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.getOrDefault(0L)
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val apkPath: String,
    val apkSizeBytes: Long,
    val cacheSizeBytes: Long = 0L,
    val minSdk: Int,
    val targetSdk: Int,
    val isSystemApp: Boolean,
    val lastUpdateTime: Long,
    val storeStatus: InstalledStoreStatus = InstalledStoreStatus.NOT_IN_STORE,
    val matchedStoreAppName: String? = null,
    val storeLatestVersionLabel: String? = null,
    val signerSha256: String = "",
    val installedOriginRepoId: String = "",
    val installedOriginRepoName: String = ""
)

data class UpdateCandidate(
    val installedApp: InstalledAppInfo,
    val storeApp: StoreApp
)

data class LocalApkMetadata(
    val filePath: String,
    val originalFileName: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val sizeBytes: Long,
    val iconPngBytes: ByteArray?
)

data class PendingInstallRecord(
    val packageName: String,
    val versionCode: Long,
    val appName: String,
    val fileUriString: String,
    val filePath: String?
)

data class TransferProgress(
    val isActive: Boolean = false,
    val title: String = "",
    val detail: String = "",
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val isCancellable: Boolean = true
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else -1f
}

object SdkVersionUtil {
    fun formatMinSdk(minSdk: Int): String {
        if (minSdk <= 0) return "Android (N/D)"
        val ver = when (minSdk) {
            1 -> "1.0"
            2 -> "1.1"
            3 -> "1.5"
            4 -> "1.6"
            5 -> "2.0"
            6 -> "2.0.1"
            7 -> "2.1"
            8 -> "2.2"
            9, 10 -> "2.3"
            11, 12, 13 -> "3.0"
            14, 15 -> "4.0"
            16 -> "4.1"
            17 -> "4.2"
            18 -> "4.3"
            19, 20 -> "4.4"
            21 -> "5.0"
            22 -> "5.1"
            23 -> "6.0"
            24 -> "7.0"
            25 -> "7.1"
            26 -> "8.0"
            27 -> "8.1"
            28 -> "9"
            29 -> "10"
            30 -> "11"
            31 -> "12"
            32 -> "12L"
            33 -> "13"
            34 -> "14"
            35 -> "15"
            36 -> "16"
            else -> "API $minSdk"
        }
        return if (ver.startsWith("API")) ver else "Android $ver+"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        return when {
            bytes >= 1_073_741_824L -> String.format(java.util.Locale.getDefault(), "%.2f GB", bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> String.format(java.util.Locale.getDefault(), "%.2f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1_024.0)
            else -> "$bytes B"
        }
    }
}

data class FavoriteAppEntry(
    val packageName: String = "",
    val name: String = "",
    val storeKey: String = "",
    val addedAtMillis: Long = 0L
)

object FavoritesUtil {

    fun normalizeName(raw: String): String {
        return raw.lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
    }

    fun isStoreAppFavorite(app: StoreApp, favorites: List<FavoriteAppEntry>): Boolean {
        if (favorites.isEmpty()) return false
        val appPkg = app.packageName?.trim().orEmpty()
        val appKey = app.key.trim()
        val appNormName = normalizeName(app.name)
        return favorites.any { entry ->
            val entryPkg = entry.packageName.trim()
            val entryKey = entry.storeKey.trim()
            val entryNormName = normalizeName(entry.name)
            when {
                entryPkg.isNotEmpty() && appPkg.isNotEmpty() ->
                    entryPkg.equals(appPkg, ignoreCase = true) ||
                        (entryKey.isNotEmpty() && entryKey.equals(appKey, ignoreCase = true))
                else ->
                    (entryKey.isNotEmpty() && entryKey.equals(appKey, ignoreCase = true)) ||
                        (appNormName.isNotEmpty() && appNormName == entryNormName)
            }
        }
    }

    fun isRepoAppFavorite(app: RepoApp, favorites: List<FavoriteAppEntry>): Boolean {
        if (favorites.isEmpty()) return false
        val appPkg = app.packageName.trim()
        val appNormName = normalizeName(app.name)
        return favorites.any { entry ->
            val entryPkg = entry.packageName.trim()
            val entryNormName = normalizeName(entry.name)
            when {
                entryPkg.isNotEmpty() && appPkg.isNotEmpty() ->
                    entryPkg.equals(appPkg, ignoreCase = true)
                entryPkg.isEmpty() ->
                    appNormName.isNotEmpty() && appNormName == entryNormName
                else -> false
            }
        }
    }

    fun isInstalledAppFavorite(app: InstalledAppInfo, favorites: List<FavoriteAppEntry>): Boolean {
        if (favorites.isEmpty()) return false
        val appPkg = app.packageName.trim()
        val appNormName = normalizeName(app.appName)
        return favorites.any { entry ->
            val entryPkg = entry.packageName.trim()
            val entryNormName = normalizeName(entry.name)
            when {
                entryPkg.isNotEmpty() && appPkg.isNotEmpty() ->
                    entryPkg.equals(appPkg, ignoreCase = true)
                entryPkg.isEmpty() ->
                    appNormName.isNotEmpty() && appNormName == entryNormName
                else -> false
            }
        }
    }

    fun toggleStoreAppFavorite(
        app: StoreApp,
        favorites: List<FavoriteAppEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FavoriteAppEntry> {
        return if (isStoreAppFavorite(app, favorites)) {
            val appPkg = app.packageName?.trim().orEmpty()
            val appKey = app.key.trim()
            val appNormName = normalizeName(app.name)
            favorites.filterNot { entry ->
                val entryPkg = entry.packageName.trim()
                val entryKey = entry.storeKey.trim()
                val entryNormName = normalizeName(entry.name)
                (entryPkg.isNotEmpty() && appPkg.isNotEmpty() && entryPkg.equals(appPkg, ignoreCase = true)) ||
                    (entryKey.isNotEmpty() && entryKey.equals(appKey, ignoreCase = true)) ||
                    ((entryPkg.isEmpty() || appPkg.isEmpty()) && appNormName.isNotEmpty() && appNormName == entryNormName)
            }
        } else {
            val newEntry = FavoriteAppEntry(
                packageName = app.packageName?.trim().orEmpty(),
                name = app.name,
                storeKey = app.key,
                addedAtMillis = nowMillis
            )
            deduplicate(favorites + newEntry)
        }
    }

    fun toggleRepoAppFavorite(
        app: RepoApp,
        favorites: List<FavoriteAppEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FavoriteAppEntry> {
        return if (isRepoAppFavorite(app, favorites)) {
            val appPkg = app.packageName.trim()
            val appNormName = normalizeName(app.name)
            favorites.filterNot { entry ->
                val entryPkg = entry.packageName.trim()
                val entryNormName = normalizeName(entry.name)
                (entryPkg.isNotEmpty() && entryPkg.equals(appPkg, ignoreCase = true)) ||
                    (entryPkg.isEmpty() && appNormName.isNotEmpty() && appNormName == entryNormName)
            }
        } else {
            val newEntry = FavoriteAppEntry(
                packageName = app.packageName.trim(),
                name = app.name,
                storeKey = app.name.lowercase(java.util.Locale.ROOT),
                addedAtMillis = nowMillis
            )
            deduplicate(favorites + newEntry)
        }
    }

    fun toggleInstalledAppFavorite(
        app: InstalledAppInfo,
        favorites: List<FavoriteAppEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FavoriteAppEntry> {
        return if (isInstalledAppFavorite(app, favorites)) {
            val appPkg = app.packageName.trim()
            val appNormName = normalizeName(app.appName)
            favorites.filterNot { entry ->
                val entryPkg = entry.packageName.trim()
                val entryNormName = normalizeName(entry.name)
                (entryPkg.isNotEmpty() && entryPkg.equals(appPkg, ignoreCase = true)) ||
                    (entryPkg.isEmpty() && appNormName.isNotEmpty() && appNormName == entryNormName)
            }
        } else {
            val storeKey = (app.matchedStoreAppName ?: app.appName).lowercase(java.util.Locale.ROOT)
            val newEntry = FavoriteAppEntry(
                packageName = app.packageName.trim(),
                name = app.matchedStoreAppName ?: app.appName,
                storeKey = storeKey,
                addedAtMillis = nowMillis
            )
            deduplicate(favorites + newEntry)
        }
    }

    fun parseFavoritesJson(rawJson: String): List<FavoriteAppEntry> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return runCatching {
            val parsed = org.json.JSONTokener(trimmed).nextValue()
            val arr: org.json.JSONArray? = when (parsed) {
                is org.json.JSONObject -> parsed.optJSONArray("favorites")
                is org.json.JSONArray -> parsed
                else -> null
            }
            if (arr == null) return@runCatching emptyList()
            val list = mutableListOf<FavoriteAppEntry>()
            for (i in 0 until arr.length()) {
                when (val item = arr.opt(i)) {
                    is org.json.JSONObject -> {
                        val pkg = item.optString("packageName", "").trim()
                        val name = item.optString("name", "").trim()
                        val key = item.optString("storeKey", "").trim()
                        val addedAt = item.optLong("addedAtMillis", 0L)
                        if (pkg.isNotEmpty() || name.isNotEmpty() || key.isNotEmpty()) {
                            list.add(
                                FavoriteAppEntry(
                                    packageName = pkg,
                                    name = name.ifBlank { pkg.ifBlank { key } },
                                    storeKey = key.ifBlank { name.lowercase(java.util.Locale.ROOT) },
                                    addedAtMillis = addedAt
                                )
                            )
                        }
                    }
                    is String -> {
                        val text = item.trim()
                        if (text.isNotEmpty()) {
                            list.add(
                                FavoriteAppEntry(
                                    packageName = if (text.contains(".")) text else "",
                                    name = text,
                                    storeKey = text.lowercase(java.util.Locale.ROOT),
                                    addedAtMillis = 0L
                                )
                            )
                        }
                    }
                }
            }
            deduplicate(list)
        }.getOrDefault(emptyList())
    }

    fun serializeFavoritesJson(
        favorites: List<FavoriteAppEntry>,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val clean = deduplicate(favorites)
        val arr = org.json.JSONArray()
        for (fav in clean) {
            arr.put(
                org.json.JSONObject().apply {
                    put("packageName", fav.packageName)
                    put("name", fav.name)
                    put("storeKey", fav.storeKey)
                    put("addedAtMillis", fav.addedAtMillis)
                }
            )
        }
        return org.json.JSONObject().apply {
            put("version", 1)
            put("updatedAt", updatedAtMillis)
            put("favorites", arr)
        }.toString(2)
    }

    private fun deduplicate(list: List<FavoriteAppEntry>): List<FavoriteAppEntry> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<FavoriteAppEntry>()
        for (item in list) {
            val id = item.packageName.trim().lowercase(java.util.Locale.ROOT).ifBlank {
                item.storeKey.trim().lowercase(java.util.Locale.ROOT).ifBlank {
                    normalizeName(item.name)
                }
            }
            if (id.isNotBlank() && seen.add(id)) {
                result.add(item)
            }
        }
        return result
    }
}

object StoreFilterSortUtil {

    fun findMatchedInstalled(
        storeApp: StoreApp,
        installedByPkg: Map<String, InstalledAppInfo>,
        installedByName: Map<String, InstalledAppInfo>
    ): InstalledAppInfo? {
        storeApp.packageName?.let { pkg ->
            installedByPkg[pkg.lowercase(java.util.Locale.ROOT)]?.let { return it }
        }
        val norm = FavoritesUtil.normalizeName(storeApp.name)
        return installedByName[norm]
    }

    fun filterAndSort(
        storeApps: List<StoreApp>,
        installedApps: List<InstalledAppInfo>,
        updateCandidates: List<UpdateCandidate>,
        favorites: List<FavoriteAppEntry>,
        searchQuery: String,
        filterMode: StoreFilterMode,
        sortMode: SortMode
    ): List<Pair<StoreApp, InstalledAppInfo?>> {
        val installedByPkg = installedApps.associateBy { it.packageName.lowercase(java.util.Locale.ROOT) }
        val installedByName = installedApps.associateBy { FavoritesUtil.normalizeName(it.appName) }
        val updateKeys = updateCandidates.map { it.storeApp.key }.toSet()
        val q = searchQuery.trim().lowercase(java.util.Locale.ROOT)

        val filtered = storeApps.map { app ->
            app to findMatchedInstalled(app, installedByPkg, installedByName)
        }.filter { (app, matched) ->
            val matchesSearch = q.isEmpty() ||
                app.name.lowercase(java.util.Locale.ROOT).contains(q) ||
                (app.packageName?.lowercase(java.util.Locale.ROOT)?.contains(q) == true) ||
                (app.markdownText?.lowercase(java.util.Locale.ROOT)?.contains(q) == true)
            val matchesFilter = when (filterMode) {
                StoreFilterMode.ALL -> true
                StoreFilterMode.INSTALLED -> matched != null
                StoreFilterMode.NOT_INSTALLED -> matched == null
                StoreFilterMode.UPDATES -> app.key in updateKeys
                StoreFilterMode.FAVORITES -> FavoritesUtil.isStoreAppFavorite(app, favorites)
            }
            matchesSearch && matchesFilter
        }

        return when (sortMode) {
            SortMode.DATE_DESC -> filtered.sortedWith(
                compareByDescending<Pair<StoreApp, InstalledAppInfo?>> { (app, _) ->
                    app.latestBackupTimestampMillis
                }.thenBy { (app, _) -> app.name.lowercase(java.util.Locale.ROOT) }
            )
            SortMode.DATE_ASC -> filtered.sortedWith(
                compareBy<Pair<StoreApp, InstalledAppInfo?>> { (app, _) ->
                    app.latestBackupTimestampMillis
                }.thenBy { (app, _) -> app.name.lowercase(java.util.Locale.ROOT) }
            )
            SortMode.NAME_ASC -> filtered.sortedBy { (app, _) -> app.name.lowercase(java.util.Locale.ROOT) }
            SortMode.NAME_DESC -> filtered.sortedByDescending { (app, _) -> app.name.lowercase(java.util.Locale.ROOT) }
            SortMode.SIZE_DESC -> filtered.sortedByDescending { (app, _) -> app.latest.sizeBytes }
            SortMode.SIZE_ASC -> filtered.sortedBy { (app, _) -> app.latest.sizeBytes }
            SortMode.CACHE_DESC -> filtered.sortedByDescending { (_, matched) -> matched?.cacheSizeBytes ?: -1L }
            SortMode.CACHE_ASC -> filtered.sortedBy { (_, matched) -> matched?.cacheSizeBytes ?: Long.MAX_VALUE }
        }
    }
}

object InstalledFilterSortUtil {

    fun buildStoreMarkdownLookup(storeApps: List<StoreApp>): Pair<Map<String, String>, Map<String, String>> {
        val byPkg = mutableMapOf<String, String>()
        val byNormName = mutableMapOf<String, String>()
        for (s in storeApps) {
            val md = s.markdownText ?: continue
            s.packageName?.lowercase(java.util.Locale.ROOT)?.let { byPkg[it] = md }
            val norm = FavoritesUtil.normalizeName(s.name)
            if (norm.isNotEmpty()) byNormName[norm] = md
        }
        return byPkg to byNormName
    }

    fun filterAndSort(
        installedApps: List<InstalledAppInfo>,
        storeMarkdownLookup: Pair<Map<String, String>, Map<String, String>>,
        searchQuery: String,
        filterMode: InstalledFilterMode,
        sortMode: SortMode
    ): List<InstalledAppInfo> {
        val (mdByPkg, mdByName) = storeMarkdownLookup
        val q = searchQuery.trim().lowercase(java.util.Locale.ROOT)
        val filtered = installedApps.filter { app ->
            val linkedMd = mdByPkg[app.packageName.lowercase(java.util.Locale.ROOT)]
                ?: app.matchedStoreAppName?.let { mdByName[FavoritesUtil.normalizeName(it)] }
                ?: mdByName[FavoritesUtil.normalizeName(app.appName)]
            val matchesSearch = q.isEmpty() ||
                app.appName.lowercase(java.util.Locale.ROOT).contains(q) ||
                app.packageName.lowercase(java.util.Locale.ROOT).contains(q) ||
                (linkedMd?.lowercase(java.util.Locale.ROOT)?.contains(q) == true)
            val matchesFilter = when (filterMode) {
                InstalledFilterMode.USER -> !app.isSystemApp
                InstalledFilterMode.ALL -> true
                InstalledFilterMode.BACKED_UP -> app.storeStatus == InstalledStoreStatus.BACKED_UP_SAME_VERSION
                InstalledFilterMode.NOT_BACKED_UP -> app.storeStatus != InstalledStoreStatus.BACKED_UP_SAME_VERSION
            }
            matchesSearch && matchesFilter
        }
        return when (sortMode) {
            SortMode.DATE_DESC -> filtered.sortedByDescending { it.lastUpdateTime }
            SortMode.DATE_ASC -> filtered.sortedBy { it.lastUpdateTime }
            SortMode.NAME_ASC -> filtered.sortedBy { it.appName.lowercase(java.util.Locale.ROOT) }
            SortMode.NAME_DESC -> filtered.sortedByDescending { it.appName.lowercase(java.util.Locale.ROOT) }
            SortMode.SIZE_DESC -> filtered.sortedByDescending { it.apkSizeBytes }
            SortMode.SIZE_ASC -> filtered.sortedBy { it.apkSizeBytes }
            SortMode.CACHE_DESC -> filtered.sortedByDescending { it.cacheSizeBytes }
            SortMode.CACHE_ASC -> filtered.sortedBy { it.cacheSizeBytes }
        }
    }
}

data class InstalledAppPermission(
    val name: String,
    val label: String,
    val isGranted: Boolean
)

enum class ExternalAppStore(
    val label: String,
    val subtitle: String,
    val targetPackages: List<String>,
    val webUrlTemplate: String?
) {
    PLAY_STORE(
        label = "Play Store",
        subtitle = "Google Play",
        targetPackages = listOf("com.android.vending"),
        webUrlTemplate = "https://play.google.com/store/apps/details?id=%s"
    ),
    F_DROID(
        label = "F-Droid",
        subtitle = "F-Droid / Web",
        targetPackages = listOf("org.fdroid.fdroid", "org.fdroid.basic"),
        webUrlTemplate = "https://f-droid.org/packages/%s/"
    ),
    DROID_IFY(
        label = "Droid-ify",
        subtitle = "Cliente F-Droid",
        targetPackages = listOf("com.looker.droidify", "com.looker.droidify.debug"),
        webUrlTemplate = null
    ),
    AURORA_STORE(
        label = "Aurora Store",
        subtitle = "Cliente Play Store",
        targetPackages = listOf("com.aurora.store"),
        webUrlTemplate = null
    ),
    NEO_STORE(
        label = "Neo Store",
        subtitle = "Cliente F-Droid",
        targetPackages = listOf("com.machiav3lli.fdroid"),
        webUrlTemplate = null
    ),
    IZZY_WEB(
        label = "IzzyOnDroid (Web)",
        subtitle = "Abrir en navegador",
        targetPackages = emptyList(),
        webUrlTemplate = "https://apt.izzysoft.de/fdroid/index/apk/%s"
    ),
    SYSTEM_CHOOSER(
        label = "Otra tienda instalada",
        subtitle = "Elegir tienda del sistema",
        targetPackages = emptyList(),
        webUrlTemplate = null
    );

    fun marketUrl(packageName: String): String = "market://details?id=$packageName"

    fun webUrl(packageName: String): String? = webUrlTemplate?.let { String.format(java.util.Locale.ROOT, it, packageName) }
}

object PermissionLabelUtil {
    fun formatSpanishOrFallback(permission: String, systemLabel: String? = null): String {
        val shortName = permission.substringAfterLast('.')
        val mapped = when (shortName) {
            "INTERNET" -> "Acceso completo a internet"
            "ACCESS_NETWORK_STATE" -> "Ver conexiones de red"
            "ACCESS_WIFI_STATE" -> "Ver conexiones Wi-Fi"
            "CHANGE_WIFI_STATE" -> "Cambiar estado de Wi-Fi"
            "CHANGE_NETWORK_STATE" -> "Cambiar conectividad de red"
            "CAMERA" -> "Tomar fotos y vídeos (Cámara)"
            "RECORD_AUDIO" -> "Grabar audio (Micrófono)"
            "ACCESS_FINE_LOCATION" -> "Ubicación precisa (GPS)"
            "ACCESS_COARSE_LOCATION" -> "Ubicación aproximada"
            "ACCESS_BACKGROUND_LOCATION" -> "Ubicación en segundo plano"
            "READ_EXTERNAL_STORAGE" -> "Leer almacenamiento externo"
            "WRITE_EXTERNAL_STORAGE" -> "Modificar almacenamiento externo"
            "MANAGE_EXTERNAL_STORAGE" -> "Administrar todos los archivos"
            "READ_MEDIA_IMAGES" -> "Leer imágenes y fotos"
            "READ_MEDIA_VIDEO" -> "Leer vídeos"
            "READ_MEDIA_AUDIO" -> "Leer archivos de audio"
            "POST_NOTIFICATIONS" -> "Enviar notificaciones"
            "FOREGROUND_SERVICE" -> "Ejecutar servicio en primer plano"
            "FOREGROUND_SERVICE_DATA_SYNC" -> "Sincronización de datos en primer plano"
            "FOREGROUND_SERVICE_MEDIA_PLAYBACK" -> "Reproducción multimedia en primer plano"
            "WAKE_LOCK" -> "Evitar que el dispositivo entre en reposo"
            "RECEIVE_BOOT_COMPLETED" -> "Ejecutarse al iniciar el dispositivo"
            "VIBRATE" -> "Controlar la vibración"
            "REQUEST_INSTALL_PACKAGES" -> "Solicitar instalación de paquetes"
            "REQUEST_DELETE_PACKAGES" -> "Solicitar desinstalación de paquetes"
            "QUERY_ALL_PACKAGES" -> "Consultar aplicaciones instaladas"
            "PACKAGE_USAGE_STATS" -> "Consultar estadísticas de uso y caché"
            "BLUETOOTH", "BLUETOOTH_CONNECT", "BLUETOOTH_SCAN", "BLUETOOTH_ADMIN" -> "Conectividad Bluetooth"
            "NFC" -> "Controlar NFC"
            "READ_CONTACTS" -> "Leer contactos"
            "WRITE_CONTACTS" -> "Modificar contactos"
            "READ_CALENDAR" -> "Leer calendario"
            "WRITE_CALENDAR" -> "Modificar eventos del calendario"
            "CALL_PHONE" -> "Realizar llamadas telefónicas"
            "READ_PHONE_STATE" -> "Consultar estado del teléfono"
            "SEND_SMS" -> "Enviar mensajes SMS"
            "READ_SMS" -> "Leer mensajes SMS"
            "USE_BIOMETRIC", "USE_FINGERPRINT" -> "Usar autenticación biométrica"
            "SYSTEM_ALERT_WINDOW" -> "Mostrar ventanas superpuestas"
            "SCHEDULE_EXACT_ALARM", "USE_EXACT_ALARM" -> "Programar alarmas exactas"
            "FLASHLIGHT" -> "Controlar linterna"
            else -> null
        }
        if (mapped != null) return mapped
        val cleanSystem = systemLabel?.trim().orEmpty()
        if (cleanSystem.isNotBlank() && !cleanSystem.contains('.') && !cleanSystem.startsWith("android.", ignoreCase = true)) {
            return cleanSystem.replaceFirstChar { it.uppercase() }
        }
        return shortName.replace('_', ' ')
            .lowercase(java.util.Locale.getDefault())
            .replaceFirstChar { it.uppercase() }
    }
}

