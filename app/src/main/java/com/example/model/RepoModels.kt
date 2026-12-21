package com.example.model

import java.util.Locale

enum class RepoSubTab(val label: String) {
    EXPLORE("Explorar"),
    INSTALLED("Instalado"),
    UPDATES("Actualizaciones")
}

enum class RepoSortMode(val label: String) {
    RECENTLY_UPDATED("Actualizado recientemente"),
    NEWEST_ADDED("Novedades"),
    NAME_ASC("Por nombre"),
    FAVORITES("Favoritos")
}

data class RepoConfig(
    val id: String,
    val name: String,
    val url: String,
    val description: String = "",
    val fingerprint: String = "",
    val enabled: Boolean = true,
    val lastSyncedMillis: Long = 0L,
    val appCount: Int = 0,
    val isDefault: Boolean = false
) {
    val normalizedBaseUrl: String
        get() = normalizeRepoUrl(url)

    companion object {
        fun normalizeRepoUrl(raw: String): String {
            val cleaned = raw.trim().substringBefore("?").trimEnd('/')
            return if (cleaned.isBlank()) "https://f-droid.org/repo" else cleaned
        }

        fun extractFingerprint(raw: String): String {
            val query = raw.trim().substringAfter("?", "")
            if (query.isBlank()) return ""
            return query.split("&")
                .mapNotNull { part ->
                    val kv = part.split("=", limit = 2)
                    if (kv.size == 2 && kv[0].equals("fingerprint", ignoreCase = true)) kv[1].trim() else null
                }
                .firstOrNull()
                .orEmpty()
        }

        fun defaultRepositories(): List<RepoConfig> = listOf(
            RepoConfig(
                id = "fdroid_official",
                name = "F-Droid",
                url = "https://f-droid.org/repo",
                description = "Repositorio oficial de software libre y código abierto para Android.",
                fingerprint = "43238D512C1E5EB2D6569F4A3AFBF5523418B82E0A3ED1552770ABB9A9C9CCAB",
                enabled = true,
                isDefault = true
            ),
            RepoConfig(
                id = "izzyondroid",
                name = "IzzyOnDroid",
                url = "https://apt.izzysoft.de/fdroid/repo",
                description = "Repositorio F-Droid de IzzyOnDroid con compilaciones rápidas de apps FOSS.",
                fingerprint = "3BF0D6ABFEAE2F401707B6D966BE743BF0EEE49C2561B9BA39073711F628937A",
                enabled = true,
                isDefault = true
            )
        )

        fun popularRepositories(): List<RepoConfig> = listOf(
            defaultRepositories()[0],
            defaultRepositories()[1],
            RepoConfig(
                id = "preset_brave",
                name = "Brave",
                url = "https://brave-browser-apk-release.s3.brave.com/fdroid/repo",
                description = "Repositorio oficial de Brave Browser para Android.",
                fingerprint = "3C60DE135AA19EC949E998469C908F7171885C1E2805F39EB403DDB0F37B4BD2",
                enabled = true,
                isDefault = false
            ),
            RepoConfig(
                id = "preset_newpipe",
                name = "NewPipe",
                url = "https://archive.newpipe.net/fdroid/repo",
                description = "Repositorio oficial de NewPipe (TeamNewPipe) sin esperar a F-Droid.",
                fingerprint = "E2402C78F9B97C6C89E97DB914A2751FDA1D02FE2039CC0897A462BDB57E7501",
                enabled = true,
                isDefault = false
            ),
            RepoConfig(
                id = "preset_bitwarden",
                name = "Bitwarden",
                url = "https://mobileapp.bitwarden.com/fdroid/repo",
                description = "Repositorio oficial del gestor de contraseñas Bitwarden.",
                fingerprint = "BC54EA6FD1CD5175BCCCC47C561C5726E1C3ED7E686B6DB4B18BAC843A3EFE6C",
                enabled = true,
                isDefault = false
            ),
            RepoConfig(
                id = "preset_guardian",
                name = "Guardian Project",
                url = "https://guardianproject.info/fdroid/repo",
                description = "Herramientas de privacidad y seguridad (Orbot, Tor, ProofMode).",
                fingerprint = "B7C2EEFD8DAC7806AF67DFCD92EB18126BC08312A7F2D6F3862E46013C7A6135",
                enabled = true,
                isDefault = false
            ),
            RepoConfig(
                id = "preset_microg",
                name = "microG",
                url = "https://microg.org/fdroid/repo",
                description = "Reimplementación libre de Google Play Services y bibliotecas.",
                fingerprint = "9BD06727E62796C0130EB6DAB39B3157451582CBD138E86C468ACC395D14165",
                enabled = true,
                isDefault = false
            ),
            RepoConfig(
                id = "preset_mullvad",
                name = "Mullvad VPN",
                url = "https://fdroid.mullvad.net/fdroid/repo",
                description = "Repositorio oficial de Mullvad VPN para Android.",
                fingerprint = "7BE21930C3B4D73906B08930450A1D3AFBD22C98D9D8E987DF8C1FBC2D0C90BB",
                enabled = true,
                isDefault = false
            )
        )
    }
}

