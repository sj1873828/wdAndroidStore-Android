package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.DeviceAppManager
import com.example.data.FdroidRepoRepository
import com.example.data.LibreTranslateClient
import com.example.data.RepoSyncCompletionEvent
import com.example.data.RepoSyncCoordinator
import com.example.data.SettingsRepository
import com.example.data.StoreRepository
import com.example.data.UpdateNotificationManager
import com.example.data.WebDavClient
import com.example.model.AppThemeMode
import com.example.model.ExternalAppStore
import com.example.model.FavoriteAppEntry
import com.example.model.FavoritesUtil
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.InstalledAppInfo
import com.example.model.InstalledAppOriginHint
import com.example.model.InstalledAppPermission
import com.example.model.InstalledFilterMode
import com.example.model.InstalledFilterSortUtil
import com.example.model.InstalledStoreStatus
import com.example.model.LocalApkMetadata
import com.example.model.PendingInstallRecord
import com.example.model.RepoApkAsset
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoBatchPhase
import com.example.model.RepoBatchUpdateState
import com.example.model.RepoConfig
import com.example.model.RepoFilterSortUtil
import com.example.model.RepoSignatureUtil
import com.example.model.RepoSortMode
import com.example.model.RepoSubTab
import com.example.model.RepoTextTranslation
import com.example.model.RepoUpdateCandidate
import com.example.model.RepoUpdateDownloadStatus
import com.example.model.RepoUpdateItemState
import com.example.model.RepoVersionCompareUtil
import com.example.model.SdkVersionUtil
import com.example.model.ServerSettings
import com.example.model.SortMode
import com.example.model.StoreApp
import com.example.model.StoreFilterMode
import com.example.model.StoreFilterSortUtil
import com.example.model.StoreVersion
import com.example.model.TransferProgress
import com.example.model.UiFormFactorMode
import com.example.model.UpdateCandidate
import com.example.model.WebDavServerProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class MainUiState(
    val settings: ServerSettings = ServerSettings(),
    val storeApps: List<StoreApp> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val updateCandidates: List<UpdateCandidate> = emptyList(),
    val isLoadingStore: Boolean = true,
    val storeRefreshStatus: String? = null,
    val isLoadingInstalled: Boolean = false,
    val storeError: String? = null,
    val storeSearchQuery: String = "",
    val installedSearchQuery: String = "",
    val storeFilterMode: StoreFilterMode = StoreFilterMode.ALL,
    val installedFilterMode: InstalledFilterMode = InstalledFilterMode.USER,
    val selectedPackages: Set<String> = emptySet(),
    val isUninstallMode: Boolean = false,
    val isShareMode: Boolean = false,
    val isOpenAppMode: Boolean = false,
    val uninstallQueueRemaining: Int = 0,
    val hasUsageStatsPermission: Boolean = false,
    val transferProgress: TransferProgress = TransferProgress(),
    val selectedStoreAppKey: String? = null,
    val selectedInstalledPackage: String? = null,
    val selectedInstalledPermissions: List<InstalledAppPermission> = emptyList(),
    val availableExternalStores: Set<ExternalAppStore> = emptySet(),
    val markdownContent: String? = null,
    val isMarkdownLoading: Boolean = false,
    val markdownError: String? = null,
    val pickedLocalApk: LocalApkMetadata? = null,
    val pendingInstallNeedsPermission: PendingInstallRecord? = null,
    val connectionTestResult: String? = null,
    val isTestingConnection: Boolean = false,
    val tempFilesCount: Int = 0,
    val tempFilesBytes: Long = 0L,
    // Repositories (F-Droid / IzzyOnDroid / Custom)
    val repoApps: List<RepoApp> = emptyList(),
    val repoInstalledApps: List<Pair<RepoApp, InstalledAppInfo>> = emptyList(),
    val repoUpdates: List<RepoUpdateCandidate> = emptyList(),
    val repoUpdateItemStates: Map<String, RepoUpdateItemState> = emptyMap(),
    val isSyncingRepos: Boolean = false,
    val repoSyncPercent: Int = 0,
    val repoSyncStatus: String = "",
    val repoSearchQuery: String = "",
    val isRepoSearchVisible: Boolean = false,
    val selectedRepoSubTab: RepoSubTab = RepoSubTab.EXPLORE,
    val selectedRepoSourceId: String? = null,
    val selectedRepoAppKey: String? = null,
    val repoBatchUpdateState: RepoBatchUpdateState = RepoBatchUpdateState(),
    val translatedRepoTexts: Map<String, RepoTextTranslation> = emptyMap(),
    val favorites: List<FavoriteAppEntry> = emptyList(),
    val gitHubRepos: List<GitHubRepoProject> = emptyList(),
    val installedAppOriginHints: Map<String, InstalledAppOriginHint> = emptyMap()
) {
    val selectedStoreApp: StoreApp?
        get() = selectedStoreAppKey?.let { key -> storeApps.firstOrNull { it.key == key } }

    val selectedRepoApp: RepoApp?
        get() = selectedRepoAppKey?.let { key -> repoApps.firstOrNull { it.key == key } }

    val selectedInstalledApp: InstalledAppInfo?
        get() = selectedInstalledPackage?.let { pkg -> installedApps.firstOrNull { it.packageName == pkg } }

    val visibleStoreApps: List<StoreApp>
        get() = StoreFilterSortUtil.filterAndSort(
            storeApps = storeApps,
            installedApps = installedApps,
            updateCandidates = updateCandidates,
            favorites = favorites,
            searchQuery = storeSearchQuery,
            filterMode = storeFilterMode,
            sortMode = settings.storeSortMode
        ).map { it.first }

    val visibleRepoAppsForCurrentTab: List<RepoApp>
        get() = when (selectedRepoSubTab) {
            RepoSubTab.EXPLORE -> RepoFilterSortUtil.filterAndSortExplore(
                repoApps, repoSearchQuery, selectedRepoSourceId, settings.repoSortMode, favorites
            )
            RepoSubTab.INSTALLED -> RepoFilterSortUtil.filterAndSortInstalled(
                repoInstalledApps, repoSearchQuery, selectedRepoSourceId, settings.repoSortMode, favorites
            ).map { it.first }
            RepoSubTab.UPDATES -> RepoFilterSortUtil.filterAndSortUpdates(
                repoUpdates, repoSearchQuery, selectedRepoSourceId, settings.repoSortMode, favorites
            ).map { it.repoApp }
        }

    val visibleInstalledApps: List<InstalledAppInfo>
        get() = InstalledFilterSortUtil.filterAndSort(
            installedApps = installedApps,
            storeMarkdownLookup = InstalledFilterSortUtil.buildStoreMarkdownLookup(storeApps),
            searchQuery = installedSearchQuery,
            filterMode = installedFilterMode,
            sortMode = settings.installedSortMode
        )
}

