package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.FavoriteAppEntry
import com.example.model.FavoritesUtil
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.InstalledAppOriginHint
import com.example.model.PendingInstallRecord
import com.example.model.RepoConfig
import com.example.model.RepoSortMode
import com.example.model.ServerSettings
import com.example.model.SortMode
import com.example.model.UiFormFactorMode
import com.example.model.WebDavServerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URI
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wdandroidstore_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val BASE_URL = stringPreferencesKey("base_url")
        val SAVED_ROOT_URLS = stringPreferencesKey("saved_root_urls_json")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val SERVERS_JSON = stringPreferencesKey("servers_json")
        val ACTIVE_SERVER_ID = stringPreferencesKey("active_server_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_MODE = stringPreferencesKey("ui_mode")
        val STORE_SORT_MODE = stringPreferencesKey("store_sort_mode")
        val INSTALLED_SORT_MODE = stringPreferencesKey("installed_sort_mode")
        val INITIAL_PERMS = booleanPreferencesKey("has_requested_initial_perms")
        val PENDING_INSTALLS = stringPreferencesKey("pending_installs_json")
        val LOCAL_APK_INFO_CACHE = stringPreferencesKey("local_apk_info_cache")
        val REPOS_JSON = stringPreferencesKey("repositories_json")
        val REPOS_INITIALIZED = booleanPreferencesKey("repositories_initialized")
        val REPO_SORT_MODE = stringPreferencesKey("repo_sort_mode")
        val UNATTENDED_INSTALL = booleanPreferencesKey("unattended_install_enabled")
        val LIBRETRANSLATE_URL = stringPreferencesKey("libretranslate_url")
        val LIBRETRANSLATE_API_KEY = stringPreferencesKey("libretranslate_api_key")
        val FAVORITES_BY_ROOT_JSON = stringPreferencesKey("favorites_by_root_json")
        val GITHUB_REPOS_BY_ROOT_JSON = stringPreferencesKey("github_repos_by_root_json")
        val INSTALLED_ORIGINS_JSON = stringPreferencesKey("installed_origins_json")
    }

    val settingsFlow: Flow<ServerSettings> = context.dataStore.data.map { prefs ->
        val servers = loadServersFromPrefs(prefs)
        val storedActiveId = prefs[Keys.ACTIVE_SERVER_ID]
        val activeServerId = servers.firstOrNull { it.id == storedActiveId }?.id
            ?: servers.first().id

        ServerSettings(
            activeServerId = activeServerId,
            servers = servers,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            uiMode = prefs[Keys.UI_MODE]?.let { runCatching { UiFormFactorMode.valueOf(it) }.getOrNull() }
                ?: UiFormFactorMode.AUTO,
            storeSortMode = prefs[Keys.STORE_SORT_MODE]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: SortMode.DATE_DESC,
            installedSortMode = prefs[Keys.INSTALLED_SORT_MODE]?.let { runCatching { SortMode.valueOf(it) }.getOrNull() }
                ?: SortMode.DATE_DESC,
            hasRequestedInitialPermissions = prefs[Keys.INITIAL_PERMS] ?: false,
            repositories = loadReposFromPrefs(prefs),
            repoSortMode = prefs[Keys.REPO_SORT_MODE]?.let { runCatching { RepoSortMode.valueOf(it) }.getOrNull() }
                ?: RepoSortMode.RECENTLY_UPDATED,
            unattendedInstallEnabled = prefs[Keys.UNATTENDED_INSTALL] ?: false,
            libreTranslateUrl = prefs[Keys.LIBRETRANSLATE_URL]?.takeIf { it.isNotBlank() }
                ?: ServerSettings.DEFAULT_LIBRETRANSLATE_URL,
            libreTranslateApiKey = prefs[Keys.LIBRETRANSLATE_API_KEY] ?: ""
        )
    }

    suspend fun getSettings(): ServerSettings = settingsFlow.first()

    suspend fun saveServerCredentials(baseUrl: String, username: String, password: String) {
        val cleanedUrl = ServerSettings.normalizeRootUrl(baseUrl)
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs).toMutableList()
            val activeId = prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            val idx = servers.indexOfFirst { it.id == activeId }.let { if (it >= 0) it else 0 }
            val current = servers[idx]
            val updatedRoots = (current.rootUrls.map { ServerSettings.normalizeRootUrl(it) } + cleanedUrl).distinct()
            servers[idx] = current.copy(
                activeRootUrl = cleanedUrl,
                rootUrls = updatedRoots,
                username = username.trim(),
                password = password
            )
            writeServersToPrefs(prefs, servers, servers[idx].id)
        }
    }

    suspend fun addServerProfile(
        name: String,
        rootUrl: String,
        username: String,
        password: String,
        makeActive: Boolean = true
    ): WebDavServerProfile {
        val cleanedUrl = ServerSettings.normalizeRootUrl(rootUrl)
        val cleanName = name.trim().ifBlank { cleanedUrl }
        val profile = WebDavServerProfile(
            id = "srv_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            activeRootUrl = cleanedUrl,
            rootUrls = listOf(cleanedUrl),
            username = username.trim(),
            password = password
        )
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs) + profile
            val nextActiveId = if (makeActive) profile.id else (prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id)
            writeServersToPrefs(prefs, servers, nextActiveId)
        }
        return profile
    }

    suspend fun updateServerProfile(
        serverId: String,
        name: String,
        activeRootUrl: String,
        username: String,
        password: String
    ) {
        val cleanedUrl = ServerSettings.normalizeRootUrl(activeRootUrl)
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs).toMutableList()
            val idx = servers.indexOfFirst { it.id == serverId }
            if (idx >= 0) {
                val cur = servers[idx]
                val updatedRoots = (cur.rootUrls.map { ServerSettings.normalizeRootUrl(it) } + cleanedUrl).distinct()
                servers[idx] = cur.copy(
                    name = name.trim().ifBlank { cur.name },
                    activeRootUrl = cleanedUrl,
                    rootUrls = updatedRoots,
                    username = username.trim(),
                    password = password
                )
                val activeId = prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
                writeServersToPrefs(prefs, servers, activeId)
            }
        }
    }

    suspend fun selectActiveServer(serverId: String) {
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs)
            if (servers.any { it.id == serverId }) {
                writeServersToPrefs(prefs, servers, serverId)
            }
        }
    }

    suspend fun removeServerProfile(serverId: String) {
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs)
            if (servers.size <= 1) return@edit
            val remaining = servers.filterNot { it.id == serverId }
            if (remaining.isEmpty()) return@edit
            val curActive = prefs[Keys.ACTIVE_SERVER_ID]
            val nextActive = if (curActive == serverId || remaining.none { it.id == curActive }) {
                remaining.first().id
            } else {
                curActive!!
            }
            writeServersToPrefs(prefs, remaining, nextActive)
        }
    }

    suspend fun addRootUrl(rawUrl: String, serverId: String? = null): String {
        val cleaned = ServerSettings.normalizeRootUrl(rawUrl)
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs).toMutableList()
            val targetId = serverId ?: prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            val idx = servers.indexOfFirst { it.id == targetId }.let { if (it >= 0) it else 0 }
            val cur = servers[idx]
            val updatedRoots = (cur.rootUrls.map { ServerSettings.normalizeRootUrl(it) } + cleaned).distinct()
            servers[idx] = cur.copy(rootUrls = updatedRoots)
            val activeId = prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            writeServersToPrefs(prefs, servers, activeId)
        }
        return cleaned
    }

    suspend fun removeRootUrl(rawUrl: String, serverId: String? = null) {
        val cleaned = ServerSettings.normalizeRootUrl(rawUrl)
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs).toMutableList()
            val targetId = serverId ?: prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            val idx = servers.indexOfFirst { it.id == targetId }.let { if (it >= 0) it else 0 }
            val cur = servers[idx]
            val remainingRoots = cur.rootUrls
                .map { ServerSettings.normalizeRootUrl(it) }
                .filterNot { it == cleaned }
                .distinct()
                .ifEmpty { listOf(ServerSettings.DEFAULT_WEBDAV_URL) }
            val nextActiveRoot = if (cur.normalizedActiveRootUrl == cleaned) {
                remainingRoots.first()
            } else {
                cur.normalizedActiveRootUrl
            }
            servers[idx] = cur.copy(activeRootUrl = nextActiveRoot, rootUrls = remainingRoots)
            val activeId = prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            writeServersToPrefs(prefs, servers, activeId)
        }
    }

    suspend fun setActiveRootUrl(rawUrl: String, serverId: String? = null) {
        val cleaned = ServerSettings.normalizeRootUrl(rawUrl)
        context.dataStore.edit { prefs ->
            val servers = loadServersFromPrefs(prefs).toMutableList()
            val targetId = serverId ?: prefs[Keys.ACTIVE_SERVER_ID] ?: servers.first().id
            val idx = servers.indexOfFirst { it.id == targetId }.let { if (it >= 0) it else 0 }
            val cur = servers[idx]
            val updatedRoots = (cur.rootUrls.map { ServerSettings.normalizeRootUrl(it) } + cleaned).distinct()
            servers[idx] = cur.copy(activeRootUrl = cleaned, rootUrls = updatedRoots)
            writeServersToPrefs(prefs, servers, cur.id)
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUiFormFactorMode(mode: UiFormFactorMode) {
        context.dataStore.edit { it[Keys.UI_MODE] = mode.name }
    }

    suspend fun setStoreSortMode(mode: SortMode) {
        context.dataStore.edit { it[Keys.STORE_SORT_MODE] = mode.name }
    }

    suspend fun setInstalledSortMode(mode: SortMode) {
        context.dataStore.edit { it[Keys.INSTALLED_SORT_MODE] = mode.name }
    }

    suspend fun markInitialPermissionsRequested() {
        context.dataStore.edit { it[Keys.INITIAL_PERMS] = true }
    }

    suspend fun setRepoSortMode(mode: RepoSortMode) {
        context.dataStore.edit { it[Keys.REPO_SORT_MODE] = mode.name }
    }

    suspend fun setUnattendedInstallEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UNATTENDED_INSTALL] = enabled }
    }

    suspend fun setLibreTranslateConfig(url: String, apiKey: String) {
        val cleaned = ServerSettings.normalizeLibreTranslateUrl(url)
        context.dataStore.edit { prefs ->
            prefs[Keys.LIBRETRANSLATE_URL] = cleaned
            prefs[Keys.LIBRETRANSLATE_API_KEY] = apiKey.trim()
        }
    }

    suspend fun addRepository(name: String, rawUrl: String, fingerprint: String = ""): RepoConfig {
        val cleanedUrl = RepoConfig.normalizeRepoUrl(rawUrl)
        val extractedFp = fingerprint.trim().ifBlank { RepoConfig.extractFingerprint(rawUrl) }
        val cleanName = name.trim().ifBlank {
            runCatching { URI(cleanedUrl).host }.getOrNull()?.removePrefix("www.") ?: cleanedUrl
        }
        val repo = RepoConfig(
            id = "repo_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            url = cleanedUrl,
            fingerprint = extractedFp,
            enabled = true,
            isDefault = false
        )
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs)
            val updated = current + repo
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(updated)
        }
        return repo
    }

    suspend fun updateRepository(
        repoId: String,
        name: String,
        rawUrl: String,
        fingerprint: String,
        enabled: Boolean
    ) {
        val cleanedUrl = RepoConfig.normalizeRepoUrl(rawUrl)
        val extractedFp = fingerprint.trim().ifBlank { RepoConfig.extractFingerprint(rawUrl) }
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs).toMutableList()
            val idx = current.indexOfFirst { it.id == repoId }
            if (idx >= 0) {
                val cur = current[idx]
                current[idx] = cur.copy(
                    name = name.trim().ifBlank { cur.name },
                    url = cleanedUrl,
                    fingerprint = extractedFp,
                    enabled = enabled
                )
                prefs[Keys.REPOS_INITIALIZED] = true
                prefs[Keys.REPOS_JSON] = serializeReposList(current)
            }
        }
    }

    suspend fun toggleRepositoryEnabled(repoId: String) {
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs).map { repo ->
                if (repo.id == repoId) repo.copy(enabled = !repo.enabled) else repo
            }
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(current)
        }
    }

    suspend fun removeRepository(repoId: String) {
        context.dataStore.edit { prefs ->
            val remaining = loadReposFromPrefs(prefs).filterNot { it.id == repoId }
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(remaining)
        }
    }

    suspend fun restoreDefaultRepositories() {
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs)
            val existingUrls = current.map { it.normalizedBaseUrl.lowercase() }.toSet()
            val toAdd = RepoConfig.defaultRepositories().filter {
                it.normalizedBaseUrl.lowercase() !in existingUrls
            }
            val merged = current + toAdd
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(merged)
        }
    }

    suspend fun addPresetRepository(preset: RepoConfig): RepoConfig {
        val cleanedUrl = RepoConfig.normalizeRepoUrl(preset.url)
        var resultRepo = preset.copy(url = cleanedUrl, enabled = true)
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs).toMutableList()
            val existingIdx = current.indexOfFirst {
                it.normalizedBaseUrl.equals(cleanedUrl, ignoreCase = true) ||
                    it.id == preset.id
            }
            if (existingIdx >= 0) {
                val updatedExisting = current[existingIdx].copy(enabled = true)
                current[existingIdx] = updatedExisting
                resultRepo = updatedExisting
            } else {
                current.add(resultRepo)
            }
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(current)
        }
        return resultRepo
    }

    suspend fun updateRepoSyncStats(
        repoId: String,
        syncedMillis: Long,
        appCount: Int,
        repoDescription: String? = null
    ) {
        context.dataStore.edit { prefs ->
            val current = loadReposFromPrefs(prefs).map { repo ->
                if (repo.id == repoId) {
                    repo.copy(
                        lastSyncedMillis = syncedMillis,
                        appCount = appCount,
                        description = repoDescription?.takeIf { it.isNotBlank() } ?: repo.description
                    )
                } else repo
            }
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(current)
        }
    }

    fun exportSettingsToJson(settings: ServerSettings): String {
        val serversArr = JSONArray()
        for (srv in settings.servers) {
            val rootsArr = JSONArray()
            srv.rootUrls.map { ServerSettings.normalizeRootUrl(it) }.distinct().forEach { rootsArr.put(it) }
            serversArr.put(
                JSONObject().apply {
                    put("id", srv.id)
                    put("name", srv.name)
                    put("activeRootUrl", srv.normalizedActiveRootUrl)
                    put("rootUrls", rootsArr)
                    put("username", srv.username)
                    put("password", srv.password)
                }
            )
        }
        val reposArr = JSONArray()
        for (repo in settings.repositories) {
            reposArr.put(
                JSONObject().apply {
                    put("id", repo.id)
                    put("name", repo.name)
                    put("url", repo.normalizedBaseUrl)
                    put("description", repo.description)
                    put("fingerprint", repo.fingerprint)
                    put("enabled", repo.enabled)
                    put("isDefault", repo.isDefault)
                }
            )
        }
        return JSONObject().apply {
            put("activeServerId", settings.activeServer.id)
            put("servers", serversArr)
            put("themeMode", settings.themeMode.name)
            put("uiMode", settings.uiMode.name)
            put("storeSortMode", settings.storeSortMode.name)
            put("installedSortMode", settings.installedSortMode.name)
            put("hasRequestedInitialPermissions", settings.hasRequestedInitialPermissions)
            put("repositories", reposArr)
            put("repoSortMode", settings.repoSortMode.name)
            put("unattendedInstallEnabled", settings.unattendedInstallEnabled)
            put("libreTranslateUrl", settings.libreTranslateUrl)
            put("libreTranslateApiKey", settings.libreTranslateApiKey)
        }.toString(2)
    }

    suspend fun importSettingsFromJson(rawJson: String): Result<ServerSettings> {
        val validated = parseAndValidateExportJson(rawJson)
        if (validated.isFailure) {
            return Result.failure(validated.exceptionOrNull()!!)
        }
        val settings = validated.getOrThrow()
        context.dataStore.edit { prefs ->
            writeServersToPrefs(prefs, settings.servers, settings.activeServerId)
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.UI_MODE] = settings.uiMode.name
            prefs[Keys.STORE_SORT_MODE] = settings.storeSortMode.name
            prefs[Keys.INSTALLED_SORT_MODE] = settings.installedSortMode.name
            prefs[Keys.INITIAL_PERMS] = settings.hasRequestedInitialPermissions
            prefs[Keys.REPOS_INITIALIZED] = true
            prefs[Keys.REPOS_JSON] = serializeReposList(settings.repositories)
            prefs[Keys.REPO_SORT_MODE] = settings.repoSortMode.name
            prefs[Keys.UNATTENDED_INSTALL] = settings.unattendedInstallEnabled
            prefs[Keys.LIBRETRANSLATE_URL] = settings.libreTranslateUrl
            prefs[Keys.LIBRETRANSLATE_API_KEY] = settings.libreTranslateApiKey
        }
        return Result.success(settings)
    }

    fun parseAndValidateExportJson(rawJson: String): Result<ServerSettings> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("El texto JSON está vacío."))
        }
        val tokener = JSONTokener(trimmed)
        val parsedRoot = runCatching { tokener.nextValue() }.getOrElse { err ->
            return Result.failure(IllegalArgumentException("JSON inválido: ${err.message ?: "error de sintaxis"}"))
        }
        if (parsedRoot !is JSONObject) {
            return Result.failure(IllegalArgumentException("Estructura incompatible: la raíz del JSON debe ser un objeto { ... }."))
        }
        val trailingChar = runCatching { tokener.nextClean() }.getOrDefault('?')
        if (trailingChar != '\u0000') {
            return Result.failure(IllegalArgumentException("JSON inválido: texto inesperado después del objeto raíz."))
        }

        fun requireString(obj: JSONObject, key: String, allowEmpty: Boolean = false, contextLabel: String = "raíz"): String? {
            if (!obj.has(key) || obj.isNull(key)) {
                throw IllegalArgumentException("Falta el parámetro obligatorio '$key' en $contextLabel.")
            }
            val value = obj.get(key)
            if (value !is String) {
                throw IllegalArgumentException("Tipo incompatible en '$key' ($contextLabel): se esperaba texto (String).")
            }
            if (!allowEmpty && value.isBlank()) {
                throw IllegalArgumentException("El parámetro '$key' en $contextLabel no puede estar vacío.")
            }
            return value
        }

        fun requireBoolean(obj: JSONObject, key: String): Boolean {
            if (!obj.has(key) || obj.isNull(key)) {
                throw IllegalArgumentException("Falta el parámetro obligatorio '$key'.")
            }
            val value = obj.get(key)
            if (value !is Boolean) {
                throw IllegalArgumentException("Tipo incompatible en '$key': se esperaba booleano (true/false).")
            }
            return value
        }

        fun validateHttpUrl(rawUrl: String, fieldLabel: String): String {
            val norm = ServerSettings.normalizeRootUrl(rawUrl)
            val uri = runCatching { URI(norm) }.getOrNull()
            val scheme = uri?.scheme?.lowercase()
            if (uri == null || (scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) {
                throw IllegalArgumentException("URL inválida en '$fieldLabel': $rawUrl")
            }
            return norm
        }

        return runCatching {
            if (!parsedRoot.has("servers") || parsedRoot.isNull("servers")) {
                throw IllegalArgumentException("Estructura incompatible: falta el arreglo 'servers'.")
            }
            val serversRaw = parsedRoot.get("servers")
            if (serversRaw !is JSONArray || serversRaw.length() == 0) {
                throw IllegalArgumentException("Estructura incompatible: 'servers' debe ser un arreglo no vacío.")
            }

            val importedServers = mutableListOf<WebDavServerProfile>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until serversRaw.length()) {
                val item = serversRaw.get(i)
                if (item !is JSONObject) {
                    throw IllegalArgumentException("Estructura incompatible: servers[$i] debe ser un objeto.")
                }
                val ctx = "servers[$i]"
                val id = requireString(item, "id", allowEmpty = false, contextLabel = ctx)!!
                if (!seenIds.add(id)) {
                    throw IllegalArgumentException("ID de servidor duplicado en '$ctx': $id")
                }
                val name = requireString(item, "name", allowEmpty = false, contextLabel = ctx)!!
                val activeRoot = validateHttpUrl(
                    requireString(item, "activeRootUrl", allowEmpty = false, contextLabel = ctx)!!,
                    "$ctx.activeRootUrl"
                )
                if (!item.has("rootUrls") || item.isNull("rootUrls")) {
                    throw IllegalArgumentException("Falta el parámetro 'rootUrls' en $ctx.")
                }
                val rootsRaw = item.get("rootUrls")
                if (rootsRaw !is JSONArray || rootsRaw.length() == 0) {
                    throw IllegalArgumentException("Tipo incompatible en '$ctx.rootUrls': debe ser un arreglo no vacío de textos.")
                }
                val roots = mutableListOf<String>()
                for (j in 0 until rootsRaw.length()) {
                    val elem = rootsRaw.get(j)
                    if (elem !is String || elem.isBlank()) {
                        throw IllegalArgumentException("Tipo incompatible en '$ctx.rootUrls[$j]': se esperaba URL de texto no vacía.")
                    }
                    roots.add(validateHttpUrl(elem, "$ctx.rootUrls[$j]"))
                }
                val normalizedRoots = (roots + activeRoot).distinct()
                val username = requireString(item, "username", allowEmpty = true, contextLabel = ctx)!!
                val password = requireString(item, "password", allowEmpty = true, contextLabel = ctx)!!

                importedServers.add(
                    WebDavServerProfile(
                        id = id,
                        name = name,
                        activeRootUrl = activeRoot,
                        rootUrls = normalizedRoots,
                        username = username,
                        password = password
                    )
                )
            }

            val activeServerId = requireString(parsedRoot, "activeServerId")!!
            if (importedServers.none { it.id == activeServerId }) {
                throw IllegalArgumentException("Estructura incompatible: 'activeServerId' ($activeServerId) no coincide con ningún servidor en 'servers'.")
            }

            val themeStr = requireString(parsedRoot, "themeMode")!!
            val themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrElse {
                throw IllegalArgumentException("Valor inválido en 'themeMode': '$themeStr'. Valores válidos: ${AppThemeMode.entries.joinToString { m -> m.name }}.")
            }

            val uiStr = requireString(parsedRoot, "uiMode")!!
            val uiMode = runCatching { UiFormFactorMode.valueOf(uiStr) }.getOrElse {
                throw IllegalArgumentException("Valor inválido en 'uiMode': '$uiStr'. Valores válidos: ${UiFormFactorMode.entries.joinToString { m -> m.name }}.")
            }

            val storeSortStr = requireString(parsedRoot, "storeSortMode")!!
            val storeSortMode = runCatching { SortMode.valueOf(storeSortStr) }.getOrElse {
                throw IllegalArgumentException("Valor inválido en 'storeSortMode': '$storeSortStr'.")
            }

            val installedSortStr = requireString(parsedRoot, "installedSortMode")!!
            val installedSortMode = runCatching { SortMode.valueOf(installedSortStr) }.getOrElse {
                throw IllegalArgumentException("Valor inválido en 'installedSortMode': '$installedSortStr'.")
            }

            val hasInitialPerms = requireBoolean(parsedRoot, "hasRequestedInitialPermissions")

            val importedRepos = if (parsedRoot.has("repositories") && !parsedRoot.isNull("repositories")) {
                parseReposList(parsedRoot.optJSONArray("repositories")?.toString().orEmpty())
            } else {
                RepoConfig.defaultRepositories()
            }
            val importedRepoSort = parsedRoot.optString("repoSortMode", "").let { str ->
                runCatching { RepoSortMode.valueOf(str) }.getOrNull()
            } ?: RepoSortMode.RECENTLY_UPDATED
            val importedUnattended = parsedRoot.optBoolean("unattendedInstallEnabled", false)
            val importedLibreUrl = parsedRoot.optString("libreTranslateUrl", "")
                .takeIf { it.isNotBlank() }
                ?.let { ServerSettings.normalizeLibreTranslateUrl(it) }
                ?: ServerSettings.DEFAULT_LIBRETRANSLATE_URL
            val importedLibreKey = parsedRoot.optString("libreTranslateApiKey", "")

            ServerSettings(
                activeServerId = activeServerId,
                servers = importedServers,
                themeMode = themeMode,
                uiMode = uiMode,
                storeSortMode = storeSortMode,
                installedSortMode = installedSortMode,
                hasRequestedInitialPermissions = hasInitialPerms,
                repositories = importedRepos,
                repoSortMode = importedRepoSort,
                unattendedInstallEnabled = importedUnattended,
                libreTranslateUrl = importedLibreUrl,
                libreTranslateApiKey = importedLibreKey
            )
        }
    }

    private fun loadReposFromPrefs(prefs: Preferences): List<RepoConfig> {
        val initialized = prefs[Keys.REPOS_INITIALIZED] ?: false
        val raw = prefs[Keys.REPOS_JSON]
        if (!initialized && raw.isNullOrBlank()) {
            return RepoConfig.defaultRepositories()
        }
        if (raw.isNullOrBlank()) return emptyList()
        return parseReposList(raw)
    }

    private fun parseReposList(raw: String): List<RepoConfig> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableListOf<RepoConfig>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").ifBlank { continue }
                val name = o.optString("name", "").ifBlank { "Repositorio" }
                val url = RepoConfig.normalizeRepoUrl(o.optString("url", ""))
                out.add(
                    RepoConfig(
                        id = id,
                        name = name,
                        url = url,
                        description = o.optString("description", ""),
                        fingerprint = o.optString("fingerprint", ""),
                        enabled = o.optBoolean("enabled", true),
                        lastSyncedMillis = o.optLong("lastSyncedMillis", 0L),
                        appCount = o.optInt("appCount", 0),
                        isDefault = o.optBoolean("isDefault", false)
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun serializeReposList(repos: List<RepoConfig>): String {
        val arr = JSONArray()
        for (repo in repos) {
            arr.put(
                JSONObject().apply {
                    put("id", repo.id)
                    put("name", repo.name)
                    put("url", repo.normalizedBaseUrl)
                    put("description", repo.description)
                    put("fingerprint", repo.fingerprint)
                    put("enabled", repo.enabled)
                    put("lastSyncedMillis", repo.lastSyncedMillis)
                    put("appCount", repo.appCount)
                    put("isDefault", repo.isDefault)
                }
            )
        }
        return arr.toString()
    }

    private fun loadServersFromPrefs(prefs: Preferences): List<WebDavServerProfile> {
        val rawServers = prefs[Keys.SERVERS_JSON]
        if (!rawServers.isNullOrBlank()) {
            val parsed = parseServersList(rawServers)
            if (parsed.isNotEmpty()) return parsed
        }
        // Migrate from legacy single-server keys
        val activeUrl = ServerSettings.normalizeRootUrl(
            prefs[Keys.BASE_URL] ?: ServerSettings.DEFAULT_WEBDAV_URL
        )
        val savedList = parseStringList(prefs[Keys.SAVED_ROOT_URLS])
            .map { ServerSettings.normalizeRootUrl(it) }
            .ifEmpty { listOf(ServerSettings.DEFAULT_WEBDAV_URL) }
            .let { list -> if (activeUrl in list) list else list + activeUrl }
            .distinct()
        return listOf(
            WebDavServerProfile(
                id = ServerSettings.DEFAULT_SERVER_ID,
                name = "Servidor Principal",
                activeRootUrl = activeUrl,
                rootUrls = savedList,
                username = prefs[Keys.USERNAME] ?: "",
                password = prefs[Keys.PASSWORD] ?: ""
            )
        )
    }

    private fun writeServersToPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        servers: List<WebDavServerProfile>,
        activeServerId: String
    ) {
        val safeServers = servers.ifEmpty { listOf(ServerSettings.defaultServerProfile()) }
        val active = safeServers.firstOrNull { it.id == activeServerId } ?: safeServers.first()
        prefs[Keys.SERVERS_JSON] = serializeServersList(safeServers)
        prefs[Keys.ACTIVE_SERVER_ID] = active.id
        // Keep legacy keys in sync
        prefs[Keys.BASE_URL] = active.normalizedActiveRootUrl
        prefs[Keys.SAVED_ROOT_URLS] = serializeStringList(active.rootUrls)
        prefs[Keys.USERNAME] = active.username
        prefs[Keys.PASSWORD] = active.password
    }

    private fun parseServersList(raw: String): List<WebDavServerProfile> {
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<WebDavServerProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").ifBlank { continue }
                val name = o.optString("name", "").ifBlank { "Servidor" }
                val activeRoot = ServerSettings.normalizeRootUrl(
                    o.optString("activeRootUrl", ServerSettings.DEFAULT_WEBDAV_URL)
                )
                val rootsArr = o.optJSONArray("rootUrls")
                val roots = if (rootsArr != null) {
                    List(rootsArr.length()) { j -> ServerSettings.normalizeRootUrl(rootsArr.optString(j, "")) }
                        .filter { it.isNotBlank() }
                } else emptyList()
                val mergedRoots = (roots + activeRoot).distinct()
                list.add(
                    WebDavServerProfile(
                        id = id,
                        name = name,
                        activeRootUrl = activeRoot,
                        rootUrls = mergedRoots,
                        username = o.optString("username", ""),
                        password = o.optString("password", "")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun serializeServersList(servers: List<WebDavServerProfile>): String {
        val arr = JSONArray()
        for (srv in servers) {
            val rootsArr = JSONArray()
            srv.rootUrls.map { ServerSettings.normalizeRootUrl(it) }.distinct().forEach { rootsArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", srv.id)
                    put("name", srv.name)
                    put("activeRootUrl", srv.normalizedActiveRootUrl)
                    put("rootUrls", rootsArr)
                    put("username", srv.username)
                    put("password", srv.password)
                }
            )
        }
        return arr.toString()
    }

    suspend fun addPendingInstall(record: PendingInstallRecord) {
        context.dataStore.edit { prefs ->
            val current = parsePendingInstalls(prefs[Keys.PENDING_INSTALLS])
                .filterNot { it.packageName == record.packageName && it.fileUriString == record.fileUriString }
                .toMutableList()
            current.add(record)
            prefs[Keys.PENDING_INSTALLS] = serializePendingInstalls(current)
        }
    }

    suspend fun getPendingInstalls(): List<PendingInstallRecord> {
        val raw = context.dataStore.data.first()[Keys.PENDING_INSTALLS]
        return parsePendingInstalls(raw)
    }

    suspend fun removePendingInstalls(toRemove: List<PendingInstallRecord>) {
        if (toRemove.isEmpty()) return
        val removeKeys = toRemove.map { "${it.packageName}|${it.fileUriString}" }.toSet()
        context.dataStore.edit { prefs ->
            val remaining = parsePendingInstalls(prefs[Keys.PENDING_INSTALLS])
                .filterNot { "${it.packageName}|${it.fileUriString}" in removeKeys }
            prefs[Keys.PENDING_INSTALLS] = serializePendingInstalls(remaining)
        }
    }

    suspend fun cacheApkHint(versionUrl: String, packageName: String, minSdk: Int, versionCode: Long) {
        context.dataStore.edit { prefs ->
            val json = runCatching {
                JSONObject(prefs[Keys.LOCAL_APK_INFO_CACHE] ?: "{}")
            }.getOrDefault(JSONObject())
            json.put(
                versionUrl,
                JSONObject().apply {
                    put("packageName", packageName)
                    put("minSdk", minSdk)
                    put("versionCode", versionCode)
                }
            )
            prefs[Keys.LOCAL_APK_INFO_CACHE] = json.toString()
        }
    }

    suspend fun getApkHints(): Map<String, Triple<String, Int, Long>> {
        val raw = context.dataStore.data.first()[Keys.LOCAL_APK_INFO_CACHE] ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Triple<String, Int, Long>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.optJSONObject(k) ?: continue
                result[k] = Triple(
                    item.optString("packageName", ""),
                    item.optInt("minSdk", 0),
                    item.optLong("versionCode", 0L)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    suspend fun getCachedFavorites(normalizedRootUrl: String): List<FavoriteAppEntry> {
        val normRoot = ServerSettings.normalizeRootUrl(normalizedRootUrl)
        val raw = context.dataStore.data.first()[Keys.FAVORITES_BY_ROOT_JSON] ?: return emptyList()
        return runCatching {
            val mapObj = JSONObject(raw)
            val entryJson = mapObj.optString(normRoot, "")
            if (entryJson.isBlank()) emptyList() else FavoritesUtil.parseFavoritesJson(entryJson)
        }.getOrDefault(emptyList())
    }

    suspend fun saveCachedFavorites(normalizedRootUrl: String, favorites: List<FavoriteAppEntry>) {
        val normRoot = ServerSettings.normalizeRootUrl(normalizedRootUrl)
        val serialized = FavoritesUtil.serializeFavoritesJson(favorites)
        context.dataStore.edit { prefs ->
            val mapObj = runCatching {
                JSONObject(prefs[Keys.FAVORITES_BY_ROOT_JSON] ?: "{}")
            }.getOrDefault(JSONObject())
            mapObj.put(normRoot, serialized)
            prefs[Keys.FAVORITES_BY_ROOT_JSON] = mapObj.toString()
        }
    }

    suspend fun getCachedGitHubRepos(normalizedRootUrl: String): List<GitHubRepoProject> {
        val normRoot = ServerSettings.normalizeRootUrl(normalizedRootUrl)
        val raw = context.dataStore.data.first()[Keys.GITHUB_REPOS_BY_ROOT_JSON] ?: return emptyList()
        return runCatching {
            val mapObj = JSONObject(raw)
            val entryJson = mapObj.optString(normRoot, "")
            if (entryJson.isBlank()) emptyList() else GitHubReposUtil.parseGitHubReposJson(entryJson)
        }.getOrDefault(emptyList())
    }

    suspend fun saveCachedGitHubRepos(normalizedRootUrl: String, projects: List<GitHubRepoProject>) {
        val normRoot = ServerSettings.normalizeRootUrl(normalizedRootUrl)
        val serialized = GitHubReposUtil.serializeGitHubReposJson(projects)
        context.dataStore.edit { prefs ->
            val mapObj = runCatching {
                JSONObject(prefs[Keys.GITHUB_REPOS_BY_ROOT_JSON] ?: "{}")
            }.getOrDefault(JSONObject())
            mapObj.put(normRoot, serialized)
            prefs[Keys.GITHUB_REPOS_BY_ROOT_JSON] = mapObj.toString()
        }
    }

    suspend fun getInstalledAppOrigins(): Map<String, InstalledAppOriginHint> {
        val raw = context.dataStore.data.first()[Keys.INSTALLED_ORIGINS_JSON] ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, InstalledAppOriginHint>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkgKey = keys.next()
                val item = obj.optJSONObject(pkgKey) ?: continue
                val pkg = item.optString("packageName", pkgKey).trim()
                val repoId = item.optString("repoId", "").trim()
                val repoName = item.optString("repoName", "").trim()
                if (pkg.isNotEmpty() && repoId.isNotEmpty()) {
                    map[pkg.lowercase(java.util.Locale.ROOT)] = InstalledAppOriginHint(
                        packageName = pkg,
                        repoId = repoId,
                        repoName = repoName.ifBlank { repoId },
                        signerSha256 = item.optString("signerSha256", "").trim().lowercase(java.util.Locale.ROOT),
                        updatedAtMillis = item.optLong("updatedAtMillis", 0L)
                    )
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun saveInstalledAppOrigin(
        packageName: String,
        repoId: String,
        repoName: String,
        signerSha256: String = ""
    ) {
        val pkgClean = packageName.trim()
        if (pkgClean.isBlank() || repoId.isBlank()) return
        val pkgLower = pkgClean.lowercase(java.util.Locale.ROOT)
        context.dataStore.edit { prefs ->
            val obj = runCatching {
                JSONObject(prefs[Keys.INSTALLED_ORIGINS_JSON] ?: "{}")
            }.getOrDefault(JSONObject())
            val prevSigner = obj.optJSONObject(pkgLower)?.optString("signerSha256", "")?.trim().orEmpty()
            obj.put(
                pkgLower,
                JSONObject().apply {
                    put("packageName", pkgClean)
                    put("repoId", repoId)
                    put("repoName", repoName)
                    put(
                        "signerSha256",
                        signerSha256.trim().lowercase(java.util.Locale.ROOT).ifBlank { prevSigner }
                    )
                    put("updatedAtMillis", System.currentTimeMillis())
                }
            )
            prefs[Keys.INSTALLED_ORIGINS_JSON] = obj.toString()
        }
    }

    private fun parsePendingInstalls(raw: String?): List<PendingInstallRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                PendingInstallRecord(
                    packageName = o.optString("packageName", ""),
                    versionCode = o.optLong("versionCode", 0L),
                    appName = o.optString("appName", ""),
                    fileUriString = o.optString("fileUriString", ""),
                    filePath = o.optString("filePath", "").takeIf { it.isNotEmpty() }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializePendingInstalls(list: List<PendingInstallRecord>): String {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().apply {
                    put("packageName", r.packageName)
                    put("versionCode", r.versionCode)
                    put("appName", r.appName)
                    put("fileUriString", r.fileUriString)
                    put("filePath", r.filePath ?: "")
                }
            )
        }
        return arr.toString()
    }

    private fun parseStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.optString(i, "") }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun serializeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }
}