data class RepoApkAsset(
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
    val sha256: String = ""
)

data class RepoAppVersion(
    val versionName: String,
    val versionCode: Long,
    val apkName: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val addedMillis: Long,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val permissions: List<String> = emptyList(),
    val hash: String = "",
    val nativeCode: List<String> = emptyList(),
    val signerSha256: String = "",
    val isSyntheticVersionCode: Boolean = false,
    val apkAssets: List<RepoApkAsset> = emptyList()
) {
    fun availableApkChoices(): List<RepoApkAsset> {
        if (apkAssets.isNotEmpty()) return apkAssets
        return if (apkUrl.isNotBlank()) {
            listOf(
                RepoApkAsset(
                    fileName = apkName.ifBlank { apkUrl.substringAfterLast('/') },
                    downloadUrl = apkUrl,
                    sizeBytes = sizeBytes,
                    sha256 = hash
                )
            )
        } else {
            emptyList()
        }
    }

    fun withSelectedAsset(asset: RepoApkAsset): RepoAppVersion {
        return copy(
            apkName = asset.fileName,
            apkUrl = asset.downloadUrl,
            sizeBytes = if (asset.sizeBytes > 0L) asset.sizeBytes else sizeBytes,
            hash = asset.sha256.ifBlank { hash }
        )
    }
}

data class RepoApp(
    val key: String,
    val repoId: String,
    val repoName: String,
    val repoBaseUrl: String,
    val packageName: String,
    val name: String,
    val summary: String,
    val description: String,
    val iconUrl: String? = null,
    val fallbackIconUrl: String? = null,
    val authorName: String = "",
    val license: String = "",
    val categories: List<String> = emptyList(),
    val addedMillis: Long = 0L,
    val lastUpdatedMillis: Long = 0L,
    val sourceCodeUrl: String = "",
    val webSiteUrl: String = "",
    val issueTrackerUrl: String = "",
    val changelogUrl: String = "",
    val donateUrl: String = "",
    val screenshots: List<String> = emptyList(),
    val versions: List<RepoAppVersion>,
    val latest: RepoAppVersion,
    val downloadsCount: Long? = null
) {
    val isGitHubSource: Boolean
        get() = repoId.startsWith("github:", ignoreCase = true)

    val allSelectableApkChoices: List<Pair<RepoAppVersion, RepoApkAsset>>
        get() {
            val seenUrls = LinkedHashSet<String>()
            val result = mutableListOf<Pair<RepoAppVersion, RepoApkAsset>>()
            for (ver in versions) {
                for (asset in ver.availableApkChoices()) {
                    if (asset.downloadUrl.isNotBlank() && seenUrls.add(asset.downloadUrl)) {
                        result.add(ver to asset)
                    }
                }
            }
            return result
        }

    val hasMultipleApkOptions: Boolean
        get() = allSelectableApkChoices.size > 1
}

data class RepoUpdateCandidate(
    val repoApp: RepoApp,
    val installedApp: InstalledAppInfo,
    val installedSignerSha256: String = "",
    val installedOriginRepoId: String = "",
    val installedOriginRepoName: String = "",
    val isSignatureCompatible: Boolean = true,
    val incompatibilityReason: String = ""
)