sealed class UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
    data object OpenUnknownSourcesSettings : UiEvent()
    data class LaunchInstallConfirmationIntent(
        val intent: Intent,
        val packageName: String = "",
        val sessionId: Int = -1
    ) : UiEvent()
    data class LaunchSequentialApkInstallerIntent(
        val intent: Intent,
        val packageName: String,
        val token: Long
    ) : UiEvent()
    data class NavigateToMainTab(val tabIndex: Int, val repoSubTab: RepoSubTab? = null) : UiEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    val webDavClient = WebDavClient()
    private val storeRepository = StoreRepository(webDavClient, settingsRepository)
    private val fdroidRepoRepository = FdroidRepoRepository(application)
    private val libreTranslateClient = LibreTranslateClient(fdroidRepoRepository.publicHttpClient)
    private val deviceAppManager = DeviceAppManager(application, settingsRepository)
    private val updateNotificationManager = UpdateNotificationManager(application)

    val imageLoader: ImageLoader = ImageLoader.Builder(application)
        .okHttpClient { webDavClient.okHttpClient }
        .crossfade(false) // Snappy rendering on old devices
        .build()

    val publicImageLoader: ImageLoader = ImageLoader.Builder(application)
        .okHttpClient { fdroidRepoRepository.publicHttpClient }
        .crossfade(false)
        .build()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    @Volatile
    private var rawInstalledApps: List<InstalledAppInfo> = emptyList()
    private var loadStoreJob: Job? = null
    private var syncReposJob: Job? = null
    private var activeTransferJob: Job? = null
    private val pendingUninstallQueue = ArrayDeque<String>()
    private var activeUninstallPkg: String? = null

    private val pendingSequentialInstallQueue = ArrayDeque<RepoUpdateItemState>()
    private val activeUpdateDownloadJobs = ConcurrentHashMap<String, Job>()
    private val downloadSemaphore = Semaphore(3)
    private var batchDownloadJob: Job? = null
    private var awaitingSessionPackage: String? = null
    private var awaitingSessionId: Int? = null
    private var awaitingSequentialViewPackage: String? = null
    private var awaitingSequentialViewAppName: String = ""
    private var awaitingSequentialViewBeforeCode: Long = -1L
    private var awaitingSequentialViewTargetCode: Long = -1L
    private var awaitingSequentialViewToken: Long = 0L
    private var syncCachedDownloadsJob: Job? = null
    private val activeInstallSessionIds = ConcurrentHashMap.newKeySet<Int>()

    private val installSessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DeviceAppManager.ACTION_INSTALL_SESSION_STATUS) return
            handlePackageInstallerResult(intent)
        }
    }

    init {
        val filter = IntentFilter(DeviceAppManager.ACTION_INSTALL_SESSION_STATUS)
        ContextCompat.registerReceiver(
            application,
            installSessionReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        viewModelScope.launch {
            val initialSettings = settingsRepository.getSettings()
            webDavClient.updateSettings(initialSettings)
            val cachedGitHubRepos = settingsRepository.getCachedGitHubRepos(initialSettings.normalizedBaseUrl)
            val originHints = settingsRepository.getInstalledAppOrigins()
            val cachedRepoApps = fdroidRepoRepository.loadCachedApps(
                enabledRepos = initialSettings.repositories,
                enabledGitHubRepos = cachedGitHubRepos
            )
            val cachedFavorites = settingsRepository.getCachedFavorites(initialSettings.normalizedBaseUrl)
            _uiState.update {
                it.copy(
                    settings = initialSettings,
                    repoApps = cachedRepoApps,
                    favorites = cachedFavorites,
                    gitHubRepos = cachedGitHubRepos,
                    installedAppOriginHints = originHints,
                    hasUsageStatsPermission = deviceAppManager.hasUsageStatsPermission()
                )
            }
            refreshTempSummary()
            refreshInstalledApps()
            refreshStore()

            var lastRootUrl = initialSettings.normalizedBaseUrl
            settingsRepository.settingsFlow.collect { latest ->
                webDavClient.updateSettings(latest)
                val newRootUrl = latest.normalizedBaseUrl
                val rootChanged = newRootUrl != lastRootUrl
                lastRootUrl = newRootUrl
                val rootFavorites = if (rootChanged) {
                    settingsRepository.getCachedFavorites(newRootUrl)
                } else null
                val rootGitHubRepos = if (rootChanged) {
                    settingsRepository.getCachedGitHubRepos(newRootUrl)
                } else null
                val refreshedRepoApps = if (rootChanged) {
                    fdroidRepoRepository.loadCachedApps(
                        enabledRepos = latest.repositories,
                        enabledGitHubRepos = rootGitHubRepos.orEmpty()
                    )
                } else null
                _uiState.update { state ->
                    val effectiveGitHub = rootGitHubRepos ?: state.gitHubRepos
                    val validSource = state.selectedRepoSourceId?.takeIf { id ->
                        id == GitHubReposUtil.ALL_GITHUB_SOURCE_ID ||
                            latest.repositories.any { it.id == id && it.enabled } ||
                            effectiveGitHub.any { it.repoId == id && it.enabled }
                    }
                    state.copy(
                        settings = latest,
                        selectedRepoSourceId = validSource,
                        favorites = rootFavorites ?: state.favorites,
                        gitHubRepos = effectiveGitHub,
                        repoApps = refreshedRepoApps ?: state.repoApps
                    )
                }
                if (rootChanged) {
                    recomputeRepoMatches()
                }
            }
        }

        viewModelScope.launch {
            RepoSyncCoordinator.progress.collect { syncState ->
                _uiState.update {
                    it.copy(
                        isSyncingRepos = syncState.isSyncing,
                        repoSyncPercent = syncState.percent,
                        repoSyncStatus = syncState.statusText
                    )
                }
            }
        }

        viewModelScope.launch {
            RepoSyncCoordinator.completions.collect { event ->
                when (event) {
                    is RepoSyncCompletionEvent.Finished -> {
                        val result = event.result
                        if (result.gitHubProjectsMetadata.isNotEmpty()) {
                            val currentSettings = settingsRepository.getSettings()
                            val updatedGitHub = _uiState.value.gitHubRepos.map { proj ->
                                result.gitHubProjectsMetadata[proj.id] ?: proj
                            }
                            settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, updatedGitHub)
                            _uiState.update { it.copy(gitHubRepos = updatedGitHub) }
                        }
                        _uiState.update {
                            it.copy(
                                repoApps = result.apps,
                                isSyncingRepos = false,
                                repoSyncPercent = 100,
                                repoSyncStatus = ""
                            )
                        }
                        recomputeRepoMatches()
                        val targetLabel = when (val tid = result.targetSourceId) {
                            null -> null
                            GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> GitHubReposUtil.ALL_GITHUB_SOURCE_LABEL
                            else -> _uiState.value.settings.repositories.firstOrNull { it.id == tid }?.name
                                ?: _uiState.value.gitHubRepos.firstOrNull { it.repoId == tid }?.displayRepoName
                        }
                        if (result.failedRepos.isEmpty()) {
                            val msg = if (targetLabel != null) {
                                val syncedCount = result.syncedRepoCounts.values.sum()
                                "$targetLabel actualizado: $syncedCount aplicaciones"
                            } else {
                                "Repositorios sincronizados: ${result.apps.size} aplicaciones"
                            }
                            _events.emit(UiEvent.ShowMessage(msg))
                        } else {
                            val failNames = result.failedRepos.joinToString { "${it.first}: ${it.second}" }
                            _events.emit(UiEvent.ShowMessage("Sincronización parcial ($failNames)", isError = true))
                        }
                    }
                    is RepoSyncCompletionEvent.Failed -> {
                        _uiState.update {
                            it.copy(isSyncingRepos = false, repoSyncPercent = 0, repoSyncStatus = "")
                        }
                        _events.emit(UiEvent.ShowMessage(event.message, isError = !event.cancelled))
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { getApplication<Application>().unregisterReceiver(installSessionReceiver) }
    }

    fun markInitialPermissionsRequested() {
        viewModelScope.launch {
            settingsRepository.markInitialPermissionsRequested()
        }
    }

    fun refreshStore(forceReconnect: Boolean = false) {
        loadStoreJob?.cancel()
        loadStoreJob = viewModelScope.launch {
            val currentSettings = settingsRepository.getSettings()
            if (forceReconnect) {
                webDavClient.reconnect()
                updateNotificationManager.showStoreRefreshing(currentSettings.normalizedBaseUrl)
            }
            _uiState.update {
                it.copy(
                    isLoadingStore = true,
                    storeRefreshStatus = if (forceReconnect) {
                        "Reconectando con servidor WebDAV (${currentSettings.normalizedBaseUrl})…"
                    } else {
                        "Sincronizando aplicaciones de wdStore…"
                    },
                    storeError = null
                )
            }
            val remoteFavoritesResult = runCatching {
                storeRepository.loadFavorites(currentSettings)
            }
            if (remoteFavoritesResult.isSuccess) {
                val remoteFavorites = remoteFavoritesResult.getOrNull()
                if (remoteFavorites != null) {
                    settingsRepository.saveCachedFavorites(currentSettings.normalizedBaseUrl, remoteFavorites)
                    _uiState.update { it.copy(favorites = remoteFavorites) }
                }
            }

            val remoteGitHubResult = runCatching {
                storeRepository.loadGitHubRepos(currentSettings)
            }
            if (remoteGitHubResult.isSuccess) {
                val remoteGitHub = remoteGitHubResult.getOrNull()
                if (remoteGitHub != null) {
                    settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, remoteGitHub)
                    val refreshedRepoApps = fdroidRepoRepository.loadCachedApps(
                        enabledRepos = currentSettings.repositories,
                        enabledGitHubRepos = remoteGitHub
                    )
                    _uiState.update { it.copy(gitHubRepos = remoteGitHub, repoApps = refreshedRepoApps) }
                    recomputeRepoMatches()
                }
            }

            runCatching {
                storeRepository.loadStore(currentSettings)
            }.onSuccess { apps ->
                _uiState.update {
                    it.copy(
                        storeApps = apps,
                        isLoadingStore = false,
                        storeRefreshStatus = null,
                        storeError = null
                    )
                }
                recomputeMatches()
                if (forceReconnect) {
                    val updateCount = _uiState.value.updateCandidates.size
                    updateNotificationManager.showStoreRefreshComplete(apps.size, updateCount)
                    _events.emit(UiEvent.ShowMessage("Tienda WebDAV actualizada: ${apps.size} app(s)"))
                }
            }.onFailure { err ->
                val msg = err.message ?: "No se pudo conectar al servidor WebDAV"
                _uiState.update {
                    it.copy(
                        isLoadingStore = false,
                        storeRefreshStatus = null,
                        storeError = msg
                    )
                }
                if (forceReconnect) {
                    updateNotificationManager.showStoreRefreshError(msg)
                    _events.emit(UiEvent.ShowMessage("Error al conectar con WebDAV: $msg", isError = true))
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val hasUsage = deviceAppManager.hasUsageStatsPermission()
            _uiState.update {
                it.copy(
                    isLoadingInstalled = true,
                    hasUsageStatsPermission = hasUsage
                )
            }
            val includeSys = _uiState.value.installedFilterMode == InstalledFilterMode.ALL
            runCatching {
                val base = deviceAppManager.getInstalledApps(includeSystemApps = includeSys)
                if (hasUsage && base.isNotEmpty()) {
                    val cacheMap = deviceAppManager.queryCacheSizes(base.map { it.packageName })
                    base.map { app -> app.copy(cacheSizeBytes = cacheMap[app.packageName] ?: 0L) }
                } else {
                    base
                }
            }.onSuccess { installed ->
                rawInstalledApps = installed
                _uiState.update { it.copy(isLoadingInstalled = false) }
                recomputeMatches()
            }.onFailure {
                _uiState.update { it.copy(isLoadingInstalled = false) }
            }
        }
    }

    fun setStoreFilterMode(mode: StoreFilterMode) {
        _uiState.update { it.copy(storeFilterMode = mode) }
    }

    fun setInstalledFilterMode(mode: InstalledFilterMode) {
        val prevIncludeSys = _uiState.value.installedFilterMode == InstalledFilterMode.ALL
        val nextIncludeSys = mode == InstalledFilterMode.ALL
        _uiState.update { it.copy(installedFilterMode = mode) }
        if (prevIncludeSys != nextIncludeSys) {
            _uiState.update { it.copy(selectedPackages = emptySet()) }
            refreshInstalledApps()
        }
    }

    fun setStoreSearchQuery(query: String) {
        _uiState.update { it.copy(storeSearchQuery = query) }
    }

    fun setInstalledSearchQuery(query: String) {
        _uiState.update { it.copy(installedSearchQuery = query) }
    }

    fun setStoreSortMode(mode: SortMode) {
        viewModelScope.launch {
            settingsRepository.setStoreSortMode(mode)
        }
    }

    fun setInstalledSortMode(mode: SortMode) {
        viewModelScope.launch {
            settingsRepository.setInstalledSortMode(mode)
        }
    }

    fun buildUsageStatsSettingsIntent() = deviceAppManager.buildUsageStatsSettingsIntent()

    fun toggleOpenAppMode() {
        _uiState.update { state ->
            val nextMode = !state.isOpenAppMode
            state.copy(
                isOpenAppMode = nextMode,
                isUninstallMode = if (nextMode) false else state.isUninstallMode,
                isShareMode = if (nextMode) false else state.isShareMode
            )
        }
    }

    fun toggleUninstallMode() {
        _uiState.update { state ->
            val nextMode = !state.isUninstallMode
            state.copy(
                isUninstallMode = nextMode,
                isShareMode = if (nextMode) false else state.isShareMode,
                isOpenAppMode = if (nextMode) false else state.isOpenAppMode,
                selectedPackages = if (!nextMode) emptySet() else state.selectedPackages
            )
        }
    }

    fun exitUninstallMode() {
        pendingUninstallQueue.clear()
        activeUninstallPkg = null
        _uiState.update {
            it.copy(
                isUninstallMode = false,
                selectedPackages = emptySet(),
                uninstallQueueRemaining = 0
            )
        }
    }

    fun onShareIconClickedInInstalled() {
        val selected = _uiState.value.selectedPackages
        if (selected.isNotEmpty()) {
            shareSelectedInstalledApps()
        } else {
            _uiState.update { state ->
                val nextMode = !state.isShareMode
                state.copy(
                    isShareMode = nextMode,
                    isUninstallMode = if (nextMode) false else state.isUninstallMode,
                    isOpenAppMode = if (nextMode) false else state.isOpenAppMode
                )
            }
        }
    }

    fun exitShareMode() {
        _uiState.update { it.copy(isShareMode = false, selectedPackages = emptySet()) }
    }

    fun openInstalledAppDetail(app: InstalledAppInfo) {
        val stores = deviceAppManager.findInstalledExternalStores()
        _uiState.update {
            it.copy(
                selectedInstalledPackage = app.packageName,
                selectedInstalledPermissions = emptyList(),
                availableExternalStores = stores
            )
        }
        loadInstalledAppPermissions(app.packageName)
    }

    fun closeInstalledAppDetail() {
        _uiState.update {
            it.copy(
                selectedInstalledPackage = null,
                selectedInstalledPermissions = emptyList()
            )
        }
    }

    fun navigateInstalledAppByOffset(offset: Int) {
        val state = _uiState.value
        val currentPkg = state.selectedInstalledPackage ?: return
        val visible = state.visibleInstalledApps
        val idx = visible.indexOfFirst { it.packageName == currentPkg }
        if (idx < 0) return
        val targetIdx = idx + offset
        if (targetIdx in visible.indices) {
            val targetPkg = visible[targetIdx].packageName
            _uiState.update {
                it.copy(
                    selectedInstalledPackage = targetPkg,
                    selectedInstalledPermissions = emptyList()
                )
            }
            loadInstalledAppPermissions(targetPkg)
        }
    }

    private fun loadInstalledAppPermissions(packageName: String) {
        viewModelScope.launch {
            val perms = deviceAppManager.getInstalledAppPermissions(packageName)
            _uiState.update { state ->
                if (state.selectedInstalledPackage == packageName) {
                    state.copy(selectedInstalledPermissions = perms)
                } else {
                    state
                }
            }
        }
    }

    fun launchInstalledApp(packageName: String) {
        if (!deviceAppManager.launchInstalledApp(packageName)) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Esta aplicación no tiene una actividad principal para abrirse"))
            }
        }
    }

    fun openInstalledAppSystemInfo(packageName: String) {
        runCatching {
            val intent = Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            getApplication<Application>().startActivity(intent)
        }
    }

    fun openInstalledAppInStore(packageName: String, store: ExternalAppStore) {
        deviceAppManager.openPackageInExternalStore(packageName, store).onFailure { err ->
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        err.message ?: "No se pudo abrir ${store.label}",
                        isError = false
                    )
                )
            }
        }
    }

    fun shareSingleInstalledApp(app: InstalledAppInfo) {
        shareInstalledAppsList(listOf(app))
    }

    fun shareSelectedInstalledApps() {
        val selected = _uiState.value.selectedPackages
        val appsToShare = _uiState.value.installedApps.filter { it.packageName in selected }
        if (appsToShare.isEmpty()) return
        shareInstalledAppsList(appsToShare)
    }

    private fun shareInstalledAppsList(appsToShare: List<InstalledAppInfo>) {
        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Preparando APK para compartir",
                        detail = if (appsToShare.size == 1) appsToShare.first().appName else "${appsToShare.size} aplicaciones",
                        isCancellable = true
                    )
                )
            }
            runCatching {
                deviceAppManager.prepareShareFilesForInstalled(appsToShare)
            }.onSuccess { uris ->
                _uiState.update {
                    it.copy(
                        transferProgress = TransferProgress(),
                        isShareMode = false,
                        selectedPackages = emptySet()
                    )
                }
                refreshTempSummary()
                if (uris.isNotEmpty()) {
                    deviceAppManager.launchShareChooser(
                        uris = uris,
                        title = if (appsToShare.size == 1) "Compartir ${appsToShare.first().appName}" else "Compartir ${uris.size} APKs"
                    )
                } else {
                    _events.emit(UiEvent.ShowMessage("No se encontraron archivos APK para compartir", isError = true))
                }
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err !is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Error al compartir: ${err.message}", isError = true))
                }
            }
        }
    }

    fun shareStoreVersion(app: StoreApp, version: StoreVersion) {
        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Descargando APK para compartir",
                        detail = "${app.name} (${version.label})",
                        bytesTransferred = 0L,
                        totalBytes = version.sizeBytes,
                        isCancellable = true
                    )
                )
            }
            runCatching {
                deviceAppManager.downloadApkToShareCache(
                    webDavClient = webDavClient,
                    appName = app.name,
                    version = version,
                    onProgress = { down, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = down,
                                    totalBytes = if (total > 0) total else version.sizeBytes
                                )
                            )
                        }
                    }
                )
            }.onSuccess { uri ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                refreshTempSummary()
                deviceAppManager.launchShareChooser(listOf(uri), "Compartir ${app.name}")
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Descarga cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al compartir APK: ${err.message}", isError = true))
                }
            }
        }
    }

    fun cancelActiveTransfer() {
        activeTransferJob?.cancel()
        activeTransferJob = null
        _uiState.update { it.copy(transferProgress = TransferProgress()) }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Transferencia cancelada"))
        }
    }

    fun addServerProfile(
        name: String,
        rootUrl: String,
        username: String,
        password: String,
        makeActive: Boolean = true
    ) {
        viewModelScope.launch {
            val created = settingsRepository.addServerProfile(name, rootUrl, username, password, makeActive)
            _events.emit(UiEvent.ShowMessage("Servidor «${created.name}» añadido"))
            if (makeActive) {
                closeStoreAppDetail()
                refreshStore()
            }
        }
    }

    fun updateServerProfile(
        serverId: String,
        name: String,
        rootUrl: String,
        username: String,
        password: String
    ) {
        viewModelScope.launch {
            settingsRepository.updateServerProfile(serverId, name, rootUrl, username, password)
            _events.emit(UiEvent.ShowMessage("Servidor actualizado"))
            if (_uiState.value.settings.activeServer.id == serverId) {
                refreshStore()
            }
        }
    }

    fun selectActiveServer(serverId: String) {
        viewModelScope.launch {
            settingsRepository.selectActiveServer(serverId)
            closeStoreAppDetail()
            refreshStore()
        }
    }

    fun removeServerProfile(serverId: String) {
        viewModelScope.launch {
            settingsRepository.removeServerProfile(serverId)
            closeStoreAppDetail()
            refreshStore()
        }
    }

    fun addRootUrl(rawUrl: String, serverId: String? = null) {
        if (rawUrl.isBlank()) return
        viewModelScope.launch {
            val cleaned = settingsRepository.addRootUrl(rawUrl, serverId)
            _events.emit(UiEvent.ShowMessage("Ruta añadida: $cleaned"))
        }
    }

    fun removeRootUrl(rawUrl: String, serverId: String? = null) {
        viewModelScope.launch {
            settingsRepository.removeRootUrl(rawUrl, serverId)
            refreshStore()
        }
    }

    fun selectActiveRootUrl(rawUrl: String, serverId: String? = null) {
        viewModelScope.launch {
            settingsRepository.setActiveRootUrl(rawUrl, serverId)
            _events.emit(UiEvent.ShowMessage("Cambiado a raíz: ${ServerSettings.normalizeRootUrl(rawUrl)}"))
            closeStoreAppDetail()
            refreshStore()
        }
    }

    fun moveOrCopyStoreToTarget(
        destServerId: String?,
        destRootRaw: String,
        copyOnly: Boolean,
        switchAfterMove: Boolean
    ) {
        val currentSettings = _uiState.value.settings
        val targetServer = destServerId?.let { id -> currentSettings.servers.firstOrNull { it.id == id } }
            ?: currentSettings.activeServer
        val destNormalized = ServerSettings.normalizeRootUrl(destRootRaw)
        val destSettings = targetServer.toServerSettingsForRoot(destNormalized)
        val isSameTarget = targetServer.id == currentSettings.activeServer.id &&
            destNormalized == currentSettings.normalizedBaseUrl
        if (isSameTarget) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Elige un destino distinto al actual", isError = true))
            }
            return
        }

        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val verb = if (copyOnly) "Copiando" else "Moviendo"
            val verbPast = if (copyOnly) "Copiados" else "Movidos"
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "$verb apks/ y md/ a ${targetServer.name}",
                        detail = destNormalized,
                        isCancellable = true
                    )
                )
            }
            runCatching {
                settingsRepository.addRootUrl(destNormalized, targetServer.id)
                storeRepository.moveOrCopyStoreToTarget(
                    sourceSettings = currentSettings,
                    destSettings = destSettings,
                    copyOnly = copyOnly,
                    tempCacheDir = getApplication<Application>().cacheDir,
                    onProgress = { detail, done, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    detail = detail,
                                    bytesTransferred = done.toLong(),
                                    totalBytes = total.toLong()
                                )
                            )
                        }
                    }
                )
            }.onSuccess { count ->
                if (switchAfterMove) {
                    settingsRepository.setActiveRootUrl(destNormalized, targetServer.id)
                    closeStoreAppDetail()
                }
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                _events.emit(UiEvent.ShowMessage("$verbPast $count elemento(s) en ${targetServer.name} ($destNormalized)"))
                refreshStore()
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Operación cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al transferir: ${err.message}", isError = true))
                }
            }
        }
    }

    fun moveOrCopySingleStoreApp(
        app: StoreApp,
        destServerId: String,
        destRootRaw: String,
        copyOnly: Boolean
    ) {
        val currentSettings = _uiState.value.settings
        val targetServer = currentSettings.servers.firstOrNull { it.id == destServerId } ?: run {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Servidor de destino no encontrado", isError = true))
            }
            return
        }
        val destNormalized = ServerSettings.normalizeRootUrl(destRootRaw)
        val destSettings = targetServer.toServerSettingsForRoot(destNormalized)
        val totalBytes = app.versions.sumOf { it.sizeBytes.coerceAtLeast(0L) }

        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val verb = if (copyOnly) "Copiando" else "Moviendo"
            val verbPast = if (copyOnly) "copiada" else "movida"
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "$verb ${app.name}",
                        detail = "${targetServer.name} · $destNormalized",
                        bytesTransferred = 0L,
                        totalBytes = totalBytes,
                        isCancellable = true
                    )
                )
            }
            runCatching {
                storeRepository.moveOrCopyAppToTarget(
                    app = app,
                    sourceSettings = currentSettings,
                    destSettings = destSettings,
                    copyOnly = copyOnly,
                    tempCacheDir = getApplication<Application>().cacheDir,
                    onProgress = { detail, doneBytes, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    detail = detail,
                                    bytesTransferred = doneBytes,
                                    totalBytes = total
                                )
                            )
                        }
                    }
                )
            }.onSuccess {
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (!copyOnly) {
                    closeStoreAppDetail()
                }
                _events.emit(UiEvent.ShowMessage("${app.name} $verbPast a ${targetServer.name} ($destNormalized)"))
                refreshStore()
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Operación cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al ${if (copyOnly) "copiar" else "mover"}: ${err.message}", isError = true))
                }
            }
        }
    }

    fun exportSettingsToJsonAndCopy(): String {
        val json = settingsRepository.exportSettingsToJson(_uiState.value.settings)
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("wdandroidstore_config.json", json))
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Parámetros exportados a JSON y copiados al portapapeles"))
        }
        return json
    }

    fun importSettingsFromJson(
        rawJson: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            settingsRepository.importSettingsFromJson(rawJson)
                .onSuccess { imported ->
                    webDavClient.updateSettings(imported)
                    closeStoreAppDetail()
                    _events.emit(UiEvent.ShowMessage("Parámetros importados correctamente (${imported.servers.size} servidor(es))"))
                    onSuccess()
                    refreshStore()
                }
                .onFailure { err ->
                    onError(err.message ?: "JSON inválido o estructura incompatible")
                }
        }
    }

    fun startUninstallSelected() {
        val selected = _uiState.value.selectedPackages.toList()
        if (selected.isEmpty()) return
        pendingUninstallQueue.clear()
        pendingUninstallQueue.addAll(selected)
        activeUninstallPkg = null
        _uiState.update {
            it.copy(
                uninstallQueueRemaining = pendingUninstallQueue.size,
                selectedPackages = emptySet(),
                isUninstallMode = false
            )
        }
        launchNextUninstallInQueue()
    }

    private fun launchNextUninstallInQueue() {
        if (pendingUninstallQueue.isEmpty()) {
            activeUninstallPkg = null
            _uiState.update { it.copy(uninstallQueueRemaining = 0) }
            refreshInstalledApps()
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Proceso de desinstalación finalizado"))
            }
            return
        }
        val nextPkg = pendingUninstallQueue.removeFirst()
        activeUninstallPkg = nextPkg
        _uiState.update { it.copy(uninstallQueueRemaining = pendingUninstallQueue.size + 1) }
        runCatching {
            deviceAppManager.launchUninstall(nextPkg)
        }.onFailure {
            activeUninstallPkg = null
            launchNextUninstallInQueue()
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun toggleLightDarkTheme() {
        val current = _uiState.value.settings.themeMode
        val next = if (current == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT
        setThemeMode(next)
    }

    fun setUiFormFactorMode(mode: UiFormFactorMode) {
        viewModelScope.launch {
            settingsRepository.setUiFormFactorMode(mode)
        }
    }

    fun saveServerSettings(baseUrl: String, username: String, password: String) {
        viewModelScope.launch {
            settingsRepository.saveServerCredentials(baseUrl, username, password)
            _uiState.update { it.copy(connectionTestResult = null) }
            _events.emit(UiEvent.ShowMessage("Configuración WebDAV guardada"))
            refreshStore()
        }
    }

    fun testServerConnection(baseUrl: String, username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestResult = null) }
            val norm = ServerSettings.normalizeRootUrl(baseUrl)
            val testProfile = WebDavServerProfile(
                id = "test_conn",
                name = "Test",
                activeRootUrl = norm,
                rootUrls = listOf(norm),
                username = username.trim(),
                password = password
            )
            val testSettings = ServerSettings(
                activeServerId = testProfile.id,
                servers = listOf(testProfile)
            )
            webDavClient.withSettings(testSettings).testConnection(testSettings).onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestResult = "Conexión correcta ($count elementos en raíz)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestResult = "Error: ${err.message ?: "fallo de conexión"}"
                    )
                }
            }
            // Restore active settings in client
            webDavClient.updateSettings(_uiState.value.settings)
        }
    }

    fun toggleSelectInstalledApp(packageName: String) {
        _uiState.update { state ->
            val next = if (packageName in state.selectedPackages) {
                state.selectedPackages - packageName
            } else {
                state.selectedPackages + packageName
            }
            state.copy(selectedPackages = next)
        }
    }

    fun clearInstalledSelection() {
        _uiState.update { it.copy(selectedPackages = emptySet()) }
    }

    fun selectAllVisibleInstalled(visiblePackages: List<String>) {
        _uiState.update { state ->
            val allSelected = visiblePackages.isNotEmpty() && visiblePackages.all { it in state.selectedPackages }
            state.copy(
                selectedPackages = if (allSelected) {
                    state.selectedPackages - visiblePackages.toSet()
                } else {
                    state.selectedPackages + visiblePackages
                }
            )
        }
    }

    fun backupSelectedApps() {
        val selected = _uiState.value.selectedPackages
        if (selected.isEmpty()) return
        val appsToBackup = _uiState.value.installedApps.filter { it.packageName in selected }
        if (appsToBackup.isEmpty()) return

        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            var successCount = 0
            var failMessage: String? = null
            var wasCancelled = false

            try {
                for ((index, app) in appsToBackup.withIndex()) {
                    val apkFile = File(app.apkPath)
                    if (!apkFile.exists()) continue

                    _uiState.update {
                        it.copy(
                            transferProgress = TransferProgress(
                                isActive = true,
                                title = "Backup (${index + 1}/${appsToBackup.size})",
                                detail = "${app.appName} v${app.versionName}",
                                bytesTransferred = 0L,
                                totalBytes = apkFile.length(),
                                isCancellable = true
                            )
                        )
                    }
                    val iconBytes = deviceAppManager.extractAppIconPng(app.packageName)
                    val targetName = app.matchedStoreAppName ?: app.appName

                    runCatching {
                        storeRepository.uploadApkToStore(
                            settings = settings,
                            appNameRaw = targetName,
                            versionRaw = app.versionName,
                            apkFile = apkFile,
                            packageName = app.packageName,
                            versionCode = app.versionCode,
                            minSdk = app.minSdk,
                            iconPngBytes = iconBytes,
                            customMarkdown = null,
                            allowDuplicateRename = true,
                            onProgress = { uploaded, total ->
                                _uiState.update {
                                    it.copy(
                                        transferProgress = it.transferProgress.copy(
                                            bytesTransferred = uploaded,
                                            totalBytes = total
                                        )
                                    )
                                }
                            }
                        )
                    }.onSuccess {
                        successCount++
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        failMessage = err.message
                    }
                }
            } catch (_: CancellationException) {
                wasCancelled = true
            }

            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(),
                    selectedPackages = emptySet()
                )
            }

            if (wasCancelled) {
                _events.emit(UiEvent.ShowMessage("Subida cancelada ($successCount completada(s))"))
                if (successCount > 0) refreshStore()
            } else if (successCount > 0) {
                _events.emit(UiEvent.ShowMessage("Backup completado: $successCount app(s) subidas"))
                refreshStore()
            } else if (failMessage != null) {
                _events.emit(UiEvent.ShowMessage("Error en backup: $failMessage", isError = true))
            }
        }
    }

    fun backupSingleInstalledApp(app: InstalledAppInfo, forceNewCopy: Boolean = true) {
        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            val apkFile = File(app.apkPath)
            if (!apkFile.exists()) {
                _events.emit(UiEvent.ShowMessage("No se pudo acceder al APK de ${app.appName}", isError = true))
                return@launch
            }

            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Subiendo copia a WebDAV",
                        detail = "${app.appName} v${app.versionName}",
                        bytesTransferred = 0L,
                        totalBytes = apkFile.length(),
                        isCancellable = true
                    )
                )
            }

            val iconBytes = deviceAppManager.extractAppIconPng(app.packageName)
            val targetName = app.matchedStoreAppName ?: app.appName

            runCatching {
                storeRepository.uploadApkToStore(
                    settings = settings,
                    appNameRaw = targetName,
                    versionRaw = app.versionName,
                    apkFile = apkFile,
                    packageName = app.packageName,
                    versionCode = app.versionCode,
                    minSdk = app.minSdk,
                    iconPngBytes = iconBytes,
                    customMarkdown = null,
                    allowDuplicateRename = forceNewCopy,
                    onProgress = { uploaded, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = uploaded,
                                    totalBytes = total
                                )
                            )
                        }
                    }
                )
            }.onSuccess { uploadedFile ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                _events.emit(UiEvent.ShowMessage("${app.appName} subida ($uploadedFile)"))
                refreshStore()
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Subida cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al subir: ${err.message}", isError = true))
                }
            }
        }
    }

    fun uploadUpdateCandidate(candidate: UpdateCandidate) {
        backupSingleInstalledApp(candidate.installedApp, forceNewCopy = true)
    }

    fun installStoreVersion(appName: String, version: StoreVersion) {
        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Descargando en Download/wdandroidstore",
                        detail = "$appName (${version.label})",
                        bytesTransferred = 0L,
                        totalBytes = version.sizeBytes,
                        isCancellable = true
                    )
                )
            }

            runCatching {
                deviceAppManager.downloadApkToDownloads(
                    webDavClient = webDavClient,
                    appName = appName,
                    version = version,
                    onProgress = { down, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = down,
                                    totalBytes = if (total > 0) total else version.sizeBytes
                                )
                            )
                        }
                    }
                )
            }.onSuccess { pendingRecord ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (deviceAppManager.canRequestPackageInstalls()) {
                    val unattended = _uiState.value.settings.unattendedInstallEnabled
                    runCatching {
                        if (unattended) {
                            val sessionId = deviceAppManager.installViaPackageInstallerSession(pendingRecord, unattended = true)
                            activeInstallSessionIds.add(sessionId)
                        } else {
                            deviceAppManager.launchApkInstaller(pendingRecord)
                        }
                    }.onFailure { err ->
                        val fallback = runCatching {
                            if (unattended) {
                                deviceAppManager.launchApkInstaller(pendingRecord)
                            } else {
                                val sessionId = deviceAppManager.installViaPackageInstallerSession(pendingRecord, unattended = false)
                                activeInstallSessionIds.add(sessionId)
                            }
                        }
                        if (fallback.isFailure) {
                            _events.emit(UiEvent.ShowMessage("Error al abrir instalador: ${err.message}", isError = true))
                        }
                    }
                } else {
                    _uiState.update { it.copy(pendingInstallNeedsPermission = pendingRecord) }
                    _events.emit(UiEvent.OpenUnknownSourcesSettings)
                }
                viewModelScope.launch { refreshTempSummary() }
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Descarga cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al descargar APK: ${err.message}", isError = true))
                }
            }
        }
    }

    fun resumePendingPermissionInstall() {
        val pending = _uiState.value.pendingInstallNeedsPermission ?: return
        _uiState.update { it.copy(pendingInstallNeedsPermission = null) }
        if (deviceAppManager.canRequestPackageInstalls()) {
            val unattended = _uiState.value.settings.unattendedInstallEnabled
            val batchInstalling = _uiState.value.repoBatchUpdateState.let {
                it.isRunning && it.phase == RepoBatchPhase.INSTALLING
            }
            viewModelScope.launch {
                val pkgLower = pending.packageName.lowercase(Locale.ROOT)
                if (!unattended && !batchInstalling) {
                    runCatching {
                        deviceAppManager.launchApkInstaller(pending)
                    }.onSuccess {
                        updateRepoItemState(pkgLower) { current ->
                            current.copy(status = RepoUpdateDownloadStatus.DOWNLOADED, errorMessage = null)
                        }
                    }.onFailure { err ->
                        updateRepoItemState(pkgLower) { current ->
                            current.copy(status = RepoUpdateDownloadStatus.ERROR, errorMessage = err.message)
                        }
                        _events.emit(UiEvent.ShowMessage("Error al abrir instalador: ${err.message}", isError = true))
                    }
                    return@launch
                }

                if (batchInstalling) {
                    if (!unattended) {
                        val nextItem = RepoUpdateItemState(
                            packageName = pending.packageName,
                            appName = pending.appName,
                            versionName = "",
                            versionCode = pending.versionCode,
                            status = RepoUpdateDownloadStatus.DOWNLOADED,
                            pendingRecord = pending
                        )
                        pendingSequentialInstallQueue.addFirst(nextItem)
                        processNextSequentialInstall()
                        return@launch
                    }
                    awaitingSessionPackage = pending.packageName
                    awaitingSessionId = null
                    updateRepoItemState(pkgLower) { current ->
                        current.copy(status = RepoUpdateDownloadStatus.INSTALLING, errorMessage = null)
                    }
                    runCatching {
                        deviceAppManager.installViaPackageInstallerSession(pending, unattended = true)
                    }.onSuccess { sessionId ->
                        awaitingSessionId = sessionId
                        activeInstallSessionIds.add(sessionId)
                    }.onFailure { err ->
                        awaitingSessionPackage = null
                        awaitingSessionId = null
                        updateRepoItemState(pkgLower) { current ->
                            current.copy(status = RepoUpdateDownloadStatus.ERROR, errorMessage = err.message)
                        }
                        incrementSequentialErrorAndAdvance()
                    }
                    return@launch
                }

                updateRepoItemState(pkgLower) { current ->
                    current.copy(status = RepoUpdateDownloadStatus.INSTALLING, errorMessage = null)
                }
                runCatching {
                    awaitingSessionPackage = pending.packageName
                    awaitingSessionId = null
                    deviceAppManager.installViaPackageInstallerSession(pending, unattended = unattended)
                }.onSuccess { sessionId ->
                    awaitingSessionId = sessionId
                    activeInstallSessionIds.add(sessionId)
                }.onFailure { err ->
                    awaitingSessionPackage = null
                    awaitingSessionId = null
                    updateRepoItemState(pkgLower) { current ->
                        current.copy(status = RepoUpdateDownloadStatus.ERROR, errorMessage = err.message)
                    }
                    if (!unattended) {
                        runCatching { deviceAppManager.launchApkInstaller(pending) }
                    }
                }
            }
        } else if (_uiState.value.repoBatchUpdateState.isRunning) {
            cancelRepoBatchUpdate()
        }
    }

    fun clearPendingPermissionPrompt() {
        _uiState.update { it.copy(pendingInstallNeedsPermission = null) }
    }

    fun buildUnknownSourcesSettingsIntent() = deviceAppManager.buildInstallSourcesSettingsIntent()

    fun onLocalApkPicked(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                deviceAppManager.parsePickedApk(uri)
            }.onSuccess { metadata ->
                _uiState.update { it.copy(pickedLocalApk = metadata) }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("No se pudo leer el APK: ${err.message}", isError = true))
            }
        }
    }

    fun dismissLocalApkDialog() {
        val path = _uiState.value.pickedLocalApk?.filePath
        if (path != null) {
            runCatching { File(path).delete() }
        }
        _uiState.update { it.copy(pickedLocalApk = null) }
    }

    fun uploadPickedLocalApk(
        metadata: LocalApkMetadata,
        appName: String,
        version: String,
        markdown: String
    ) {
        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val file = File(metadata.filePath)
            if (!file.exists()) {
                _events.emit(UiEvent.ShowMessage("El archivo APK temporal ya no existe.", isError = true))
                _uiState.update { it.copy(pickedLocalApk = null) }
                return@launch
            }
            val settings = settingsRepository.getSettings()
            _uiState.update {
                it.copy(
                    pickedLocalApk = null,
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Subiendo APK a la tienda",
                        detail = "$appName v$version",
                        bytesTransferred = 0L,
                        totalBytes = file.length(),
                        isCancellable = true
                    )
                )
            }

            runCatching {
                storeRepository.uploadApkToStore(
                    settings = settings,
                    appNameRaw = appName,
                    versionRaw = version,
                    apkFile = file,
                    packageName = metadata.packageName,
                    versionCode = metadata.versionCode,
                    minSdk = metadata.minSdk,
                    iconPngBytes = metadata.iconPngBytes,
                    customMarkdown = markdown.takeIf { it.isNotBlank() },
                    allowDuplicateRename = false,
                    onProgress = { uploaded, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = uploaded,
                                    totalBytes = total
                                )
                            )
                        }
                    }
                )
            }.onSuccess { uploadedName ->
                runCatching { file.delete() }
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                _events.emit(UiEvent.ShowMessage("APK añadido: $uploadedName"))
                refreshTempSummary()
                refreshStore()
            }.onFailure { err ->
                runCatching { file.delete() }
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Subida cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al subir APK: ${err.message}", isError = true))
                }
            }
        }
    }

    fun openStoreAppDetail(app: StoreApp) {
        _uiState.update {
            it.copy(
                selectedStoreAppKey = app.key,
                markdownContent = app.markdownText,
                isMarkdownLoading = app.markdownText == null,
                markdownError = null
            )
        }
        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            runCatching {
                storeRepository.loadOrCreateMarkdown(settings, app)
            }.onSuccess { md ->
                _uiState.update { state ->
                    val updatedApps = state.storeApps.map {
                        if (it.key == app.key) it.copy(markdownText = md) else it
                    }
                    if (state.selectedStoreAppKey == app.key) {
                        state.copy(storeApps = updatedApps, markdownContent = md, isMarkdownLoading = false)
                    } else {
                        state.copy(storeApps = updatedApps)
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    if (it.selectedStoreAppKey == app.key && it.markdownContent == null) {
                        it.copy(isMarkdownLoading = false, markdownError = err.message)
                    } else it
                }
            }
        }
    }

    fun closeStoreAppDetail() {
        _uiState.update {
            it.copy(
                selectedStoreAppKey = null,
                markdownContent = null,
                isMarkdownLoading = false,
                markdownError = null
            )
        }
    }

    fun navigateStoreAppByOffset(offset: Int) {
        val state = _uiState.value
        val currentKey = state.selectedStoreAppKey ?: return
        val visible = state.visibleStoreApps
        val idx = visible.indexOfFirst { it.key == currentKey }
        if (idx < 0) return
        val targetIdx = idx + offset
        if (targetIdx in visible.indices) {
            openStoreAppDetail(visible[targetIdx])
        }
    }

    fun toggleFavoriteStoreApp(app: StoreApp) {
        viewModelScope.launch {
            val currentFavorites = _uiState.value.favorites
            val updatedFavorites = FavoritesUtil.toggleStoreAppFavorite(app, currentFavorites)
            _uiState.update { it.copy(favorites = updatedFavorites) }
            val settings = settingsRepository.getSettings()
            settingsRepository.saveCachedFavorites(settings.normalizedBaseUrl, updatedFavorites)
            runCatching {
                storeRepository.saveFavorites(settings, updatedFavorites)
            }.onFailure { err ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "Favorito guardado en local, pero no se pudo escribir favoritos.json en WebDAV: ${err.message}",
                        isError = true
                    )
                )
            }
        }
    }

    fun toggleFavoriteRepoApp(app: RepoApp) {
        viewModelScope.launch {
            val currentFavorites = _uiState.value.favorites
            val updatedFavorites = FavoritesUtil.toggleRepoAppFavorite(app, currentFavorites)
            _uiState.update { it.copy(favorites = updatedFavorites) }
            val settings = settingsRepository.getSettings()
            settingsRepository.saveCachedFavorites(settings.normalizedBaseUrl, updatedFavorites)
            runCatching {
                storeRepository.saveFavorites(settings, updatedFavorites)
            }.onFailure { err ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "Favorito guardado en local, pero no se pudo escribir favoritos.json en WebDAV: ${err.message}",
                        isError = true
                    )
                )
            }
        }
    }

    fun toggleFavoriteInstalledApp(app: InstalledAppInfo) {
        viewModelScope.launch {
            val currentFavorites = _uiState.value.favorites
            val updatedFavorites = FavoritesUtil.toggleInstalledAppFavorite(app, currentFavorites)
            _uiState.update { it.copy(favorites = updatedFavorites) }
            val settings = settingsRepository.getSettings()
            settingsRepository.saveCachedFavorites(settings.normalizedBaseUrl, updatedFavorites)
            runCatching {
                storeRepository.saveFavorites(settings, updatedFavorites)
            }.onFailure { err ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "Favorito guardado en local, pero no se pudo escribir favoritos.json en WebDAV: ${err.message}",
                        isError = true
                    )
                )
            }
        }
    }

    fun saveMarkdown(app: StoreApp, text: String) {
        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            runCatching {
                storeRepository.saveMarkdown(settings, app, text)
            }.onSuccess {
                _uiState.update { state ->
                    val updatedApps = state.storeApps.map {
                        if (it.key == app.key) it.copy(markdownText = text) else it
                    }
                    state.copy(storeApps = updatedApps, markdownContent = text)
                }
                _events.emit(UiEvent.ShowMessage("Descripción Markdown guardada"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("Error al guardar Markdown: ${err.message}", isError = true))
            }
        }
    }

    fun appendLinksToMarkdown(app: StoreApp, rawUrlsInput: String) {
        val urls = rawUrlsInput
            .split(Regex("""[\s,;]+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { raw ->
                if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                    raw
                } else {
                    "https://$raw"
                }
            }
            .distinct()

        if (urls.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Introduce al menos una URL válida", isError = true))
            }
            return
        }

        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            val currentMd = _uiState.value.markdownContent
                ?: app.markdownText
                ?: runCatching { storeRepository.loadOrCreateMarkdown(settings, app) }.getOrDefault("# ${app.name}\n")

            val newLines = urls.filterNot { url -> currentMd.contains(url, ignoreCase = true) }
                .map { url -> "- [$url]($url)" }

            if (newLines.isEmpty()) {
                _events.emit(UiEvent.ShowMessage("Esos enlaces ya estaban guardados en la descripción"))
                return@launch
            }

            val updatedMd = buildString {
                append(currentMd.trimEnd())
                if (!currentMd.contains("## Enlaces", ignoreCase = true)) {
                    append("\n\n## Enlaces")
                }
                append("\n")
                append(newLines.joinToString("\n"))
                append("\n")
            }

            runCatching {
                storeRepository.saveMarkdown(settings, app, updatedMd)
            }.onSuccess {
                _uiState.update { state ->
                    val updatedApps = state.storeApps.map {
                        if (it.key == app.key) it.copy(markdownText = updatedMd) else it
                    }
                    state.copy(storeApps = updatedApps, markdownContent = updatedMd)
                }
                _events.emit(UiEvent.ShowMessage("${newLines.size} enlace(s) añadido(s) al Markdown"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("Error al guardar enlaces: ${err.message}", isError = true))
            }
        }
    }

    fun deleteStoreVersion(app: StoreApp, version: StoreVersion) {
        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            runCatching {
                storeRepository.deleteVersion(settings, version)
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Versión ${version.label} eliminada"))
                if (app.versions.size <= 1) {
                    closeStoreAppDetail()
                }
                refreshStore()
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("Error al eliminar: ${err.message}", isError = true))
            }
        }
    }

    fun deleteAllOldVersions() {
        val currentApps = _uiState.value.storeApps
        val totalOld = currentApps.sumOf { (it.versions.size - 1).coerceAtLeast(0) }
        if (totalOld == 0) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No hay versiones antiguas para borrar"))
            }
            return
        }

        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Limpiando versiones antiguas",
                        detail = "Eliminando $totalOld APK(s) obsoletos del servidor…"
                    )
                )
            }
            runCatching {
                storeRepository.deleteAllOldVersions(settings, currentApps)
            }.onSuccess { (deletedCount, freedBytes) ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                val freedLabel = SdkVersionUtil.formatFileSize(freedBytes)
                _events.emit(UiEvent.ShowMessage("Eliminadas $deletedCount versiones antiguas ($freedLabel liberados)"))
                refreshStore()
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                _events.emit(UiEvent.ShowMessage("Error al limpiar versiones: ${err.message}", isError = true))
            }
        }
    }

    fun onAppResumedOrPackageChanged(fromResume: Boolean = false) {
        viewModelScope.launch {
            if (activeUninstallPkg != null) {
                val stillInstalled = deviceAppManager.isPackageInstalled(activeUninstallPkg!!)
                if (!stillInstalled || fromResume) {
                    activeUninstallPkg = null
                    launchNextUninstallInQueue()
                }
            }
            val cleaned = deviceAppManager.cleanupCompletedInstalls()
            refreshTempSummary()
            refreshInstalledApps()
            _uiState.value.selectedInstalledPackage?.let { activePkg ->
                val stores = deviceAppManager.findInstalledExternalStores()
                _uiState.update { it.copy(availableExternalStores = stores) }
                loadInstalledAppPermissions(activePkg)
            }
            if (cleaned > 0) {
                _events.emit(UiEvent.ShowMessage("Instalación completada: $cleaned APK temporal eliminado"))
                refreshStore()
            }
        }
    }

    fun cleanupAllTempFilesManually() {
        viewModelScope.launch {
            val count = deviceAppManager.cleanupAllTemporaryFiles()
            refreshTempSummary()
            _events.emit(
                UiEvent.ShowMessage(
                    if (count > 0) "$count archivo(s) temporal(es) eliminados" else "No hay archivos temporales"
                )
            )
        }
    }

    suspend fun loadInstalledIcon(packageName: String): ImageBitmap? {
        return deviceAppManager.loadInstalledAppIcon(packageName)
    }

    private fun refreshTempSummary() {
        val (count, bytes) = deviceAppManager.getTempStorageSummary()
        _uiState.update { it.copy(tempFilesCount = count, tempFilesBytes = bytes) }
    }

    private fun recomputeMatches() {
        val storeList = _uiState.value.storeApps
        val installedList = rawInstalledApps

        if (installedList.isEmpty()) {
            _uiState.update { it.copy(installedApps = emptyList(), updateCandidates = emptyList()) }
            return
        }

        val storeByPackage = storeList.filter { !it.packageName.isNullOrBlank() }
            .associateBy { it.packageName!!.lowercase(Locale.ROOT) }
        val storeByNormalizedName = storeList.associateBy { normalizeName(it.name) }

        val updates = mutableListOf<UpdateCandidate>()
        val updatedInstalled = installedList.map { app ->
            val matchedStore = storeByPackage[app.packageName.lowercase(Locale.ROOT)]
                ?: storeByNormalizedName[normalizeName(app.appName)]

            if (matchedStore == null) {
                app.copy(
                    storeStatus = InstalledStoreStatus.NOT_IN_STORE,
                    matchedStoreAppName = null,
                    storeLatestVersionLabel = null
                )
            } else {
                val installedVer = app.versionName.trim()
                val latestStoreVer = matchedStore.latest.versionName?.trim().takeIf { !it.isNullOrEmpty() }
                    ?: matchedStore.latest.label.trim()

                val isSameVersion =
                    (app.versionCode > 0L && matchedStore.latest.versionCode > 0L && app.versionCode == matchedStore.latest.versionCode) ||
                        installedVer.equals(latestStoreVer, ignoreCase = true) ||
                        matchedStore.versions.any { v ->
                            val cleanLabel = com.example.model.BackupTimestampUtil.stripTrailingTimestamp(v.label)
                            (app.versionCode > 0L && v.versionCode > 0L && app.versionCode == v.versionCode) ||
                                installedVer.equals(v.versionName ?: cleanLabel, ignoreCase = true) ||
                                installedVer.equals(v.label, ignoreCase = true) ||
                                installedVer.equals(cleanLabel, ignoreCase = true)
                        }

                val status = if (isSameVersion) {
                    InstalledStoreStatus.BACKED_UP_SAME_VERSION
                } else {
                    InstalledStoreStatus.UPDATE_AVAILABLE_FOR_STORE
                }

                val enrichedApp = app.copy(
                    storeStatus = status,
                    matchedStoreAppName = matchedStore.name,
                    storeLatestVersionLabel = matchedStore.latest.label
                )

                if (status == InstalledStoreStatus.UPDATE_AVAILABLE_FOR_STORE) {
                    updates.add(UpdateCandidate(installedApp = enrichedApp, storeApp = matchedStore))
                }
                enrichedApp
            }
        }

        // Enrich storeApps minSdk/packageName if matched locally and missing on server
        val installedByPkg = updatedInstalled.associateBy { it.packageName.lowercase(Locale.ROOT) }
        val installedByName = updatedInstalled.associateBy { normalizeName(it.appName) }

        val enrichedStore = storeList.map { sApp ->
            val match = sApp.packageName?.let { installedByPkg[it.lowercase(Locale.ROOT)] }
                ?: installedByName[normalizeName(sApp.name)]
            if (match != null && (sApp.minSdk <= 0 || sApp.packageName.isNullOrBlank())) {
                sApp.copy(
                    minSdk = if (sApp.minSdk > 0) sApp.minSdk else match.minSdk,
                    packageName = sApp.packageName ?: match.packageName
                )
            } else {
                sApp
            }
        }

        _uiState.update { state ->
            val keepInstalledPkg = state.selectedInstalledPackage?.takeIf { pkg ->
                updatedInstalled.any { it.packageName == pkg }
            }
            state.copy(
                storeApps = enrichedStore,
                installedApps = updatedInstalled,
                updateCandidates = updates,
                selectedInstalledPackage = keepInstalledPkg
            )
        }
        recomputeRepoMatches()
    }

    // =====================================================================
    // Repositories (F-Droid / IzzyOnDroid / Custom) Management & Operations
    // =====================================================================

    fun setRepoSubTab(tab: RepoSubTab) {
        _uiState.update { it.copy(selectedRepoSubTab = tab) }
    }

    fun setRepoSearchQuery(query: String) {
        _uiState.update { it.copy(repoSearchQuery = query) }
    }

    fun toggleRepoSearchVisible() {
        _uiState.update { state ->
            val next = !state.isRepoSearchVisible
            state.copy(
                isRepoSearchVisible = next,
                repoSearchQuery = if (!next) "" else state.repoSearchQuery
            )
        }
    }

    fun setRepoSortMode(mode: RepoSortMode) {
        viewModelScope.launch {
            settingsRepository.setRepoSortMode(mode)
        }
    }

    fun setSelectedRepoSourceFilter(repoId: String?) {
        _uiState.update { it.copy(selectedRepoSourceId = repoId) }
    }

    fun openRepoAppDetail(app: RepoApp) {
        _uiState.update { it.copy(selectedRepoAppKey = app.key) }
    }

    fun closeRepoAppDetail() {
        _uiState.update { it.copy(selectedRepoAppKey = null) }
    }

    fun setUnattendedInstallEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setUnattendedInstallEnabled(enabled)
        }
    }

    fun addRepository(name: String, url: String, fingerprint: String = "") {
        viewModelScope.launch {
            val added = settingsRepository.addRepository(name, url, fingerprint)
            _events.emit(UiEvent.ShowMessage("Repositorio «${added.name}» añadido. Pulsa sincronizar para cargar sus apps."))
        }
    }

    fun addPresetRepository(preset: RepoConfig) {
        viewModelScope.launch {
            val added = settingsRepository.addPresetRepository(preset)
            _events.emit(UiEvent.ShowMessage("Repositorio «${added.name}» añadido. Pulsa sincronizar para cargar sus apps."))
        }
    }

    fun addGitHubRepo(rawUrl: String, customName: String = "") {
        val parsed = GitHubReposUtil.parseGitHubRepoInput(rawUrl)
        if (parsed == null) {
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        "URL de GitHub inválida. Usa https://github.com/usuario/proyecto o usuario/proyecto.",
                        isError = true
                    )
                )
            }
            return
        }
        val (owner, repo) = parsed
        val newProj = GitHubReposUtil.buildProject(owner, repo, customName = customName)

        viewModelScope.launch {
            val currentSettings = settingsRepository.getSettings()
            val updatedList = GitHubReposUtil.deduplicate(_uiState.value.gitHubRepos + newProj)
            _uiState.update { it.copy(gitHubRepos = updatedList) }
            settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, updatedList)

            val webDavSaved = runCatching {
                storeRepository.saveGitHubRepos(currentSettings, updatedList)
            }
            if (webDavSaved.isFailure) {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Proyecto guardado localmente; no se pudo sincronizar repositorio_github.json en WebDAV.",
                        isError = true
                    )
                )
            }

            // Immediately fetch releases for this project so it appears right away in Repositorios
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    fdroidRepoRepository.fetchSingleGitHubRepo(newProj) { _, _ -> }
                }
            }.onSuccess { (fetchedApps, updatedMeta) ->
                val enrichedList = GitHubReposUtil.deduplicate(
                    updatedList.map { if (it.id == updatedMeta.id) updatedMeta else it }
                )
                settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, enrichedList)
                runCatching { storeRepository.saveGitHubRepos(currentSettings, enrichedList) }

                val currentApps = _uiState.value.repoApps
                val mergedApps = (currentApps.filterNot { it.repoId == newProj.repoId } + fetchedApps)
                fdroidRepoRepository.saveCachedApps(mergedApps)
                _uiState.update {
                    it.copy(
                        gitHubRepos = enrichedList,
                        repoApps = mergedApps
                    )
                }
                recomputeRepoMatches()
                _events.emit(UiEvent.ShowMessage("Proyecto GitHub «${updatedMeta.name}» añadido y sincronizado"))
            }.onFailure { err ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "Proyecto «${newProj.name}» guardado en repositorio_github.json, pero falló al leer releases: ${err.message}",
                        isError = webDavSaved.isFailure
                    )
                )
            }
        }
    }

    fun toggleGitHubRepoEnabled(projectId: String) {
        viewModelScope.launch {
            val currentSettings = settingsRepository.getSettings()
            val updatedList = _uiState.value.gitHubRepos.map { proj ->
                if (proj.id == projectId) proj.copy(enabled = !proj.enabled) else proj
            }
            val toggledProj = updatedList.firstOrNull { it.id == projectId }
            val cached = fdroidRepoRepository.loadCachedApps(
                enabledRepos = currentSettings.repositories,
                enabledGitHubRepos = updatedList
            )
            _uiState.update { state ->
                val clearFilter = toggledProj != null && !toggledProj.enabled &&
                    state.selectedRepoSourceId == toggledProj.repoId
                state.copy(
                    gitHubRepos = updatedList,
                    repoApps = cached,
                    selectedRepoSourceId = if (clearFilter) null else state.selectedRepoSourceId
                )
            }
            settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, updatedList)
            runCatching { storeRepository.saveGitHubRepos(currentSettings, updatedList) }
            recomputeRepoMatches()
        }
    }

    fun removeGitHubRepo(projectId: String) {
        viewModelScope.launch {
            val currentSettings = settingsRepository.getSettings()
            val removed = _uiState.value.gitHubRepos.firstOrNull { it.id == projectId }
            val updatedList = _uiState.value.gitHubRepos.filterNot { it.id == projectId }
            val remainingApps = if (removed != null) {
                fdroidRepoRepository.removeRepoFromCache(
                    repoId = removed.repoId,
                    currentRepos = currentSettings.repositories,
                    enabledGitHubRepos = updatedList
                )
            } else {
                _uiState.value.repoApps
            }
            _uiState.update { state ->
                val clearDetail = removed != null && state.selectedRepoApp?.repoId == removed.repoId
                val clearFilter = removed != null && state.selectedRepoSourceId == removed.repoId
                state.copy(
                    gitHubRepos = updatedList,
                    repoApps = remainingApps,
                    selectedRepoAppKey = if (clearDetail) null else state.selectedRepoAppKey,
                    selectedRepoSourceId = if (clearFilter) null else state.selectedRepoSourceId
                )
            }
            settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, updatedList)
            runCatching { storeRepository.saveGitHubRepos(currentSettings, updatedList) }
            recomputeRepoMatches()
            _events.emit(UiEvent.ShowMessage("Repositorio GitHub eliminado"))
        }
    }

    fun updateRepository(
        repoId: String,
        name: String,
        url: String,
        fingerprint: String,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            settingsRepository.updateRepository(repoId, name, url, fingerprint, enabled)
            val updatedSettings = settingsRepository.getSettings()
            val cached = fdroidRepoRepository.loadCachedApps(
                enabledRepos = updatedSettings.repositories,
                enabledGitHubRepos = _uiState.value.gitHubRepos
            )
            _uiState.update { it.copy(repoApps = cached) }
            recomputeRepoMatches()
            _events.emit(UiEvent.ShowMessage("Repositorio actualizado"))
        }
    }

    fun toggleRepositoryEnabled(repoId: String) {
        viewModelScope.launch {
            settingsRepository.toggleRepositoryEnabled(repoId)
            val updatedSettings = settingsRepository.getSettings()
            val cached = fdroidRepoRepository.loadCachedApps(
                enabledRepos = updatedSettings.repositories,
                enabledGitHubRepos = _uiState.value.gitHubRepos
            )
            val isNowDisabled = updatedSettings.repositories.firstOrNull { it.id == repoId }?.enabled == false
            _uiState.update { state ->
                state.copy(
                    repoApps = cached,
                    selectedRepoSourceId = if (isNowDisabled && state.selectedRepoSourceId == repoId) null else state.selectedRepoSourceId
                )
            }
            recomputeRepoMatches()
        }
    }

    fun removeRepository(repoId: String) {
        viewModelScope.launch {
            settingsRepository.removeRepository(repoId)
            val updatedSettings = settingsRepository.getSettings()
            val remaining = fdroidRepoRepository.removeRepoFromCache(
                repoId = repoId,
                currentRepos = updatedSettings.repositories,
                enabledGitHubRepos = _uiState.value.gitHubRepos
            )
            _uiState.update { state ->
                val clearDetail = state.selectedRepoApp?.repoId == repoId
                state.copy(
                    repoApps = remaining,
                    selectedRepoAppKey = if (clearDetail) null else state.selectedRepoAppKey,
                    selectedRepoSourceId = if (state.selectedRepoSourceId == repoId) null else state.selectedRepoSourceId
                )
            }
            recomputeRepoMatches()
            _events.emit(UiEvent.ShowMessage("Repositorio eliminado"))
        }
    }

    fun restoreDefaultRepositories() {
        viewModelScope.launch {
            settingsRepository.restoreDefaultRepositories()
            _events.emit(UiEvent.ShowMessage("Repositorios F-Droid e IzzyOnDroid restaurados"))
        }
    }

    fun setLibreTranslateConfig(url: String, apiKey: String) {
        viewModelScope.launch {
            settingsRepository.setLibreTranslateConfig(url, apiKey)
            // Clear cached translations so the next click uses the newly configured LibreTranslate instance
            _uiState.update { it.copy(translatedRepoTexts = emptyMap()) }
            _events.emit(UiEvent.ShowMessage("Configuración de LibreTranslate guardada"))
        }
    }

    fun translateOrToggleRepoAbout(app: RepoApp) {
        val current = _uiState.value.translatedRepoTexts[app.key]
        if (current != null && (current.translatedSummary.isNotBlank() || current.translatedDescription.isNotBlank())) {
            _uiState.update { state ->
                val updated = current.copy(isShowingTranslated = !current.isShowingTranslated)
                state.copy(translatedRepoTexts = state.translatedRepoTexts + (app.key to updated))
            }
            return
        }
        if (current?.isTranslating == true) return
        if (app.summary.isBlank() && app.description.isBlank()) return

        _uiState.update { state ->
            val loading = RepoTextTranslation(isTranslating = true)
            state.copy(translatedRepoTexts = state.translatedRepoTexts + (app.key to loading))
        }

        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            libreTranslateClient.translateAboutText(
                settings = settings,
                summary = app.summary,
                description = app.description
            ).onSuccess { (sumEs, descEs) ->
                _uiState.update { state ->
                    val done = RepoTextTranslation(
                        translatedSummary = sumEs,
                        translatedDescription = descEs,
                        isShowingTranslated = true,
                        isTranslating = false,
                        errorMessage = null
                    )
                    state.copy(translatedRepoTexts = state.translatedRepoTexts + (app.key to done))
                }
            }.onFailure { err ->
                val msg = err.message ?: "Error al conectar con LibreTranslate"
                _uiState.update { state ->
                    val failed = RepoTextTranslation(
                        isShowingTranslated = false,
                        isTranslating = false,
                        errorMessage = msg
                    )
                    state.copy(translatedRepoTexts = state.translatedRepoTexts + (app.key to failed))
                }
                _events.emit(UiEvent.ShowMessage("No se pudo traducir: $msg", isError = true))
            }
        }
    }

    fun navigateRepoAppByOffset(offset: Int) {
        val state = _uiState.value
        val currentKey = state.selectedRepoAppKey ?: return
        val visible = state.visibleRepoAppsForCurrentTab
        val idx = visible.indexOfFirst { it.key == currentKey }
        if (idx < 0) return
        val targetIdx = idx + offset
        if (targetIdx in visible.indices) {
            _uiState.update { it.copy(selectedRepoAppKey = visible[targetIdx].key) }
        }
    }

    fun syncRepositories() {
        if (_uiState.value.isSyncingRepos) return
        val targetSourceId = _uiState.value.selectedRepoSourceId
        viewModelScope.launch {
            val enabledRepos = settingsRepository.getSettings().repositories.filter { it.enabled }
            val enabledGitHub = _uiState.value.gitHubRepos.filter { it.enabled }
            val hasMatchingSource = when (targetSourceId) {
                null -> enabledRepos.isNotEmpty() || enabledGitHub.isNotEmpty()
                GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> enabledGitHub.isNotEmpty()
                else -> enabledRepos.any { it.id == targetSourceId } ||
                    enabledGitHub.any { it.repoId == targetSourceId }
            }
            if (!hasMatchingSource) {
                val msg = when (targetSourceId) {
                    null -> "No hay repositorios activos. Añade o activa uno en Ajustes → Repositorios."
                    GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> "No hay proyectos de GitHub activos para actualizar."
                    else -> "El repositorio filtrado no está activo."
                }
                _events.emit(UiEvent.ShowMessage(msg, isError = true))
                return@launch
            }
            RepoSyncCoordinator.startSyncService(getApplication(), targetSourceId = targetSourceId)
        }
    }

    fun cancelRepoSync() {
        RepoSyncCoordinator.cancelSync(getApplication())
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            UpdateNotificationManager.ACTION_OPEN_STORE_TAB -> {
                viewModelScope.launch {
                    _events.emit(UiEvent.NavigateToMainTab(tabIndex = 1))
                }
            }
            UpdateNotificationManager.ACTION_OPEN_UPDATES_TAB -> {
                _uiState.update { it.copy(selectedRepoSubTab = RepoSubTab.UPDATES) }
                viewModelScope.launch {
                    _events.emit(UiEvent.NavigateToMainTab(tabIndex = 0, repoSubTab = RepoSubTab.UPDATES))
                }
            }
            UpdateNotificationManager.ACTION_INSTALL_DOWNLOADED_UPDATE -> {
                val pkg = intent.getStringExtra(UpdateNotificationManager.EXTRA_PACKAGE_NAME) ?: return
                val versionCode = intent.getLongExtra(UpdateNotificationManager.EXTRA_VERSION_CODE, -1L)
                _uiState.update { it.copy(selectedRepoSubTab = RepoSubTab.UPDATES) }
                viewModelScope.launch {
                    _events.emit(UiEvent.NavigateToMainTab(tabIndex = 0, repoSubTab = RepoSubTab.UPDATES))
                    installDownloadedUpdateFromNotification(pkg, versionCode)
                }
            }
        }
    }

    suspend fun installDownloadedUpdateFromNotification(packageName: String, versionCode: Long) {
        val pkgLower = packageName.lowercase(Locale.ROOT)
        val itemState = _uiState.value.repoUpdateItemStates[pkgLower]
        val cachedRecord = itemState?.pendingRecord?.takeIf {
            deviceAppManager.isPendingRecordValid(it)
        } ?: deviceAppManager.findDownloadedApkRecord(packageName, versionCode)

        if (cachedRecord != null) {
            val candidate = _uiState.value.repoUpdates.firstOrNull {
                it.repoApp.packageName.equals(packageName, ignoreCase = true)
            }
            val appName = candidate?.repoApp?.name ?: cachedRecord.appName
            val versionName = candidate?.repoApp?.latest?.versionName ?: itemState?.versionName.orEmpty()
            val resolvedCode = candidate?.repoApp?.latest?.versionCode ?: cachedRecord.versionCode
            launchInstallForDownloadedRecord(
                packageName = packageName,
                appName = appName,
                versionName = versionName,
                versionCode = resolvedCode,
                record = cachedRecord
            )
            return
        }

        val candidate = _uiState.value.repoUpdates.firstOrNull {
            it.repoApp.packageName.equals(packageName, ignoreCase = true)
        }
        if (candidate != null) {
            if (!candidate.isSignatureCompatible) {
                _events.emit(UiEvent.ShowMessage(candidate.incompatibilityReason.ifBlank { "Firma incompatible con el repositorio de origen" }, isError = true))
                return
            }
            installRepoVersion(candidate.repoApp, candidate.repoApp.latest)
        } else {
            _events.emit(
                UiEvent.ShowMessage(
                    "No se encontró el APK descargado de $packageName en el dispositivo.",
                    isError = true
                )
            )
        }
    }

    fun installRepoVersion(
        app: RepoApp,
        version: RepoAppVersion,
        selectedAsset: RepoApkAsset? = null,
        allowSignatureOverride: Boolean = false
    ) {
        val effectiveVersion = selectedAsset?.let { version.withSelectedAsset(it) } ?: version
        val installedMatch = findInstalledMatchForRepo(app)
        if (!allowSignatureOverride && installedMatch != null) {
            val originId = installedMatch.installedOriginRepoId
            val originName = installedMatch.installedOriginRepoName
            val (compatible, reason) = RepoSignatureUtil.checkSignatureCompatibility(
                installed = installedMatch,
                candidateApp = app,
                candidateVersion = effectiveVersion,
                resolvedOriginId = originId,
                resolvedOriginName = originName
            )
            if (!compatible) {
                viewModelScope.launch {
                    _events.emit(UiEvent.ShowMessage(reason.ifBlank { "Firma incompatible con ${app.repoName}" }, isError = true))
                }
                return
            }
        }

        val pkgLower = app.packageName.lowercase(Locale.ROOT)
        val existingJob = activeUpdateDownloadJobs[pkgLower]
        if (existingJob?.isActive == true) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("${app.name} ya se está descargando"))
            }
            return
        }

        val job = viewModelScope.launch {
            val skipCachedReuse = selectedAsset != null || allowSignatureOverride
            val existingStateRecord = if (skipCachedReuse) {
                null
            } else {
                _uiState.value.repoUpdateItemStates[pkgLower]
                    ?.takeIf { it.versionCode == effectiveVersion.versionCode && it.pendingRecord != null }
                    ?.pendingRecord
                    ?.takeIf { deviceAppManager.isPendingRecordValid(it) }
            }

            val cachedRecord = if (skipCachedReuse) {
                null
            } else {
                existingStateRecord
                    ?: deviceAppManager.findDownloadedApkRecord(app.packageName, effectiveVersion.versionCode)
            }

            if (cachedRecord != null) {
                val resolvedPkg = cachedRecord.packageName.ifBlank { app.packageName }
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = resolvedPkg,
                        appName = app.name,
                        versionName = effectiveVersion.versionName,
                        versionCode = effectiveVersion.versionCode,
                        status = RepoUpdateDownloadStatus.DOWNLOADED,
                        bytesDownloaded = effectiveVersion.sizeBytes,
                        totalBytes = effectiveVersion.sizeBytes,
                        pendingRecord = cachedRecord,
                        errorMessage = null
                    )
                )
                launchInstallForDownloadedRecord(
                    packageName = resolvedPkg,
                    appName = app.name,
                    versionName = effectiveVersion.versionName,
                    versionCode = effectiveVersion.versionCode,
                    record = cachedRecord,
                    isSequentialBatch = false
                )
                return@launch
            }

            val showSingleBanner = _uiState.value.selectedRepoAppKey == app.key ||
                !_uiState.value.repoBatchUpdateState.isRunning

            upsertRepoUpdateItemState(
                RepoUpdateItemState(
                    packageName = app.packageName,
                    appName = app.name,
                    versionName = effectiveVersion.versionName,
                    versionCode = effectiveVersion.versionCode,
                    status = RepoUpdateDownloadStatus.DOWNLOADING,
                    bytesDownloaded = 0L,
                    totalBytes = effectiveVersion.sizeBytes,
                    pendingRecord = null,
                    errorMessage = null
                )
            )

            if (showSingleBanner) {
                _uiState.update {
                    it.copy(
                        transferProgress = TransferProgress(
                            isActive = true,
                            title = "Descargando de ${app.repoName}",
                            detail = "${app.name} v${effectiveVersion.versionName}",
                            bytesTransferred = 0L,
                            totalBytes = effectiveVersion.sizeBytes,
                            isCancellable = true
                        )
                    )
                }
            }

            val result = downloadRepoApkWithNotifications(
                app = app,
                version = effectiveVersion,
                updateDetailTransferBanner = showSingleBanner,
                allowSignatureOverride = allowSignatureOverride
            )

            if (showSingleBanner) {
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
            }

            result.onSuccess { pendingRecord ->
                val resolvedPkg = pendingRecord.packageName.ifBlank { app.packageName }
                launchInstallForDownloadedRecord(
                    packageName = resolvedPkg,
                    appName = app.name,
                    versionName = effectiveVersion.versionName,
                    versionCode = effectiveVersion.versionCode,
                    record = pendingRecord,
                    isSequentialBatch = false
                )
                viewModelScope.launch { refreshTempSummary() }
            }.onFailure { err ->
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Descarga cancelada"))
                } else {
                    _events.emit(UiEvent.ShowMessage("Error al descargar APK: ${err.message}", isError = true))
                }
            }
        }
        activeUpdateDownloadJobs[pkgLower] = job
        activeTransferJob = job
        job.invokeOnCompletion {
            activeUpdateDownloadJobs.remove(pkgLower, job)
        }
    }

    fun downloadRepoVersionToUserDownloads(app: RepoApp, version: RepoAppVersion) {
        val pkgLower = app.packageName.lowercase(Locale.ROOT)
        if (activeUpdateDownloadJobs[pkgLower]?.isActive == true) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("${app.name} ya se está descargando"))
            }
            return
        }

        val job = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    transferProgress = TransferProgress(
                        isActive = true,
                        title = "Descargando a Descargas",
                        detail = "${app.name} v${version.versionName}",
                        bytesTransferred = 0L,
                        totalBytes = version.sizeBytes,
                        isCancellable = true
                    )
                )
            }
            runCatching {
                val cachedRecord = deviceAppManager.findDownloadedApkRecord(
                    app.packageName,
                    version.versionCode
                )
                val record = cachedRecord ?: deviceAppManager.downloadHttpApkToDownloads(
                    httpClient = fdroidRepoRepository.publicHttpClient,
                    appName = app.name,
                    packageName = app.packageName,
                    versionName = version.versionName,
                    versionCode = version.versionCode,
                    apkUrl = version.apkUrl,
                    expectedSize = version.sizeBytes,
                    apkFileName = version.apkName,
                    onProgress = { down, total ->
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = down,
                                    totalBytes = if (total > 0L) total else version.sizeBytes
                                )
                            )
                        }
                    }
                )
                deviceAppManager.saveApkRecordToUserDownloads(record)
            }.onSuccess { savedPath ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                _events.emit(UiEvent.ShowMessage("APK guardado en $savedPath"))
                viewModelScope.launch { refreshTempSummary() }
            }.onFailure { err ->
                _uiState.update { it.copy(transferProgress = TransferProgress()) }
                if (err is CancellationException) {
                    _events.emit(UiEvent.ShowMessage("Descarga cancelada"))
                } else {
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Error al descargar APK: ${err.message}",
                            isError = true
                        )
                    )
                }
            }
        }
        activeUpdateDownloadJobs[pkgLower] = job
        activeTransferJob = job
        job.invokeOnCompletion {
            activeUpdateDownloadJobs.remove(pkgLower, job)
        }
    }

    fun openInstalledRepoApp(packageName: String) {
        if (!deviceAppManager.launchInstalledApp(packageName)) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Esta aplicación no tiene una actividad principal para abrirse"))
            }
        }
    }

    fun uninstallRepoApp(packageName: String) {
        runCatching {
            deviceAppManager.launchUninstall(packageName)
        }
    }

    fun startUpdateAllRepos() {
        val allUpdates = _uiState.value.repoUpdates
        if (allUpdates.isEmpty() || _uiState.value.repoBatchUpdateState.isRunning) return
        val updates = allUpdates.filter { it.isSignatureCompatible }
        if (updates.isEmpty()) {
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Ninguna actualización pendiente es compatible con la firma instalada en el dispositivo.",
                        isError = true
                    )
                )
            }
            return
        }

        batchDownloadJob?.cancel()
        pendingSequentialInstallQueue.clear()
        awaitingSessionPackage = null
        awaitingSessionId = null
        awaitingSequentialViewPackage = null
        awaitingSequentialViewToken++

        batchDownloadJob = viewModelScope.launch {
            // 1. Inspect already-downloaded APKs first to avoid duplicate downloads
            val initialStates = LinkedHashMap<String, RepoUpdateItemState>(_uiState.value.repoUpdateItemStates)
            val needsDownload = mutableListOf<RepoUpdateCandidate>()
            var alreadyReadyCount = 0

            for (cand in updates) {
                val app = cand.repoApp
                val version = app.latest
                val pkgLower = app.packageName.lowercase(Locale.ROOT)
                val activeRunning = activeUpdateDownloadJobs[pkgLower]?.isActive == true

                val cached = initialStates[pkgLower]
                    ?.takeIf { it.versionCode == version.versionCode && it.pendingRecord != null }
                    ?.pendingRecord
                    ?.takeIf { deviceAppManager.isPendingRecordValid(it) }
                    ?: deviceAppManager.findDownloadedApkRecord(app.packageName, version.versionCode)

                if (cached != null) {
                    alreadyReadyCount++
                    initialStates[pkgLower] = RepoUpdateItemState(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode,
                        status = RepoUpdateDownloadStatus.DOWNLOADED,
                        bytesDownloaded = version.sizeBytes,
                        totalBytes = version.sizeBytes,
                        pendingRecord = cached,
                        errorMessage = null
                    )
                    updateNotificationManager.showDownloadCompleteReadyToInstall(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode
                    )
                } else {
                    needsDownload.add(cand)
                    if (!activeRunning) {
                        initialStates[pkgLower] = RepoUpdateItemState(
                            packageName = app.packageName,
                            appName = app.name,
                            versionName = version.versionName,
                            versionCode = version.versionCode,
                            status = RepoUpdateDownloadStatus.PENDING,
                            bytesDownloaded = 0L,
                            totalBytes = version.sizeBytes,
                            pendingRecord = null,
                            errorMessage = null
                        )
                    }
                }
            }

            _uiState.update { state ->
                state.copy(
                    repoUpdateItemStates = initialStates,
                    repoBatchUpdateState = RepoBatchUpdateState(
                        isRunning = true,
                        phase = if (needsDownload.isEmpty()) RepoBatchPhase.IDLE else RepoBatchPhase.DOWNLOADING,
                        totalCount = updates.size,
                        downloadedCount = alreadyReadyCount,
                        completedCount = 0,
                        errorCount = 0,
                        currentAppName = updates.first().repoApp.name,
                        currentPackageName = updates.first().repoApp.packageName
                    )
                )
            }

            if (needsDownload.isEmpty()) {
                _uiState.update { it.copy(repoBatchUpdateState = RepoBatchUpdateState()) }
                _events.emit(
                    UiEvent.ShowMessage(
                        "Descarga completada: $alreadyReadyCount APK(s) listos para instalar"
                    )
                )
                return@launch
            }

            // 2. Download all pending APKs concurrently (bounded) with independent per-app notifications
            coroutineScope {
                val downloadTasks = needsDownload.map { cand ->
                    val app = cand.repoApp
                    val version = app.latest
                    val pkgLower = app.packageName.lowercase(Locale.ROOT)
                    async {
                        val inFlightJob = activeUpdateDownloadJobs[pkgLower]
                        if (inFlightJob != null && inFlightJob.isActive) {
                            // Do not start a duplicate download; wait for the active one to complete
                            inFlightJob.join()
                            return@async
                        }

                        downloadSemaphore.withPermit {
                            val singleJob = launch {
                                updateBatchCurrentApp(app.name, app.packageName)
                                val res = downloadRepoApkWithNotifications(
                                    app = app,
                                    version = version,
                                    updateDetailTransferBanner = false
                                )
                                res.onSuccess {
                                    refreshTempSummary()
                                    recomputeBatchDownloadCounters()
                                }.onFailure { err ->
                                    if (err !is CancellationException) {
                                        recomputeBatchDownloadCounters()
                                    }
                                }
                            }
                            activeUpdateDownloadJobs[pkgLower] = singleJob
                            singleJob.invokeOnCompletion {
                                activeUpdateDownloadJobs.remove(pkgLower, singleJob)
                            }
                            singleJob.join()
                        }
                    }
                }
                downloadTasks.awaitAll()
            }

            if (!_uiState.value.repoBatchUpdateState.isRunning) return@launch
            recomputeBatchDownloadCounters()
            val finalStates = _uiState.value.repoUpdateItemStates
            val readyCount = updates.count { cand ->
                val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
                finalStates[pkgLower]?.status == RepoUpdateDownloadStatus.DOWNLOADED
            }
            val failedCount = updates.count { cand ->
                val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
                finalStates[pkgLower]?.status == RepoUpdateDownloadStatus.ERROR
            }
            _uiState.update { it.copy(repoBatchUpdateState = RepoBatchUpdateState()) }
            val summaryMsg = when {
                readyCount > 0 && failedCount > 0 ->
                    "Descarga completada: $readyCount listo(s), $failedCount con error omitida(s)"
                readyCount > 0 ->
                    "Descarga completada: $readyCount APK(s) listos para instalar"
                else ->
                    "No se pudo descargar ninguna actualización"
            }
            _events.emit(
                UiEvent.ShowMessage(
                    summaryMsg,
                    isError = readyCount == 0 && failedCount > 0
                )
            )
        }
    }

    fun startSequentialInstallDownloaded() {
        val currentState = _uiState.value
        if (currentState.repoBatchUpdateState.isRunning) return
        val downloadedCandidates = currentState.repoUpdates.filter { cand ->
            if (!cand.isSignatureCompatible) return@filter false
            val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
            val item = currentState.repoUpdateItemStates[pkgLower]
            item?.status == RepoUpdateDownloadStatus.DOWNLOADED &&
                item.pendingRecord != null &&
                deviceAppManager.isPendingRecordValid(item.pendingRecord)
        }
        if (downloadedCandidates.isEmpty()) return

        pendingSequentialInstallQueue.clear()
        awaitingSessionPackage = null
        awaitingSessionId = null
        awaitingSequentialViewPackage = null
        awaitingSequentialViewToken++
        _uiState.update {
            it.copy(
                repoBatchUpdateState = RepoBatchUpdateState(
                    isRunning = true,
                    phase = RepoBatchPhase.INSTALLING,
                    totalCount = downloadedCandidates.size,
                    downloadedCount = downloadedCandidates.size,
                    completedCount = 0,
                    errorCount = 0,
                    currentAppName = downloadedCandidates.first().repoApp.name,
                    currentPackageName = downloadedCandidates.first().repoApp.packageName
                )
            )
        }
        startSequentialInstallQueue(downloadedCandidates)
    }

    private fun startSequentialInstallQueue(updates: List<RepoUpdateCandidate>) {
        val statesSnapshot = _uiState.value.repoUpdateItemStates
        pendingSequentialInstallQueue.clear()
        for (cand in updates) {
            val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
            val item = statesSnapshot[pkgLower]
            if (item != null &&
                item.status == RepoUpdateDownloadStatus.DOWNLOADED &&
                item.pendingRecord != null &&
                deviceAppManager.isPendingRecordValid(item.pendingRecord)
            ) {
                pendingSequentialInstallQueue.addLast(item)
            }
        }

        if (pendingSequentialInstallQueue.isEmpty()) {
            awaitingSessionPackage = null
            awaitingSessionId = null
            awaitingSequentialViewPackage = null
            _uiState.update { it.copy(repoBatchUpdateState = RepoBatchUpdateState()) }
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        "No se pudo preparar ninguna actualización para instalar",
                        isError = true
                    )
                )
            }
            return
        }

        val downloadErrorCount = updates.count { cand ->
            statesSnapshot[cand.repoApp.packageName.lowercase(Locale.ROOT)]?.status ==
                RepoUpdateDownloadStatus.ERROR
        }
        val readyCount = pendingSequentialInstallQueue.size
        _uiState.update { state ->
            state.copy(
                repoBatchUpdateState = state.repoBatchUpdateState.copy(
                    isRunning = true,
                    phase = RepoBatchPhase.INSTALLING,
                    totalCount = readyCount,
                    downloadedCount = readyCount,
                    completedCount = 0,
                    errorCount = downloadErrorCount
                )
            )
        }
        processNextSequentialInstall()
    }

    private fun processNextSequentialInstall() {
        val batch = _uiState.value.repoBatchUpdateState
        if (!batch.isRunning || batch.phase != RepoBatchPhase.INSTALLING) return

        while (pendingSequentialInstallQueue.isNotEmpty()) {
            val next = pendingSequentialInstallQueue.removeFirst()
            val pkgLower = next.packageName.lowercase(Locale.ROOT)
            val latestItem = _uiState.value.repoUpdateItemStates[pkgLower] ?: next
            val record = latestItem.pendingRecord
            if (record == null || !deviceAppManager.isPendingRecordValid(record)) {
                upsertRepoUpdateItemState(
                    latestItem.copy(
                        status = RepoUpdateDownloadStatus.ERROR,
                        errorMessage = "Archivo APK no disponible"
                    )
                )
                _uiState.update { state ->
                    state.copy(
                        repoBatchUpdateState = state.repoBatchUpdateState.copy(
                            completedCount = state.repoBatchUpdateState.completedCount + 1,
                            errorCount = state.repoBatchUpdateState.errorCount + 1
                        )
                    )
                }
                continue
            }

            val installedPkg = rawInstalledApps.firstOrNull {
                it.packageName.equals(next.packageName, ignoreCase = true)
            }
            val matchingCand = _uiState.value.repoUpdates.firstOrNull {
                it.repoApp.packageName.equals(next.packageName, ignoreCase = true)
            }
            val alreadyUpToDate = if (installedPkg != null) {
                if (matchingCand != null) {
                    !RepoVersionCompareUtil.isVersionNewer(
                        candidate = matchingCand.repoApp.latest,
                        installed = installedPkg,
                        isGitHubSource = matchingCand.repoApp.isGitHubSource
                    )
                } else {
                    next.versionCode > 0L && installedPkg.versionCode >= next.versionCode
                }
            } else {
                false
            }
            if (alreadyUpToDate) {
                _uiState.update { state ->
                    state.copy(
                        repoBatchUpdateState = state.repoBatchUpdateState.copy(
                            completedCount = state.repoBatchUpdateState.completedCount + 1
                        )
                    )
                }
                continue
            }

            _uiState.update { state ->
                state.copy(
                    repoBatchUpdateState = state.repoBatchUpdateState.copy(
                        currentAppName = next.appName,
                        currentPackageName = next.packageName
                    )
                )
            }
            upsertRepoUpdateItemState(
                latestItem.copy(
                    status = RepoUpdateDownloadStatus.INSTALLING,
                    errorMessage = null
                )
            )

            if (!deviceAppManager.canRequestPackageInstalls()) {
                _uiState.update { it.copy(pendingInstallNeedsPermission = record) }
                viewModelScope.launch { _events.emit(UiEvent.OpenUnknownSourcesSettings) }
                return
            }

            val unattended = _uiState.value.settings.unattendedInstallEnabled
            if (!unattended) {
                val token = ++awaitingSequentialViewToken
                awaitingSequentialViewPackage = record.packageName
                awaitingSequentialViewAppName = next.appName
                awaitingSequentialViewBeforeCode = installedPkg?.versionCode ?: -1L
                awaitingSequentialViewTargetCode = next.versionCode
                viewModelScope.launch {
                    val intentRes = runCatching {
                        deviceAppManager.buildApkInstallerIntent(record)
                    }
                    intentRes.onSuccess { installIntent ->
                        if (_events.subscriptionCount.value > 0) {
                            _events.emit(
                                UiEvent.LaunchSequentialApkInstallerIntent(
                                    intent = installIntent,
                                    packageName = record.packageName,
                                    token = token
                                )
                            )
                        } else {
                            // Headless fallback (e.g., direct ViewModel unit test without MainActivity collector)
                            runCatching {
                                getApplication<Application>().startActivity(installIntent)
                            }.onFailure { err ->
                                onSequentialViewInstallLaunchFailed(token, record.packageName, err.message)
                            }
                        }
                    }.onFailure { err ->
                        onSequentialViewInstallLaunchFailed(token, record.packageName, err.message)
                    }
                }
                return
            }

            awaitingSessionPackage = record.packageName
            awaitingSessionId = null
            viewModelScope.launch {
                runCatching {
                    deviceAppManager.installViaPackageInstallerSession(record, unattended = true)
                }.onSuccess { sessionId ->
                    awaitingSessionId = sessionId
                    activeInstallSessionIds.add(sessionId)
                }.onFailure { err ->
                    awaitingSessionPackage = null
                    awaitingSessionId = null
                    upsertRepoUpdateItemState(
                        latestItem.copy(
                            status = RepoUpdateDownloadStatus.ERROR,
                            errorMessage = err.message ?: "Error al iniciar instalación"
                        )
                    )
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Error al actualizar ${next.appName}: ${err.message} (saltando al siguiente)",
                            isError = true
                        )
                    )
                    incrementSequentialErrorAndAdvance()
                }
            }
            return
        }

        val finalErrors = _uiState.value.repoBatchUpdateState.errorCount
        awaitingSessionPackage = null
        awaitingSessionId = null
        awaitingSequentialViewPackage = null
        _uiState.update { it.copy(repoBatchUpdateState = RepoBatchUpdateState()) }
        refreshInstalledApps()
        viewModelScope.launch {
            val doneMsg = if (finalErrors > 0) {
                "Actualizaciones finalizadas ($finalErrors con error omitida(s))"
            } else {
                "Actualizaciones secuenciales finalizadas"
            }
            _events.emit(UiEvent.ShowMessage(doneMsg))
        }
    }

    fun cancelRepoBatchUpdate() {
        batchDownloadJob?.cancel()
        batchDownloadJob = null
        pendingSequentialInstallQueue.clear()
        awaitingSessionPackage = null
        awaitingSessionId = null
        awaitingSequentialViewPackage = null
        awaitingSequentialViewToken++
        activeUpdateDownloadJobs.values.forEach { it.cancel() }
        activeUpdateDownloadJobs.clear()
        activeTransferJob?.cancel()
        activeTransferJob = null

        _uiState.update { state ->
            val resetItems = state.repoUpdateItemStates.mapValues { (_, item) ->
                if (item.status == RepoUpdateDownloadStatus.DOWNLOADING ||
                    item.status == RepoUpdateDownloadStatus.INSTALLING
                ) {
                    val hasValidFile = item.pendingRecord != null && deviceAppManager.isPendingRecordValid(item.pendingRecord)
                    item.copy(
                        status = if (hasValidFile) RepoUpdateDownloadStatus.DOWNLOADED else RepoUpdateDownloadStatus.PENDING,
                        bytesDownloaded = if (hasValidFile) item.totalBytes else 0L,
                        errorMessage = null
                    )
                } else {
                    item
                }
            }
            state.copy(
                transferProgress = TransferProgress(),
                repoBatchUpdateState = RepoBatchUpdateState(),
                repoUpdateItemStates = resetItems
            )
        }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Actualización en cola cancelada"))
        }
    }

    private suspend fun downloadRepoApkWithNotifications(
        app: RepoApp,
        version: RepoAppVersion,
        updateDetailTransferBanner: Boolean,
        allowSignatureOverride: Boolean = false
    ): Result<PendingInstallRecord> {
        val pkgLower = app.packageName.lowercase(Locale.ROOT)
        var lastNotifTimeMs = 0L
        var lastNotifPercent = -1

        upsertRepoUpdateItemState(
            RepoUpdateItemState(
                packageName = app.packageName,
                appName = app.name,
                versionName = version.versionName,
                versionCode = version.versionCode,
                status = RepoUpdateDownloadStatus.DOWNLOADING,
                bytesDownloaded = 0L,
                totalBytes = version.sizeBytes,
                pendingRecord = null,
                errorMessage = null
            )
        )
        updateNotificationManager.showDownloadProgress(
            packageName = app.packageName,
            appName = app.name,
            versionName = version.versionName,
            downloadedBytes = 0L,
            totalBytes = version.sizeBytes
        )

        val downloadResult = runCatching {
            deviceAppManager.downloadHttpApkToDownloads(
                httpClient = fdroidRepoRepository.publicHttpClient,
                appName = app.name,
                packageName = app.packageName,
                versionName = version.versionName,
                versionCode = version.versionCode,
                apkUrl = version.apkUrl,
                expectedSize = version.sizeBytes,
                apkFileName = version.apkName,
                onProgress = { down, total ->
                    val resolvedTotal = if (total > 0L) total else version.sizeBytes
                    updateRepoItemState(pkgLower) { current ->
                        current.copy(
                            status = RepoUpdateDownloadStatus.DOWNLOADING,
                            bytesDownloaded = down,
                            totalBytes = resolvedTotal,
                            errorMessage = null
                        )
                    }
                    if (updateDetailTransferBanner) {
                        _uiState.update {
                            it.copy(
                                transferProgress = it.transferProgress.copy(
                                    bytesTransferred = down,
                                    totalBytes = resolvedTotal
                                )
                            )
                        }
                    }
                    val pct = if (resolvedTotal > 0L) {
                        ((down * 100L) / resolvedTotal).toInt().coerceIn(0, 100)
                    } else 0
                    val now = System.currentTimeMillis()
                    if (pct != lastNotifPercent && (now - lastNotifTimeMs >= 250L || pct == 100)) {
                        lastNotifPercent = pct
                        lastNotifTimeMs = now
                        updateNotificationManager.showDownloadProgress(
                            packageName = app.packageName,
                            appName = app.name,
                            versionName = version.versionName,
                            downloadedBytes = down,
                            totalBytes = resolvedTotal
                        )
                    }
                }
            )
        }

        val record = downloadResult.getOrElse { err ->
            if (err is CancellationException) {
                updateNotificationManager.cancelPackageNotification(app.packageName)
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode,
                        status = RepoUpdateDownloadStatus.PENDING,
                        bytesDownloaded = 0L,
                        totalBytes = version.sizeBytes,
                        pendingRecord = null,
                        errorMessage = null
                    )
                )
            } else {
                val errMsg = err.message ?: "Error de descarga"
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode,
                        status = RepoUpdateDownloadStatus.ERROR,
                        bytesDownloaded = 0L,
                        totalBytes = version.sizeBytes,
                        pendingRecord = null,
                        errorMessage = errMsg
                    )
                )
                updateNotificationManager.showDownloadError(
                    packageName = app.packageName,
                    appName = app.name,
                    errorMessage = errMsg
                )
            }
            return Result.failure(err)
        }

        val needsApkInspection = app.isGitHubSource ||
            app.packageName.isBlank() ||
            version.signerSha256.isBlank()
        val (apkRealPkg, apkRealSigner) = if (needsApkInspection) {
            deviceAppManager.extractApkPackageAndSigner(
                fileUriString = record.fileUriString,
                filePath = record.filePath
            )
        } else {
            "" to ""
        }
        val resolvedPkg = apkRealPkg.ifBlank { app.packageName }
        val resolvedPkgLower = resolvedPkg.lowercase(Locale.ROOT)
        val resolvedSigner = apkRealSigner.ifBlank { version.signerSha256 }.trim().lowercase(Locale.ROOT)

        val pkgChanged = !resolvedPkg.equals(record.packageName, ignoreCase = true)
        val finalRecord = if (pkgChanged) {
            record.copy(packageName = resolvedPkg)
        } else {
            record
        }

        // Check signature compatibility against installed app if discovered from downloaded APK
        val installedTarget = rawInstalledApps.firstOrNull {
            it.packageName.equals(resolvedPkg, ignoreCase = true)
        }
        val isSignatureMismatch = installedTarget != null &&
            installedTarget.signerSha256.isNotBlank() &&
            resolvedSigner.isNotBlank() &&
            !installedTarget.signerSha256.equals(resolvedSigner, ignoreCase = true)

        if (isSignatureMismatch && !allowSignatureOverride) {
            val originLabel = installedTarget?.installedOriginRepoName.orEmpty().ifBlank { "otra firma" }
            val mismatchMsg = "Firma incompatible ($originLabel): el APK de ${app.repoName} tiene otra firma y no puede actualizar."
            syncCachedDownloadsJob?.cancel()
            upsertRepoUpdateItemState(
                RepoUpdateItemState(
                    packageName = resolvedPkg,
                    appName = app.name,
                    versionName = version.versionName,
                    versionCode = version.versionCode,
                    status = RepoUpdateDownloadStatus.ERROR,
                    bytesDownloaded = version.sizeBytes.coerceAtLeast(1L),
                    totalBytes = version.sizeBytes.coerceAtLeast(1L),
                    pendingRecord = finalRecord,
                    errorMessage = mismatchMsg
                )
            )
            updateNotificationManager.showDownloadError(
                packageName = resolvedPkg,
                appName = app.name,
                errorMessage = mismatchMsg
            )
            return Result.failure(IllegalStateException(mismatchMsg))
        }

        // Persist origin/fingerprint/WebDAV metadata in background so the installer launches immediately
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (pkgChanged) {
                settingsRepository.removePendingInstalls(listOf(record))
                settingsRepository.addPendingInstall(finalRecord)
            }
            if (app.isGitHubSource && (apkRealPkg.isNotBlank() || resolvedSigner.isNotBlank())) {
                updateGitHubProjectApkFingerprint(
                    repoId = app.repoId,
                    realPackageName = resolvedPkg,
                    realSignerSha256 = resolvedSigner
                )
            }
            if (!isSignatureMismatch) {
                settingsRepository.saveInstalledAppOrigin(
                    packageName = resolvedPkg,
                    repoId = app.repoId,
                    repoName = app.repoName,
                    signerSha256 = resolvedSigner
                )
                refreshOriginHintsInState()
            }
        }

        // Cancel background recompute cache sync before committing authoritative DOWNLOADED state
        syncCachedDownloadsJob?.cancel()
        if (pkgLower != resolvedPkgLower) {
            updateNotificationManager.cancelPackageNotification(app.packageName)
            _uiState.update { state ->
                state.copy(repoUpdateItemStates = state.repoUpdateItemStates - pkgLower)
            }
        }

        val finalSize = version.sizeBytes.coerceAtLeast(1L)
        upsertRepoUpdateItemState(
            RepoUpdateItemState(
                packageName = resolvedPkg,
                appName = app.name,
                versionName = version.versionName,
                versionCode = version.versionCode,
                status = RepoUpdateDownloadStatus.DOWNLOADED,
                bytesDownloaded = finalSize,
                totalBytes = finalSize,
                pendingRecord = finalRecord,
                errorMessage = null
            )
        )
        updateNotificationManager.showDownloadCompleteReadyToInstall(
            packageName = resolvedPkg,
            appName = app.name,
            versionName = version.versionName,
            versionCode = version.versionCode
        )
        return Result.success(finalRecord)
    }

    private suspend fun launchInstallForDownloadedRecord(
        packageName: String,
        appName: String,
        versionName: String,
        versionCode: Long,
        record: PendingInstallRecord,
        isSequentialBatch: Boolean = false
    ) {
        if (!deviceAppManager.canRequestPackageInstalls()) {
            _uiState.update { it.copy(pendingInstallNeedsPermission = record) }
            _events.emit(UiEvent.OpenUnknownSourcesSettings)
            return
        }

        val unattended = _uiState.value.settings.unattendedInstallEnabled
        if (!unattended && !isSequentialBatch) {
            val viewIntentResult = runCatching {
                deviceAppManager.launchApkInstaller(record)
            }
            if (viewIntentResult.isSuccess) {
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = packageName,
                        appName = appName,
                        versionName = versionName,
                        versionCode = versionCode,
                        status = RepoUpdateDownloadStatus.DOWNLOADED,
                        bytesDownloaded = 1L,
                        totalBytes = 1L,
                        pendingRecord = record,
                        errorMessage = null
                    )
                )
                return
            }
        }

        upsertRepoUpdateItemState(
            RepoUpdateItemState(
                packageName = packageName,
                appName = appName,
                versionName = versionName,
                versionCode = versionCode,
                status = RepoUpdateDownloadStatus.INSTALLING,
                bytesDownloaded = 1L,
                totalBytes = 1L,
                pendingRecord = record,
                errorMessage = null
            )
        )

        runCatching {
            awaitingSessionPackage = packageName
            deviceAppManager.installViaPackageInstallerSession(record, unattended = unattended)
        }.onSuccess { sessionId ->
            activeInstallSessionIds.add(sessionId)
        }.onFailure { sessionErr ->
            awaitingSessionPackage = null
            val fallbackRes = runCatching { deviceAppManager.launchApkInstaller(record) }
            if (fallbackRes.isFailure) {
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = packageName,
                        appName = appName,
                        versionName = versionName,
                        versionCode = versionCode,
                        status = RepoUpdateDownloadStatus.ERROR,
                        pendingRecord = record,
                        errorMessage = sessionErr.message ?: "Error al instalar"
                    )
                )
                _events.emit(UiEvent.ShowMessage("Error al instalar: ${sessionErr.message}", isError = true))
            } else {
                upsertRepoUpdateItemState(
                    RepoUpdateItemState(
                        packageName = packageName,
                        appName = appName,
                        versionName = versionName,
                        versionCode = versionCode,
                        status = RepoUpdateDownloadStatus.DOWNLOADED,
                        bytesDownloaded = 1L,
                        totalBytes = 1L,
                        pendingRecord = record,
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun currentSequentialViewToken(): Long? =
        if (awaitingSequentialViewPackage != null) awaitingSequentialViewToken else null

    fun onSequentialViewInstallLaunchFailed(token: Long, packageName: String, errorMessage: String?) {
        if (token != awaitingSequentialViewToken || awaitingSequentialViewPackage == null) return
        val pkg = awaitingSequentialViewPackage ?: packageName
        val appName = awaitingSequentialViewAppName.ifBlank { pkg }
        awaitingSequentialViewPackage = null
        val pkgLower = pkg.lowercase(Locale.ROOT)
        updateRepoItemState(pkgLower) { current ->
            current.copy(
                status = RepoUpdateDownloadStatus.ERROR,
                errorMessage = errorMessage ?: "No se pudo abrir el instalador"
            )
        }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Error al instalar $appName, pasando al siguiente", isError = true))
        }
        incrementSequentialErrorAndAdvance()
    }

    fun onSequentialViewInstallReturned(token: Long, resultCode: Int) {
        if (token >= 0L && token != awaitingSequentialViewToken) return
        val pkg = awaitingSequentialViewPackage ?: return
        val appName = awaitingSequentialViewAppName.ifBlank { pkg }
        val beforeCode = awaitingSequentialViewBeforeCode
        val targetCode = awaitingSequentialViewTargetCode
        awaitingSequentialViewPackage = null

        viewModelScope.launch {
            val installedAfter = withContext(Dispatchers.IO) {
                deviceAppManager.getInstalledPackageInfo(pkg)
            }
            val afterCode = installedAfter?.let { PackageInfoCompat.getLongVersionCode(it) } ?: -1L
            val didInstall = installedAfter != null &&
                (afterCode > beforeCode ||
                    (targetCode > 0L && afterCode >= targetCode) ||
                    resultCode == Activity.RESULT_OK)
            val pkgLower = pkg.lowercase(Locale.ROOT)

            if (didInstall) {
                updateNotificationManager.cancelPackageNotification(pkg)
                _uiState.update { state ->
                    state.copy(repoUpdateItemStates = state.repoUpdateItemStates - pkgLower)
                }
                viewModelScope.launch(Dispatchers.IO) {
                    deviceAppManager.cleanupCompletedInstalls()
                    refreshTempSummary()
                }
                _events.emit(UiEvent.ShowMessage("$appName instalada/actualizada"))
                advanceSequentialInstallCounterAndNext()
            } else if (resultCode != Activity.RESULT_CANCELED) {
                updateRepoItemState(pkgLower) { current ->
                    current.copy(
                        status = RepoUpdateDownloadStatus.ERROR,
                        errorMessage = "No se pudo instalar (código $resultCode)"
                    )
                }
                _events.emit(
                    UiEvent.ShowMessage(
                        "Error al instalar $appName, saltando al siguiente",
                        isError = true
                    )
                )
                incrementSequentialErrorAndAdvance()
            } else {
                var keptDownloaded = false
                updateRepoItemState(pkgLower) { current ->
                    val hasValidFile = current.pendingRecord != null &&
                        deviceAppManager.isPendingRecordValid(current.pendingRecord)
                    if (hasValidFile) {
                        keptDownloaded = true
                        current.copy(status = RepoUpdateDownloadStatus.DOWNLOADED, errorMessage = null)
                    } else {
                        current.copy(
                            status = RepoUpdateDownloadStatus.ERROR,
                            errorMessage = "Instalación no completada"
                        )
                    }
                }
                _events.emit(UiEvent.ShowMessage("$appName omitida, continuando con el siguiente"))
                if (keptDownloaded) {
                    advanceSequentialInstallCounterAndNext()
                } else {
                    incrementSequentialErrorAndAdvance()
                }
            }
        }
    }

    fun onSequentialConfirmIntentFailed(packageName: String, sessionId: Int, errorMessage: String?) {
        val batch = _uiState.value.repoBatchUpdateState
        val pkgLower = packageName.lowercase(Locale.ROOT)
        if (packageName.isNotBlank()) {
            updateRepoItemState(pkgLower) { current ->
                current.copy(
                    status = RepoUpdateDownloadStatus.ERROR,
                    errorMessage = errorMessage ?: "No se pudo abrir confirmación de instalación"
                )
            }
        }
        if (sessionId != -1) activeInstallSessionIds.remove(sessionId)
        if (batch.isRunning &&
            batch.phase == RepoBatchPhase.INSTALLING &&
            ((sessionId != -1 && awaitingSessionId == sessionId) ||
                awaitingSessionPackage == null ||
                awaitingSessionPackage.equals(packageName, ignoreCase = true))
        ) {
            awaitingSessionPackage = null
            awaitingSessionId = null
            incrementSequentialErrorAndAdvance()
        }
    }

    private fun handlePackageInstallerResult(intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val appName = intent.getStringExtra(DeviceAppManager.EXTRA_INSTALL_APP_NAME).orEmpty()
        val pkgName = intent.getStringExtra(DeviceAppManager.EXTRA_INSTALL_PKG).orEmpty()
        val sessionId = intent.getIntExtra(DeviceAppManager.EXTRA_SESSION_ID, -1)
        val pkgLower = pkgName.lowercase(Locale.ROOT)
        if (sessionId != -1 && status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            activeInstallSessionIds.remove(sessionId)
        }

        val matchesAwaitingSession = (sessionId != -1 && awaitingSessionId == sessionId) ||
            awaitingSessionPackage == null ||
            awaitingSessionPackage.equals(pkgName, ignoreCase = true)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    viewModelScope.launch {
                        _events.emit(
                            UiEvent.LaunchInstallConfirmationIntent(
                                intent = confirmIntent,
                                packageName = pkgName,
                                sessionId = sessionId
                            )
                        )
                    }
                } else if (_uiState.value.repoBatchUpdateState.let { it.isRunning && it.phase == RepoBatchPhase.INSTALLING } &&
                    matchesAwaitingSession
                ) {
                    awaitingSessionPackage = null
                    awaitingSessionId = null
                    incrementSequentialErrorAndAdvance()
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                viewModelScope.launch {
                    if (pkgName.isNotBlank()) {
                        updateNotificationManager.cancelPackageNotification(pkgName)
                        _uiState.update { state ->
                            state.copy(repoUpdateItemStates = state.repoUpdateItemStates - pkgLower)
                        }
                    }
                    deviceAppManager.cleanupCompletedInstalls()
                    refreshTempSummary()
                    refreshInstalledApps()
                    if (appName.isNotBlank()) {
                        _events.emit(UiEvent.ShowMessage("$appName instalada/actualizada"))
                    }
                    val batch = _uiState.value.repoBatchUpdateState
                    if (batch.isRunning &&
                        batch.phase == RepoBatchPhase.INSTALLING &&
                        matchesAwaitingSession
                    ) {
                        awaitingSessionPackage = null
                        awaitingSessionId = null
                        advanceSequentialInstallCounterAndNext()
                    }
                }
            }
            else -> {
                viewModelScope.launch {
                    if (pkgName.isNotBlank()) {
                        updateRepoItemState(pkgLower) { current ->
                            val hasValidFile = current.pendingRecord != null &&
                                deviceAppManager.isPendingRecordValid(current.pendingRecord)
                            if (status == PackageInstaller.STATUS_FAILURE_ABORTED && hasValidFile) {
                                current.copy(status = RepoUpdateDownloadStatus.DOWNLOADED, errorMessage = null)
                            } else {
                                current.copy(
                                    status = RepoUpdateDownloadStatus.ERROR,
                                    errorMessage = statusMsg ?: "Error de instalación (código $status)"
                                )
                            }
                        }
                    }
                    if (status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                        _events.emit(
                            UiEvent.ShowMessage(
                                "No se pudo instalar $appName: ${statusMsg ?: "código $status"}",
                                isError = true
                            )
                        )
                    }
                    val batch = _uiState.value.repoBatchUpdateState
                    if (batch.isRunning &&
                        batch.phase == RepoBatchPhase.INSTALLING &&
                        matchesAwaitingSession
                    ) {
                        awaitingSessionPackage = null
                        awaitingSessionId = null
                        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                            advanceSequentialInstallCounterAndNext()
                        } else {
                            incrementSequentialErrorAndAdvance()
                        }
                    }
                }
            }
        }
    }

    private fun advanceSequentialInstallCounterAndNext() {
        _uiState.update { state ->
            state.copy(
                repoBatchUpdateState = state.repoBatchUpdateState.copy(
                    completedCount = state.repoBatchUpdateState.completedCount + 1
                )
            )
        }
        processNextSequentialInstall()
    }

    private fun incrementSequentialErrorAndAdvance() {
        _uiState.update { state ->
            state.copy(
                repoBatchUpdateState = state.repoBatchUpdateState.copy(
                    completedCount = state.repoBatchUpdateState.completedCount + 1,
                    errorCount = state.repoBatchUpdateState.errorCount + 1
                )
            )
        }
        processNextSequentialInstall()
    }

    private fun upsertRepoUpdateItemState(item: RepoUpdateItemState) {
        val pkgLower = item.packageName.lowercase(Locale.ROOT)
        _uiState.update { state ->
            state.copy(repoUpdateItemStates = state.repoUpdateItemStates + (pkgLower to item))
        }
    }

    private fun updateRepoItemState(
        pkgLower: String,
        transform: (RepoUpdateItemState) -> RepoUpdateItemState
    ) {
        _uiState.update { state ->
            val current = state.repoUpdateItemStates[pkgLower] ?: return@update state
            state.copy(repoUpdateItemStates = state.repoUpdateItemStates + (pkgLower to transform(current)))
        }
    }

    private fun updateBatchCurrentApp(appName: String, packageName: String) {
        _uiState.update { state ->
            if (!state.repoBatchUpdateState.isRunning) return@update state
            state.copy(
                repoBatchUpdateState = state.repoBatchUpdateState.copy(
                    currentAppName = appName,
                    currentPackageName = packageName
                )
            )
        }
    }

    private fun recomputeBatchDownloadCounters() {
        _uiState.update { state ->
            val batch = state.repoBatchUpdateState
            if (!batch.isRunning || batch.phase != RepoBatchPhase.DOWNLOADING) return@update state
            val updateKeys = state.repoUpdates.map { it.repoApp.packageName.lowercase(Locale.ROOT) }.toSet()
            val downloaded = updateKeys.count {
                state.repoUpdateItemStates[it]?.status == RepoUpdateDownloadStatus.DOWNLOADED
            }
            val errors = updateKeys.count {
                state.repoUpdateItemStates[it]?.status == RepoUpdateDownloadStatus.ERROR
            }
            state.copy(
                repoBatchUpdateState = batch.copy(
                    downloadedCount = downloaded,
                    errorCount = errors
                )
            )
        }
    }

    private fun findInstalledMatchForRepo(app: RepoApp): InstalledAppInfo? {
        val currentInstalled = _uiState.value.installedApps.ifEmpty { rawInstalledApps }
        val byPkg = currentInstalled.associateBy { it.packageName.lowercase(Locale.ROOT) }
        return RepoSignatureUtil.findMatchingInstalledForRepoApp(app, byPkg, currentInstalled)
    }

    private suspend fun refreshOriginHintsInState() {
        val hints = settingsRepository.getInstalledAppOrigins()
        _uiState.update { it.copy(installedAppOriginHints = hints) }
        recomputeRepoMatches()
    }

    private suspend fun updateGitHubProjectApkFingerprint(
        repoId: String,
        realPackageName: String,
        realSignerSha256: String
    ) {
        val currentSettings = settingsRepository.getSettings()
        val updatedProjects = _uiState.value.gitHubRepos.map { proj ->
            if (proj.repoId == repoId) {
                proj.copy(
                    knownPackageName = realPackageName.ifBlank { proj.knownPackageName },
                    knownSignerSha256 = realSignerSha256.ifBlank { proj.knownSignerSha256 }.lowercase(Locale.ROOT)
                )
            } else proj
        }
        val updatedApps = _uiState.value.repoApps.map { app ->
            if (app.repoId == repoId) {
                val nextPkg = realPackageName.ifBlank { app.packageName }
                val nextVersions = app.versions.map { v ->
                    v.copy(signerSha256 = realSignerSha256.ifBlank { v.signerSha256 }.lowercase(Locale.ROOT))
                }
                app.copy(
                    key = "${app.repoId}::$nextPkg",
                    packageName = nextPkg,
                    versions = nextVersions,
                    latest = nextVersions.firstOrNull() ?: app.latest
                )
            } else app
        }
        settingsRepository.saveCachedGitHubRepos(currentSettings.normalizedBaseUrl, updatedProjects)
        runCatching { storeRepository.saveGitHubRepos(currentSettings, updatedProjects) }
        fdroidRepoRepository.saveCachedApps(updatedApps)
        _uiState.update { state ->
            state.copy(
                gitHubRepos = updatedProjects,
                repoApps = updatedApps,
                selectedRepoAppKey = if (state.selectedRepoApp?.repoId == repoId) {
                    updatedApps.firstOrNull { it.repoId == repoId }?.key ?: state.selectedRepoAppKey
                } else state.selectedRepoAppKey
            )
        }
        recomputeRepoMatches()
    }

    private fun recomputeRepoMatches() {
        val repoAppsList = _uiState.value.repoApps
        val installedList = rawInstalledApps
        val originHints = _uiState.value.installedAppOriginHints
        if (repoAppsList.isEmpty() || installedList.isEmpty()) {
            _uiState.update {
                it.copy(
                    repoInstalledApps = emptyList(),
                    repoUpdates = emptyList(),
                    repoUpdateItemStates = it.repoUpdateItemStates.filterValues { st ->
                        st.status != RepoUpdateDownloadStatus.PENDING
                    }
                )
            }
            return
        }

        val enrichedInstalled = installedList.map { inst ->
            val pkgLower = inst.packageName.lowercase(Locale.ROOT)
            val (originId, originName) = RepoSignatureUtil.resolveInstalledOrigin(
                installed = inst,
                allRepoApps = repoAppsList,
                recordedHint = originHints[pkgLower]
            )
            inst.copy(
                installedOriginRepoId = originId,
                installedOriginRepoName = originName
            )
        }

        val installedByPkg = enrichedInstalled.associateBy { it.packageName.lowercase(Locale.ROOT) }
        val matchedInstalled = mutableListOf<Pair<RepoApp, InstalledAppInfo>>()
        val updatesByPkg = linkedMapOf<String, RepoUpdateCandidate>()

        for (rApp in repoAppsList) {
            val inst = RepoSignatureUtil.findMatchingInstalledForRepoApp(rApp, installedByPkg, enrichedInstalled)
                ?: continue
            matchedInstalled.add(rApp to inst)

            val hasUpdate = RepoVersionCompareUtil.isVersionNewer(
                candidate = rApp.latest,
                installed = inst,
                isGitHubSource = rApp.isGitHubSource
            )
            if (hasUpdate) {
                val (compatible, reason) = RepoSignatureUtil.checkSignatureCompatibility(
                    installed = inst,
                    candidateApp = rApp,
                    candidateVersion = rApp.latest,
                    resolvedOriginId = inst.installedOriginRepoId,
                    resolvedOriginName = inst.installedOriginRepoName
                )
                val candidate = RepoUpdateCandidate(
                    repoApp = rApp,
                    installedApp = inst,
                    installedSignerSha256 = inst.signerSha256,
                    installedOriginRepoId = inst.installedOriginRepoId,
                    installedOriginRepoName = inst.installedOriginRepoName,
                    isSignatureCompatible = compatible,
                    incompatibilityReason = reason
                )
                val keyLower = inst.packageName.lowercase(Locale.ROOT)
                val existing = updatesByPkg[keyLower]
                val shouldReplace = when {
                    existing == null -> true
                    !existing.isSignatureCompatible && candidate.isSignatureCompatible -> true
                    existing.isSignatureCompatible && !candidate.isSignatureCompatible -> false
                    else -> RepoVersionCompareUtil.compareVersionNames(
                        candidate.repoApp.latest.versionName,
                        existing.repoApp.latest.versionName
                    ) > 0
                }
                if (shouldReplace) {
                    updatesByPkg[keyLower] = candidate
                }
            }
        }

        val newUpdates = updatesByPkg.values.toList()
        val enrichedCurrentByPkg = enrichedInstalled.associateBy { it.packageName.lowercase(Locale.ROOT) }
        _uiState.update { state ->
            val currentInstalledMerged = state.installedApps.map { cur ->
                val resolved = enrichedCurrentByPkg[cur.packageName.lowercase(Locale.ROOT)]
                if (resolved != null) {
                    cur.copy(
                        signerSha256 = resolved.signerSha256.ifBlank { cur.signerSha256 },
                        installedOriginRepoId = resolved.installedOriginRepoId,
                        installedOriginRepoName = resolved.installedOriginRepoName
                    )
                } else cur
            }
            state.copy(
                installedApps = currentInstalledMerged,
                repoInstalledApps = matchedInstalled,
                repoUpdates = newUpdates
            )
        }
        syncRepoUpdateCachedStates(newUpdates)
    }

    private fun syncRepoUpdateCachedStates(updates: List<RepoUpdateCandidate>) {
        syncCachedDownloadsJob?.cancel()
        syncCachedDownloadsJob = viewModelScope.launch {
            val existingMap = _uiState.value.repoUpdateItemStates
            val resolvedMap = LinkedHashMap<String, RepoUpdateItemState>(updates.size)

            for (cand in updates) {
                val app = cand.repoApp
                val version = app.latest
                val pkgLower = app.packageName.lowercase(Locale.ROOT)
                val existing = existingMap[pkgLower]

                if (existing != null &&
                    existing.versionCode == version.versionCode &&
                    (existing.status == RepoUpdateDownloadStatus.DOWNLOADING ||
                        existing.status == RepoUpdateDownloadStatus.INSTALLING ||
                        existing.status == RepoUpdateDownloadStatus.ERROR)
                ) {
                    resolvedMap[pkgLower] = existing
                    continue
                }

                val validExistingRecord = existing
                    ?.takeIf { it.versionCode == version.versionCode && it.pendingRecord != null }
                    ?.pendingRecord
                    ?.takeIf { deviceAppManager.isPendingRecordValid(it) }

                val cachedRecord = validExistingRecord
                    ?: deviceAppManager.findDownloadedApkRecord(app.packageName, version.versionCode)

                resolvedMap[pkgLower] = if (cachedRecord != null) {
                    RepoUpdateItemState(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode,
                        status = RepoUpdateDownloadStatus.DOWNLOADED,
                        bytesDownloaded = version.sizeBytes,
                        totalBytes = version.sizeBytes,
                        pendingRecord = cachedRecord,
                        errorMessage = null
                    )
                } else {
                    RepoUpdateItemState(
                        packageName = app.packageName,
                        appName = app.name,
                        versionName = version.versionName,
                        versionCode = version.versionCode,
                        status = RepoUpdateDownloadStatus.PENDING,
                        bytesDownloaded = 0L,
                        totalBytes = version.sizeBytes,
                        pendingRecord = null,
                        errorMessage = null
                    )
                }
            }

            val installedByPkg = rawInstalledApps.associateBy { it.packageName.lowercase(Locale.ROOT) }
            for ((pkgLower, existing) in existingMap) {
                if (pkgLower in resolvedMap) continue
                if (existing.status == RepoUpdateDownloadStatus.PENDING) continue
                val installed = installedByPkg[pkgLower]
                val alreadyInstalled = installed != null &&
                    existing.versionCode > 0L &&
                    installed.versionCode >= existing.versionCode
                if (!alreadyInstalled ||
                    existing.status == RepoUpdateDownloadStatus.DOWNLOADING ||
                    existing.status == RepoUpdateDownloadStatus.INSTALLING
                ) {
                    resolvedMap[pkgLower] = existing
                }
            }

            _uiState.update { state ->
                val merged = LinkedHashMap(resolvedMap)
                for ((k, liveItem) in state.repoUpdateItemStates) {
                    if (liveItem.status == RepoUpdateDownloadStatus.DOWNLOADING ||
                        liveItem.status == RepoUpdateDownloadStatus.INSTALLING ||
                        liveItem.status == RepoUpdateDownloadStatus.ERROR
                    ) {
                        merged[k] = liveItem
                    }
                }
                state.copy(repoUpdateItemStates = merged)
            }
        }
    }

    private fun normalizeName(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]"""), "")
    }
}