data class InstalledAppOriginHint(
    val packageName: String,
    val repoId: String,
    val repoName: String,
    val signerSha256: String = "",
    val updatedAtMillis: Long = 0L
)

data class GitHubRepoProject(
    val id: String,
    val owner: String,
    val repo: String,
    val url: String,
    val name: String,
    val enabled: Boolean = true,
    val addedAtMillis: Long = 0L,
    val lastSyncedMillis: Long = 0L,
    val knownPackageName: String = "",
    val knownSignerSha256: String = "",
    val latestVersionTag: String = "",
    val iconUrl: String? = null,
    val description: String = ""
) {
    val repoId: String
        get() = "github:${owner.lowercase(Locale.ROOT)}/${repo.lowercase(Locale.ROOT)}"

    val displayRepoName: String
        get() = "GitHub · ${name.ifBlank { repo }}"
}

object GitHubReposUtil {

    const val ALL_GITHUB_SOURCE_ID = "__github_all__"
    const val ALL_GITHUB_SOURCE_LABEL = "GitHub"

    private val OWNER_REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val RESERVED_OWNER_PATHS = setOf(
        "explore", "topics", "trending", "collections", "events", "sponsors",
        "settings", "notifications", "issues", "pulls", "marketplace",
        "pricing", "features", "enterprise", "login", "signup", "search", "orgs"
    )

    fun parseGitHubRepoInput(raw: String): Pair<String, String>? {
        val trimmed = raw.trim().removeSuffix(".git").trimEnd('/')
        if (trimmed.isBlank()) return null

        val pathPart = when {
            trimmed.startsWith("https://github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.startsWith("http://github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.startsWith("https://www.github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.startsWith("http://www.github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.startsWith("github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.startsWith("www.github.com/", ignoreCase = true) ->
                trimmed.substringAfter("github.com/", "")
            trimmed.contains("://") -> return null
            else -> trimmed
        }

        val segments = pathPart
            .substringBefore("?")
            .substringBefore("#")
            .split("/")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (segments.size < 2) return null
        val owner = segments[0]
        val repo = segments[1].removeSuffix(".git")
        if (owner.lowercase(Locale.ROOT) in RESERVED_OWNER_PATHS) return null
        if (!OWNER_REPO_SEGMENT_REGEX.matches(owner) || !OWNER_REPO_SEGMENT_REGEX.matches(repo)) return null
        return owner to repo
    }

    fun canonicalUrl(owner: String, repo: String): String = "https://github.com/$owner/$repo"

    fun buildProject(
        owner: String,
        repo: String,
        customName: String = "",
        enabled: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): GitHubRepoProject {
        val id = "github:${owner.lowercase(Locale.ROOT)}/${repo.lowercase(Locale.ROOT)}"
        return GitHubRepoProject(
            id = id,
            owner = owner,
            repo = repo,
            url = canonicalUrl(owner, repo),
            name = customName.trim().ifBlank { repo },
            enabled = enabled,
            addedAtMillis = nowMillis,
            iconUrl = "https://github.com/$owner.png?size=128"
        )
    }

    fun deduplicate(list: List<GitHubRepoProject>): List<GitHubRepoProject> {
        val byKey = linkedMapOf<String, GitHubRepoProject>()
        for (item in list) {
            val cleanOwner = item.owner.trim()
            val cleanRepo = item.repo.trim()
            if (cleanOwner.isBlank() || cleanRepo.isBlank()) continue
            val normId = "github:${cleanOwner.lowercase(Locale.ROOT)}/${cleanRepo.lowercase(Locale.ROOT)}"
            val existing = byKey[normId]
            if (existing == null) {
                byKey[normId] = item.copy(
                    id = normId,
                    url = canonicalUrl(cleanOwner, cleanRepo),
                    name = item.name.ifBlank { cleanRepo },
                    knownPackageName = item.knownPackageName.trim(),
                    knownSignerSha256 = item.knownSignerSha256.trim().lowercase(Locale.ROOT)
                )
            } else {
                byKey[normId] = existing.copy(
                    name = item.name.ifBlank { existing.name },
                    enabled = item.enabled,
                    lastSyncedMillis = maxOf(existing.lastSyncedMillis, item.lastSyncedMillis),
                    knownPackageName = item.knownPackageName.ifBlank { existing.knownPackageName },
                    knownSignerSha256 = item.knownSignerSha256.ifBlank { existing.knownSignerSha256 }.lowercase(Locale.ROOT),
                    latestVersionTag = item.latestVersionTag.ifBlank { existing.latestVersionTag },
                    iconUrl = item.iconUrl ?: existing.iconUrl,
                    description = item.description.ifBlank { existing.description }
                )
            }
        }
        return byKey.values.toList()
    }

    fun parseGitHubReposJson(rawJson: String): List<GitHubRepoProject> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return runCatching {
            val parsed = org.json.JSONTokener(trimmed).nextValue()
            val arr: org.json.JSONArray? = when (parsed) {
                is org.json.JSONObject -> parsed.optJSONArray("repositories")
                    ?: parsed.optJSONArray("repos")
                is org.json.JSONArray -> parsed
                else -> null
            }
            if (arr == null) return@runCatching emptyList()
            val list = mutableListOf<GitHubRepoProject>()
            for (i in 0 until arr.length()) {
                when (val item = arr.opt(i)) {
                    is org.json.JSONObject -> {
                        val rawUrl = item.optString("url", "").trim()
                        val parsedPair = parseGitHubRepoInput(rawUrl)
                        val owner = item.optString("owner", "").trim().ifBlank { parsedPair?.first.orEmpty() }
                        val repo = item.optString("repo", "").trim().ifBlank { parsedPair?.second.orEmpty() }
                        if (owner.isNotEmpty() && repo.isNotEmpty()) {
                            list.add(
                                GitHubRepoProject(
                                    id = "github:${owner.lowercase(Locale.ROOT)}/${repo.lowercase(Locale.ROOT)}",
                                    owner = owner,
                                    repo = repo,
                                    url = canonicalUrl(owner, repo),
                                    name = item.optString("name", repo).trim().ifBlank { repo },
                                    enabled = item.optBoolean("enabled", true),
                                    addedAtMillis = item.optLong("addedAtMillis", 0L),
                                    lastSyncedMillis = item.optLong("lastSyncedMillis", 0L),
                                    knownPackageName = item.optString("knownPackageName", "").trim(),
                                    knownSignerSha256 = item.optString("knownSignerSha256", "").trim().lowercase(Locale.ROOT),
                                    latestVersionTag = item.optString("latestVersionTag", "").trim(),
                                    iconUrl = item.optString("iconUrl", "").trim().takeIf { it.isNotEmpty() }
                                        ?: "https://github.com/$owner.png?size=128",
                                    description = item.optString("description", "").trim()
                                )
                            )
                        }
                    }
                    is String -> {
                        parseGitHubRepoInput(item)?.let { (o, r) ->
                            list.add(buildProject(o, r, nowMillis = 0L))
                        }
                    }
                }
            }
            deduplicate(list)
        }.getOrDefault(emptyList())
    }

    fun serializeGitHubReposJson(
        projects: List<GitHubRepoProject>,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val clean = deduplicate(projects)
        val arr = org.json.JSONArray()
        for (p in clean) {
            arr.put(
                org.json.JSONObject().apply {
                    put("id", p.id)
                    put("owner", p.owner)
                    put("repo", p.repo)
                    put("url", p.url)
                    put("name", p.name)
                    put("enabled", p.enabled)
                    put("addedAtMillis", p.addedAtMillis)
                    put("lastSyncedMillis", p.lastSyncedMillis)
                    put("knownPackageName", p.knownPackageName)
                    put("knownSignerSha256", p.knownSignerSha256)
                    put("latestVersionTag", p.latestVersionTag)
                    put("iconUrl", p.iconUrl ?: "")
                    put("description", p.description)
                }
            )
        }
        return org.json.JSONObject().apply {
            put("version", 1)
            put("updatedAt", updatedAtMillis)
            put("repositories", arr)
        }.toString(2)
    }
}

object RepoVersionCompareUtil {

    fun cleanVersionTag(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length > 1 && (trimmed[0] == 'v' || trimmed[0] == 'V') && trimmed[1].isDigit()) {
            trimmed.substring(1)
        } else {
            trimmed
        }
    }

    fun syntheticVersionCodeFromTag(rawTag: String): Long {
        val clean = cleanVersionTag(rawTag).substringBefore('+').substringBefore('-')
        val nums = Regex("\\d+").findAll(clean)
            .mapNotNull { it.value.toLongOrNull() }
            .take(4)
            .toList()
        if (nums.isEmpty()) return 1L
        val a = nums.getOrElse(0) { 0L }.coerceIn(0L, 999L)
        val b = nums.getOrElse(1) { 0L }.coerceIn(0L, 999L)
        val c = nums.getOrElse(2) { 0L }.coerceIn(0L, 999L)
        val d = nums.getOrElse(3) { 0L }.coerceIn(0L, 999L)
        return a * 1_000_000_000L + b * 1_000_000L + c * 1_000L + d
    }

    fun compareVersionNames(candidateVer: String, installedVer: String): Int {
        val cClean = cleanVersionTag(candidateVer)
        val iClean = cleanVersionTag(installedVer)
        if (cClean.equals(iClean, ignoreCase = true)) return 0

        val cMain = cClean.substringBefore('+').substringBefore('-')
        val iMain = iClean.substringBefore('+').substringBefore('-')
        val cParts = Regex("\\d+").findAll(cMain).mapNotNull { it.value.toLongOrNull() }.toList()
        val iParts = Regex("\\d+").findAll(iMain).mapNotNull { it.value.toLongOrNull() }.toList()

        if (cParts.isEmpty() || iParts.isEmpty()) {
            return cClean.compareTo(iClean, ignoreCase = true)
        }
        val maxLen = maxOf(cParts.size, iParts.size)
        for (idx in 0 until maxLen) {
            val cv = cParts.getOrElse(idx) { 0L }
            val iv = iParts.getOrElse(idx) { 0L }
            if (cv != iv) return cv.compareTo(iv)
        }
        val cPre = cClean.substringBefore('+').contains('-')
        val iPre = iClean.substringBefore('+').contains('-')
        if (cPre != iPre) {
            return if (!cPre && iPre) 1 else -1
        }
        return cClean.compareTo(iClean, ignoreCase = true)
    }

    fun isVersionNewer(
        candidate: RepoAppVersion,
        installed: InstalledAppInfo,
        isGitHubSource: Boolean
    ): Boolean {
        if (isGitHubSource || candidate.isSyntheticVersionCode) {
            return compareVersionNames(candidate.versionName, installed.versionName) > 0
        }
        if (candidate.versionCode > 0L && installed.versionCode > 0L) {
            return candidate.versionCode > installed.versionCode
        }
        return compareVersionNames(candidate.versionName, installed.versionName) > 0
    }
}

object RepoSignatureUtil {

    fun findMatchingInstalledForRepoApp(
        repoApp: RepoApp,
        installedByPkg: Map<String, InstalledAppInfo>,
        installedList: List<InstalledAppInfo>
    ): InstalledAppInfo? {
        installedByPkg[repoApp.packageName.lowercase(Locale.ROOT)]?.let { return it }
        if (repoApp.isGitHubSource && repoApp.packageName.startsWith("github.", ignoreCase = true)) {
            val normRepoName = FavoritesUtil.normalizeName(repoApp.name)
            val normSlug = FavoritesUtil.normalizeName(repoApp.repoId.substringAfterLast('/'))
            return installedList.firstOrNull { inst ->
                val instNorm = FavoritesUtil.normalizeName(inst.appName)
                instNorm.isNotEmpty() && (instNorm == normRepoName || instNorm == normSlug)
            }
        }
        return null
    }

    fun resolveInstalledOrigin(
        installed: InstalledAppInfo,
        allRepoApps: List<RepoApp>,
        recordedHint: InstalledAppOriginHint?
    ): Pair<String, String> {
        val instSigner = installed.signerSha256.trim().lowercase(Locale.ROOT)
        val pkgLower = installed.packageName.lowercase(Locale.ROOT)
        val matchingApps = allRepoApps.filter { app ->
            app.packageName.equals(installed.packageName, ignoreCase = true) ||
                (app.isGitHubSource && app.packageName.startsWith("github.", ignoreCase = true) &&
                    FavoritesUtil.normalizeName(app.name) == FavoritesUtil.normalizeName(installed.appName))
        }

        if (instSigner.isNotBlank()) {
            val signerMatches = matchingApps.filter { app ->
                app.versions.any { v ->
                    v.signerSha256.isNotBlank() && v.signerSha256.equals(instSigner, ignoreCase = true)
                }
            }
            if (signerMatches.isNotEmpty()) {
                if (recordedHint != null) {
                    signerMatches.firstOrNull { it.repoId == recordedHint.repoId }?.let {
                        return it.repoId to it.repoName
                    }
                }
                signerMatches.firstOrNull { app ->
                    app.versions.any { v ->
                        v.signerSha256.equals(instSigner, ignoreCase = true) &&
                            ((installed.versionCode > 0L && v.versionCode == installed.versionCode) ||
                                RepoVersionCompareUtil.compareVersionNames(v.versionName, installed.versionName) == 0)
                    }
                }?.let { return it.repoId to it.repoName }
                val first = signerMatches.first()
                return first.repoId to first.repoName
            }
        }

        if (recordedHint != null &&
            recordedHint.packageName.lowercase(Locale.ROOT) == pkgLower &&
            recordedHint.repoId.isNotBlank()
        ) {
            val hintSigner = recordedHint.signerSha256.trim().lowercase(Locale.ROOT)
            if (instSigner.isBlank() || hintSigner.isBlank() || instSigner == hintSigner) {
                return recordedHint.repoId to recordedHint.repoName
            }
        }

        return "" to ""
    }

    fun checkSignatureCompatibility(
        installed: InstalledAppInfo,
        candidateApp: RepoApp,
        candidateVersion: RepoAppVersion = candidateApp.latest,
        resolvedOriginId: String = installed.installedOriginRepoId,
        resolvedOriginName: String = installed.installedOriginRepoName
    ): Pair<Boolean, String> {
        val instSigner = installed.signerSha256.trim().lowercase(Locale.ROOT)
        val candSigner = candidateVersion.signerSha256.trim().lowercase(Locale.ROOT)

        if (instSigner.isNotBlank() && candSigner.isNotBlank()) {
            return if (instSigner == candSigner) {
                true to ""
            } else {
                val originPrefix = if (resolvedOriginName.isNotBlank()) {
                    "Instalada desde $resolvedOriginName"
                } else {
                    "Firma instalada incompatible"
                }
                false to "$originPrefix: no se puede actualizar desde ${candidateApp.repoName} (firma distinta)"
            }
        }

        if (resolvedOriginId.isNotBlank() && resolvedOriginId != candidateApp.repoId) {
            val originLabel = resolvedOriginName.ifBlank { resolvedOriginId }
            return false to "Instalada desde $originLabel: firma distinta a ${candidateApp.repoName}"
        }

        return true to ""
    }
}

enum class RepoUpdateDownloadStatus {
    PENDING,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLING,
    ERROR
}

data class RepoUpdateItemState(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val status: RepoUpdateDownloadStatus = RepoUpdateDownloadStatus.PENDING,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val pendingRecord: PendingInstallRecord? = null,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            -1f
        }

    val progressPercent: Int
        get() = if (totalBytes > 0L) {
            ((bytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
}

enum class RepoBatchPhase {
    IDLE,
    DOWNLOADING,
    INSTALLING
}

data class RepoBatchUpdateState(
    val isRunning: Boolean = false,
    val phase: RepoBatchPhase = RepoBatchPhase.IDLE,
    val totalCount: Int = 0,
    val downloadedCount: Int = 0,
    val completedCount: Int = 0,
    val errorCount: Int = 0,
    val currentAppName: String = "",
    val currentPackageName: String = ""
)

data class RepoSyncProgressState(
    val isSyncing: Boolean = false,
    val percent: Int = 0,
    val statusText: String = ""
)

data class RepoTextTranslation(
    val translatedSummary: String = "",
    val translatedDescription: String = "",
    val isShowingTranslated: Boolean = false,
    val isTranslating: Boolean = false,
    val errorMessage: String? = null
)

object RepoFilterSortUtil {
    fun matchesSourceFilter(app: RepoApp, sourceId: String?): Boolean {
        return when (sourceId) {
            null -> true
            GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> app.isGitHubSource
            else -> app.repoId == sourceId
        }
    }

    fun matchesQuery(app: RepoApp, queryLower: String): Boolean {
        if (queryLower.isEmpty()) return true
        return app.name.lowercase(Locale.ROOT).contains(queryLower) ||
            app.packageName.lowercase(Locale.ROOT).contains(queryLower) ||
            app.summary.lowercase(Locale.ROOT).contains(queryLower) ||
            app.description.lowercase(Locale.ROOT).contains(queryLower) ||
            app.authorName.lowercase(Locale.ROOT).contains(queryLower)
    }

    fun filterAndSortExplore(
        apps: List<RepoApp>,
        query: String,
        sourceId: String?,
        sortMode: RepoSortMode,
        favorites: List<FavoriteAppEntry> = emptyList()
    ): List<RepoApp> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = apps.filter { app ->
            matchesSourceFilter(app, sourceId) &&
                matchesQuery(app, q) &&
                (sortMode != RepoSortMode.FAVORITES || FavoritesUtil.isRepoAppFavorite(app, favorites))
        }
        return when (sortMode) {
            RepoSortMode.RECENTLY_UPDATED -> filtered.sortedByDescending { it.lastUpdatedMillis }
            RepoSortMode.NEWEST_ADDED -> filtered.sortedByDescending { it.addedMillis }
            RepoSortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            RepoSortMode.FAVORITES -> filtered.sortedWith(
                compareByDescending<RepoApp> { it.lastUpdatedMillis }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }
    }

    fun filterAndSortInstalled(
        items: List<Pair<RepoApp, InstalledAppInfo>>,
        query: String,
        sourceId: String?,
        sortMode: RepoSortMode,
        favorites: List<FavoriteAppEntry> = emptyList()
    ): List<Pair<RepoApp, InstalledAppInfo>> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = items.filter { (app, _) ->
            matchesSourceFilter(app, sourceId) &&
                matchesQuery(app, q) &&
                (sortMode != RepoSortMode.FAVORITES || FavoritesUtil.isRepoAppFavorite(app, favorites))
        }
        return when (sortMode) {
            RepoSortMode.RECENTLY_UPDATED -> filtered.sortedByDescending { it.first.lastUpdatedMillis }
            RepoSortMode.NEWEST_ADDED -> filtered.sortedByDescending { it.first.addedMillis }
            RepoSortMode.NAME_ASC -> filtered.sortedBy { it.first.name.lowercase(Locale.ROOT) }
            RepoSortMode.FAVORITES -> filtered.sortedWith(
                compareByDescending<Pair<RepoApp, InstalledAppInfo>> { it.first.lastUpdatedMillis }
                    .thenBy { it.first.name.lowercase(Locale.ROOT) }
            )
        }
    }

    fun filterAndSortUpdates(
        items: List<RepoUpdateCandidate>,
        query: String,
        sourceId: String?,
        sortMode: RepoSortMode,
        favorites: List<FavoriteAppEntry> = emptyList()
    ): List<RepoUpdateCandidate> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = items.filter { cand ->
            matchesSourceFilter(cand.repoApp, sourceId) &&
                matchesQuery(cand.repoApp, q) &&
                (sortMode != RepoSortMode.FAVORITES || FavoritesUtil.isRepoAppFavorite(cand.repoApp, favorites))
        }
        return when (sortMode) {
            RepoSortMode.RECENTLY_UPDATED -> filtered.sortedByDescending { it.repoApp.lastUpdatedMillis }
            RepoSortMode.NEWEST_ADDED -> filtered.sortedByDescending { it.repoApp.addedMillis }
            RepoSortMode.NAME_ASC -> filtered.sortedBy { it.repoApp.name.lowercase(Locale.ROOT) }
            RepoSortMode.FAVORITES -> filtered.sortedWith(
                compareByDescending<RepoUpdateCandidate> { it.repoApp.lastUpdatedMillis }
                    .thenBy { it.repoApp.name.lowercase(Locale.ROOT) }
            )
        }
    }
}

