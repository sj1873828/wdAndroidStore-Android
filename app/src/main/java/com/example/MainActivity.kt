package com.example

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppThemeMode
import com.example.model.FavoritesUtil
import com.example.model.GitHubReposUtil
import com.example.model.RepoSignatureUtil
import com.example.model.RepoSortMode
import com.example.model.StoreFilterMode
import com.example.model.UiFormFactorMode
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBanner
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.screens.AddGitHubRepoDialog
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.InstalledAppDetailScreen
import com.example.ui.screens.InstalledAppsScreen
import com.example.ui.screens.LocalApkUploadDialog
import com.example.ui.screens.RepoAppDetailScreen
import com.example.ui.screens.RepositoriesManagerDialog
import com.example.ui.screens.RepositoriesScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.StoreScreen
import com.example.ui.theme.WdAndroidStoreTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            viewModel.handleIncomingIntent(intent)
        }
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            WdAndroidStoreTheme(themeMode = uiState.settings.themeMode) {
                WdAndroidStoreApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WdAndroidStoreApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Repositorios, 1 = wdStore, 2 = Instaladas
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRepoSortMenu by remember { mutableStateOf(false) }
    var showRepoSourceMenu by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showRepositoriesManagerDialog by remember { mutableStateOf(false) }
    var showAddGitHubRepoDialog by remember { mutableStateOf(false) }
    var showUnknownSourcesDialog by remember { mutableStateOf(false) }

    // Hoisted scroll states preserved when navigating to/from detail screens and across tabs
    val repoExploreListState = rememberLazyListState()
    val repoExploreGridState = rememberLazyGridState()
    val repoInstalledListState = rememberLazyListState()
    val repoInstalledGridState = rememberLazyGridState()
    val repoUpdatesListState = rememberLazyListState()
    val repoUpdatesGridState = rememberLazyGridState()
    val storeListState = rememberLazyListState()
    val storeGridState = rememberLazyGridState()
    val installedListState = rememberLazyListState()
    val installedGridState = rememberLazyGridState()

    val isHardwareTv = remember(configuration) {
        val isTvUiMode = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
        val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        isTvUiMode || hasLeanback
    }
    val isTvMode = when (uiState.settings.uiMode) {
        UiFormFactorMode.AUTO -> isHardwareTv
        UiFormFactorMode.TV -> true
        UiFormFactorMode.MOBILE -> false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.syncRepositories()
    }

    val triggerRepoSync: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.syncRepositories()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.markInitialPermissionsRequested()
    }

    var launchedSequentialToken by remember { mutableStateOf<Long?>(null) }

    val sequentialInstallLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val token = launchedSequentialToken ?: viewModel.currentSequentialViewToken()
        launchedSequentialToken = null
        if (token != null) {
            viewModel.onSequentialViewInstallReturned(token, result.resultCode)
        }
    }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onLocalApkPicked(uri)
        }
    }

    val launchApkPicker: () -> Unit = {
        runCatching {
            apkPickerLauncher.launch(
                arrayOf(
                    "application/vnd.android.package-archive",
                    "application/octet-stream",
                    "*/*"
                )
            )
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("No hay selector de archivos disponible en este dispositivo.")
            }
        }
    }

    // Request storage permissions on first launch for Download/wdandroidstore/ compatibility (Android <= 10)
    LaunchedEffect(uiState.settings.hasRequestedInitialPermissions) {
        if (!uiState.settings.hasRequestedInitialPermissions) {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                val needed = listOf(
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ).filter {
                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                }
                if (needed.isNotEmpty()) {
                    storagePermissionLauncher.launch(needed.toTypedArray())
                } else {
                    viewModel.markInitialPermissionsRequested()
                }
            } else {
                viewModel.markInitialPermissionsRequested()
            }
        }
    }

    // Observe lifecycle resume and package install/uninstall broadcasts for auto-cleanup and queue advance
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumedOrPackageChanged(fromResume = true)
                viewModel.resumePendingPermissionInstall()
                val pendingToken = viewModel.currentSequentialViewToken()
                if (pendingToken != null && pendingToken == launchedSequentialToken) {
                    scope.launch {
                        delay(550L)
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                            viewModel.currentSequentialViewToken() == pendingToken &&
                            launchedSequentialToken == pendingToken
                        ) {
                            launchedSequentialToken = null
                            viewModel.onSequentialViewInstallReturned(pendingToken, Activity.RESULT_CANCELED)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.onAppResumedOrPackageChanged(fromResume = false)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            pkgReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(pkgReceiver) }
        }
    }

    // Collect one-shot UI events
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = if (event.isError) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                }
                UiEvent.OpenUnknownSourcesSettings -> {
                    showUnknownSourcesDialog = true
                }
                is UiEvent.LaunchInstallConfirmationIntent -> {
                    runCatching {
                        event.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(event.intent)
                    }.onFailure { err ->
                        viewModel.onSequentialConfirmIntentFailed(
                            packageName = event.packageName,
                            sessionId = event.sessionId,
                            errorMessage = err.message
                        )
                    }
                }
                is UiEvent.LaunchSequentialApkInstallerIntent -> {
                    val launchIntent = Intent(event.intent).apply {
                        flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        putExtra(Intent.EXTRA_RETURN_RESULT, true)
                    }
                    launchedSequentialToken = event.token
                    runCatching {
                        sequentialInstallLauncher.launch(launchIntent)
                    }.onFailure { err ->
                        launchedSequentialToken = null
                        viewModel.onSequentialViewInstallLaunchFailed(
                            token = event.token,
                            packageName = event.packageName,
                            errorMessage = err.message
                        )
                    }
                }
                is UiEvent.NavigateToMainTab -> {
                    selectedTab = event.tabIndex
                    event.repoSubTab?.let { viewModel.setRepoSubTab(it) }
                }
            }
        }
    }

    val selectedStoreApp = uiState.selectedStoreApp
    val selectedRepoApp = uiState.selectedRepoApp
    val selectedInstalledApp = uiState.selectedInstalledApp

    if (selectedStoreApp != null) {
        val moveDestinations = remember(uiState.settings) {
            uiState.settings.allMoveDestinations()
        }
        val visibleStoreApps = remember(
            uiState.storeApps,
            uiState.installedApps,
            uiState.updateCandidates,
            uiState.favorites,
            uiState.storeSearchQuery,
            uiState.storeFilterMode,
            uiState.settings.storeSortMode
        ) {
            uiState.visibleStoreApps
        }
        val currentStoreIdx = remember(visibleStoreApps, selectedStoreApp.key) {
            visibleStoreApps.indexOfFirst { it.key == selectedStoreApp.key }
        }
        AppDetailScreen(
            app = selectedStoreApp,
            markdownContent = uiState.markdownContent,
            isMarkdownLoading = uiState.isMarkdownLoading,
            markdownError = uiState.markdownError,
            transferProgress = uiState.transferProgress,
            moveDestinations = moveDestinations,
            imageLoader = viewModel.imageLoader,
            isFavorite = FavoritesUtil.isStoreAppFavorite(selectedStoreApp, uiState.favorites),
            hasPreviousApp = currentStoreIdx > 0,
            hasNextApp = currentStoreIdx >= 0 && currentStoreIdx < visibleStoreApps.lastIndex,
            isTvMode = isTvMode,
            onBack = { viewModel.closeStoreAppDetail() },
            onToggleFavorite = { viewModel.toggleFavoriteStoreApp(selectedStoreApp) },
            onPreviousApp = { viewModel.navigateStoreAppByOffset(-1) },
            onNextApp = { viewModel.navigateStoreAppByOffset(1) },
            onInstallVersion = { app, version -> viewModel.installStoreVersion(app.name, version) },
            onShareVersion = { app, version -> viewModel.shareStoreVersion(app, version) },
            onMoveOrCopyApp = viewModel::moveOrCopySingleStoreApp,
            onCancelTransfer = viewModel::cancelActiveTransfer,
            onSaveMarkdown = { app, md -> viewModel.saveMarkdown(app, md) },
            onAppendLinks = { app, rawLinks -> viewModel.appendLinksToMarkdown(app, rawLinks) },
            onDeleteVersion = { app, version -> viewModel.deleteStoreVersion(app, version) }
        )
    } else if (selectedRepoApp != null) {
        val matchedInstalled = remember(uiState.installedApps, selectedRepoApp) {
            RepoSignatureUtil.findMatchingInstalledForRepoApp(
                repoApp = selectedRepoApp,
                installedByPkg = uiState.installedApps.associateBy { it.packageName.lowercase(Locale.ROOT) },
                installedList = uiState.installedApps
            )
        }
        val visibleRepoApps = remember(
            uiState.repoApps,
            uiState.repoInstalledApps,
            uiState.repoUpdates,
            uiState.selectedRepoSubTab,
            uiState.repoSearchQuery,
            uiState.selectedRepoSourceId,
            uiState.settings.repoSortMode,
            uiState.favorites
        ) {
            uiState.visibleRepoAppsForCurrentTab
        }
        val currentRepoIdx = remember(visibleRepoApps, selectedRepoApp.key) {
            visibleRepoApps.indexOfFirst { it.key == selectedRepoApp.key }
        }
        RepoAppDetailScreen(
            app = selectedRepoApp,
            installedApp = matchedInstalled,
            updateItemState = uiState.repoUpdateItemStates[selectedRepoApp.packageName.lowercase(Locale.ROOT)],
            transferProgress = uiState.transferProgress,
            translationState = uiState.translatedRepoTexts[selectedRepoApp.key],
            hasPreviousApp = currentRepoIdx > 0,
            hasNextApp = currentRepoIdx >= 0 && currentRepoIdx < visibleRepoApps.lastIndex,
            imageLoader = viewModel.publicImageLoader,
            isFavorite = FavoritesUtil.isRepoAppFavorite(selectedRepoApp, uiState.favorites),
            isTvMode = isTvMode,
            onBack = { viewModel.closeRepoAppDetail() },
            onToggleFavorite = { viewModel.toggleFavoriteRepoApp(selectedRepoApp) },
            onPreviousApp = { viewModel.navigateRepoAppByOffset(-1) },
            onNextApp = { viewModel.navigateRepoAppByOffset(1) },
            onTranslateAbout = { viewModel.translateOrToggleRepoAbout(selectedRepoApp) },
            onInstallVersion = { app, version -> viewModel.installRepoVersion(app, version) },
            onInstallApkChoice = { app, version, asset, allowOverride ->
                viewModel.installRepoVersion(app, version, selectedAsset = asset, allowSignatureOverride = allowOverride)
            },
            onOpenInstalledApp = viewModel::openInstalledRepoApp,
            onDownloadVersion = { app, version -> viewModel.downloadRepoVersionToUserDownloads(app, version) },
            onUninstallApp = viewModel::uninstallRepoApp,
            onCancelTransfer = viewModel::cancelActiveTransfer
        )
    } else if (selectedInstalledApp != null) {
        val matchedStoreApp = remember(uiState.storeApps, selectedInstalledApp.packageName, selectedInstalledApp.matchedStoreAppName) {
            uiState.storeApps.firstOrNull {
                it.packageName?.equals(selectedInstalledApp.packageName, ignoreCase = true) == true
            } ?: selectedInstalledApp.matchedStoreAppName?.let { name ->
                uiState.storeApps.firstOrNull { it.name.equals(name, ignoreCase = true) }
            }
        }
        val visibleInstalledApps = remember(
            uiState.installedApps,
            uiState.storeApps,
            uiState.installedSearchQuery,
            uiState.installedFilterMode,
            uiState.settings.installedSortMode
        ) {
            uiState.visibleInstalledApps
        }
        val currentInstalledIdx = remember(visibleInstalledApps, selectedInstalledApp.packageName) {
            visibleInstalledApps.indexOfFirst { it.packageName == selectedInstalledApp.packageName }
        }
        InstalledAppDetailScreen(
            app = selectedInstalledApp,
            matchedStoreApp = matchedStoreApp,
            permissions = uiState.selectedInstalledPermissions,
            installedExternalStores = uiState.availableExternalStores,
            transferProgress = uiState.transferProgress,
            loadIcon = viewModel::loadInstalledIcon,
            hasPreviousApp = currentInstalledIdx > 0,
            hasNextApp = currentInstalledIdx >= 0 && currentInstalledIdx < visibleInstalledApps.lastIndex,
            isFavorite = FavoritesUtil.isInstalledAppFavorite(selectedInstalledApp, uiState.favorites),
            isTvMode = isTvMode,
            onBack = { viewModel.closeInstalledAppDetail() },
            onToggleFavorite = { viewModel.toggleFavoriteInstalledApp(selectedInstalledApp) },
            onPreviousApp = { viewModel.navigateInstalledAppByOffset(-1) },
            onNextApp = { viewModel.navigateInstalledAppByOffset(1) },
            onLaunchApp = viewModel::launchInstalledApp,
            onShareApp = viewModel::shareSingleInstalledApp,
            onBackupApp = { viewModel.backupSingleInstalledApp(it, forceNewCopy = true) },
            onUninstallApp = viewModel::uninstallRepoApp,
            onOpenAppSystemInfo = viewModel::openInstalledAppSystemInfo,
            onOpenInStore = viewModel::openInstalledAppInStore,
            onCancelTransfer = viewModel::cancelActiveTransfer,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        )
    } else {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_wdandroidstore_logo),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isTvMode) {
                                Spacer(Modifier.width(6.dp))
                                StatusPill(
                                    text = "TV",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    },
                    actions = {
                        if (selectedTab == 2) {
                            InstalledTabTopBarActions(
                                isOpenAppMode = uiState.isOpenAppMode,
                                isShareMode = uiState.isShareMode,
                                isUninstallMode = uiState.isUninstallMode,
                                isTvMode = isTvMode,
                                onToggleOpenAppMode = viewModel::toggleOpenAppMode,
                                onShareClick = viewModel::onShareIconClickedInInstalled,
                                onToggleUninstallMode = viewModel::toggleUninstallMode
                            )
                        }

                        if (selectedTab == 0) {
                            // Search icon (lupa)
                            IconButton(
                                onClick = { viewModel.toggleRepoSearchVisible() },
                                modifier = Modifier.testTag("repo_top_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Buscar aplicaciones en repositorios",
                                    tint = if (uiState.isRepoSearchVisible || uiState.repoSearchQuery.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }

                            // Sync repositories icon
                            IconButton(
                                onClick = triggerRepoSync,
                                enabled = !uiState.isSyncingRepos,
                                modifier = Modifier.testTag("repo_top_sync_button")
                            ) {
                                if (uiState.isSyncingRepos) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = "Sincronizar repositorios"
                                    )
                                }
                            }

                            // Sort / Filter by Actualizado recientemente, Novedades, Por nombre, Favoritos
                            Box {
                                TvAdaptiveIconButton(
                                    onClick = { showRepoSortMenu = true },
                                    isTvMode = isTvMode,
                                    modifier = Modifier.testTag("repo_top_sort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Ordenar y filtrar repositorios",
                                        tint = if (uiState.settings.repoSortMode == RepoSortMode.FAVORITES) {
                                            Color(0xFFFACC15)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRepoSortMenu,
                                    onDismissRequest = { showRepoSortMenu = false }
                                ) {
                                    RepoSortMode.entries.forEach { mode ->
                                        val selected = uiState.settings.repoSortMode == mode
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = mode.label,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            leadingIcon = if (mode == RepoSortMode.FAVORITES) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFACC15)
                                                    )
                                                }
                                            } else null,
                                            trailingIcon = {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showRepoSortMenu = false
                                                viewModel.setRepoSortMode(mode)
                                            },
                                            modifier = Modifier.testTag("repo_sort_${mode.name.lowercase(Locale.ROOT)}")
                                        )
                                    }
                                }
                            }

                            // Filter by Repository Source (All vs individual F-Droid / IzzyOnDroid / custom)
                            Box {
                                IconButton(
                                    onClick = { showRepoSourceMenu = true },
                                    modifier = Modifier.testTag("repo_top_source_filter_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "Filtrar por fuente de repositorio",
                                        tint = if (uiState.selectedRepoSourceId != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRepoSourceMenu,
                                    onDismissRequest = { showRepoSourceMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Todos los repositorios",
                                                fontWeight = if (uiState.selectedRepoSourceId == null) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = {
                                            if (uiState.selectedRepoSourceId == null) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            showRepoSourceMenu = false
                                            viewModel.setSelectedRepoSourceFilter(null)
                                        },
                                        modifier = Modifier.testTag("repo_source_all")
                                    )
                                    val isAllGitHubSelected =
                                        uiState.selectedRepoSourceId == GitHubReposUtil.ALL_GITHUB_SOURCE_ID
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = GitHubReposUtil.ALL_GITHUB_SOURCE_LABEL,
                                                fontWeight = if (isAllGitHubSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Code,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = {
                                            if (isAllGitHubSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            showRepoSourceMenu = false
                                            viewModel.setSelectedRepoSourceFilter(GitHubReposUtil.ALL_GITHUB_SOURCE_ID)
                                        },
                                        modifier = Modifier.testTag("repo_source_github_all")
                                    )
                                     val enabledRepos = uiState.settings.repositories.filter { it.enabled }
                                     if (enabledRepos.isNotEmpty()) {
                                         HorizontalDivider()
                                         enabledRepos.forEach { repo ->
                                             val isSelected = uiState.selectedRepoSourceId == repo.id
                                             DropdownMenuItem(
                                                 text = {
                                                     Text(
                                                         text = repo.name,
                                                         fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                     )
                                                 },
                                                 trailingIcon = {
                                                     if (isSelected) {
                                                         Icon(
                                                             imageVector = Icons.Default.Check,
                                                             contentDescription = null,
                                                             tint = MaterialTheme.colorScheme.primary
                                                         )
                                                     }
                                                 },
                                                 onClick = {
                                                     showRepoSourceMenu = false
                                                     viewModel.setSelectedRepoSourceFilter(repo.id)
                                                 },
                                                 modifier = Modifier.testTag("repo_source_${repo.id}")
                                             )
                                         }
                                     }
                                 }
                             }
                         } else {
                            StoreTabTopBarRefreshAction(
                                selectedTab = selectedTab,
                                isTvMode = isTvMode,
                                isRefreshing = uiState.isLoadingStore,
                                onRefresh = {
                                    viewModel.refreshStore(forceReconnect = true)
                                    viewModel.refreshInstalledApps()
                                }
                            )
                        }

                        Box {
                            TvAdaptiveIconButton(
                                onClick = { showMoreMenu = true },
                                isTvMode = isTvMode,
                                modifier = Modifier.testTag("top_more_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.action_more_options)
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Agregar repo GitHub") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Code,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showAddGitHubRepoDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_add_github_repo_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Favoritos") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFACC15)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        selectedTab = 1
                                        viewModel.setStoreFilterMode(StoreFilterMode.FAVORITES)
                                    },
                                    modifier = Modifier.testTag("menu_favorites_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Servidor WebDAV y Ajustes") },
                                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSettingsDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_settings_item")
                                )
                                val isLight = uiState.settings.themeMode == AppThemeMode.LIGHT
                                DropdownMenuItem(
                                    text = { Text(if (isLight) "Cambiar a tema oscuro" else "Cambiar a tema claro") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isLight) Icons.Default.DarkMode else Icons.Default.LightMode,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.toggleLightDarkTheme()
                                    },
                                    modifier = Modifier.testTag("menu_toggle_theme_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Subir APK desde almacenamiento") },
                                    leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        launchApkPicker()
                                    },
                                    modifier = Modifier.testTag("menu_upload_apk_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Limpiar temporales") },
                                    leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.cleanupAllTempFilesManually()
                                    },
                                    modifier = Modifier.testTag("menu_cleanup_temp_item")
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isTvMode) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                                    contentDescription = stringResource(R.string.nav_repositories)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_repositories)) },
                            modifier = Modifier.testTag("nav_tab_repositories")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Filled.Storefront else Icons.Outlined.Storefront,
                                    contentDescription = stringResource(R.string.nav_store)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_store)) },
                            modifier = Modifier.testTag("nav_tab_store")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 2) Icons.Filled.Apps else Icons.Outlined.Apps,
                                    contentDescription = stringResource(R.string.nav_installed)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_installed)) },
                            modifier = Modifier.testTag("nav_tab_installed")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTvMode) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = "Modo Android TV",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                                    contentDescription = stringResource(R.string.nav_repositories)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_repositories)) },
                            modifier = Modifier.testTag("rail_tab_repositories")
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Filled.Storefront else Icons.Outlined.Storefront,
                                    contentDescription = stringResource(R.string.nav_store)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_store)) },
                            modifier = Modifier.testTag("rail_tab_store")
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 2) Icons.Filled.Apps else Icons.Outlined.Apps,
                                    contentDescription = stringResource(R.string.nav_installed)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_installed)) },
                            modifier = Modifier.testTag("rail_tab_installed")
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = launchApkPicker,
                            icon = { Icon(Icons.Default.UploadFile, contentDescription = "Subir APK") },
                            label = { Text("Subir APK") }
                        )
                        Spacer(Modifier.weight(1f))
                        NavigationRailItem(
                            selected = false,
                            onClick = { showSettingsDialog = true },
                            icon = { Icon(Icons.Default.Settings, contentDescription = "Ajustes") },
                            label = { Text("Ajustes") }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    TransferProgressBanner(
                        progress = uiState.transferProgress,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        onCancel = viewModel::cancelActiveTransfer
                    )

                    when (selectedTab) {
                        0 -> {
                            RepositoriesScreen(
                                uiState = uiState,
                                isTvMode = isTvMode,
                                imageLoader = viewModel.publicImageLoader,
                                exploreListState = repoExploreListState,
                                exploreGridState = repoExploreGridState,
                                installedListState = repoInstalledListState,
                                installedGridState = repoInstalledGridState,
                                updatesListState = repoUpdatesListState,
                                updatesGridState = repoUpdatesGridState,
                                onSelectSubTab = viewModel::setRepoSubTab,
                                onSearchChange = viewModel::setRepoSearchQuery,
                                onCloseSearch = viewModel::toggleRepoSearchVisible,
                                onClearSourceFilter = { viewModel.setSelectedRepoSourceFilter(null) },
                                onSyncRepositories = triggerRepoSync,
                                onCancelSyncRepositories = viewModel::cancelRepoSync,
                                onOpenRepoSettings = { showRepositoriesManagerDialog = true },
                                onOpenAppDetail = viewModel::openRepoAppDetail,
                                onInstallApp = viewModel::installRepoVersion,
                                onInstallApkChoice = { app, version, asset, allowOverride ->
                                    viewModel.installRepoVersion(
                                        app = app,
                                        version = version,
                                        selectedAsset = asset,
                                        allowSignatureOverride = allowOverride
                                    )
                                },
                                onUpdateAll = viewModel::startUpdateAllRepos,
                                onInstallDownloadedSequential = viewModel::startSequentialInstallDownloaded,
                                onCancelUpdateAll = viewModel::cancelRepoBatchUpdate,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        1 -> {
                            StoreScreen(
                                uiState = uiState,
                                isTvMode = isTvMode,
                                imageLoader = viewModel.imageLoader,
                                listState = storeListState,
                                gridState = storeGridState,
                                onSearchChange = viewModel::setStoreSearchQuery,
                                onSortChange = viewModel::setStoreSortMode,
                                onFilterChange = viewModel::setStoreFilterMode,
                                onGrantUsageStats = {
                                    runCatching { context.startActivity(viewModel.buildUsageStatsSettingsIntent()) }
                                },
                                onRefresh = {
                                    viewModel.refreshStore(forceReconnect = true)
                                    viewModel.refreshInstalledApps()
                                },
                                onOpenSettings = { showSettingsDialog = true },
                                onPickLocalApk = launchApkPicker,
                                onOpenAppDetail = viewModel::openStoreAppDetail,
                                onInstallLatest = { app, version -> viewModel.installStoreVersion(app.name, version) },
                                onUploadUpdateCandidate = viewModel::uploadUpdateCandidate,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        else -> {
                            InstalledAppsScreen(
                                uiState = uiState,
                                isTvMode = isTvMode,
                                loadIcon = viewModel::loadInstalledIcon,
                                listState = installedListState,
                                gridState = installedGridState,
                                onSearchChange = viewModel::setInstalledSearchQuery,
                                onSortChange = viewModel::setInstalledSortMode,
                                onFilterChange = viewModel::setInstalledFilterMode,
                                onGrantUsageStats = {
                                    runCatching { context.startActivity(viewModel.buildUsageStatsSettingsIntent()) }
                                },
                                onToggleSelect = viewModel::toggleSelectInstalledApp,
                                onSelectAllVisible = viewModel::selectAllVisibleInstalled,
                                onClearSelection = viewModel::clearInstalledSelection,
                                onBackupSelected = viewModel::backupSelectedApps,
                                onUninstallSelected = viewModel::startUninstallSelected,
                                onCancelUninstallMode = viewModel::exitUninstallMode,
                                onShareSingleApp = viewModel::shareSingleInstalledApp,
                                onShareSelected = viewModel::shareSelectedInstalledApps,
                                onCancelShareMode = viewModel::exitShareMode,
                                onOpenAppDetail = viewModel::openInstalledAppDetail,
                                onLaunchApp = viewModel::launchInstalledApp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            uiState = uiState,
            onDismiss = { showSettingsDialog = false },
            onTestConnection = viewModel::testServerConnection,
            onSaveServer = viewModel::saveServerSettings,
            onSelectServer = viewModel::selectActiveServer,
            onAddServer = { name, rootUrl, user, pass ->
                viewModel.addServerProfile(name, rootUrl, user, pass, makeActive = true)
            },
            onUpdateServer = viewModel::updateServerProfile,
            onRemoveServer = viewModel::removeServerProfile,
            onSelectRootUrl = viewModel::selectActiveRootUrl,
            onAddRootUrl = viewModel::addRootUrl,
            onRemoveRootUrl = viewModel::removeRootUrl,
            onMoveOrCopyStoreToTarget = viewModel::moveOrCopyStoreToTarget,
            onExportJson = viewModel::exportSettingsToJsonAndCopy,
            onImportJson = viewModel::importSettingsFromJson,
            onThemeChange = viewModel::setThemeMode,
            onUiModeChange = viewModel::setUiFormFactorMode,
            onCleanupTempFiles = viewModel::cleanupAllTempFilesManually,
            onDeleteAllOldVersions = viewModel::deleteAllOldVersions,
            onOpenRepositoriesManager = { showRepositoriesManagerDialog = true },
            onUnattendedInstallChange = viewModel::setUnattendedInstallEnabled,
            onSaveLibreTranslate = viewModel::setLibreTranslateConfig
        )
    }

    if (showRepositoriesManagerDialog) {
        RepositoriesManagerDialog(
            repositories = uiState.settings.repositories,
            gitHubRepos = uiState.gitHubRepos,
            isTvMode = isTvMode,
            onDismiss = { showRepositoriesManagerDialog = false },
            onAddRepository = viewModel::addRepository,
            onAddPresetRepository = viewModel::addPresetRepository,
            onUpdateRepository = viewModel::updateRepository,
            onToggleEnabled = viewModel::toggleRepositoryEnabled,
            onRemoveRepository = viewModel::removeRepository,
            onAddGitHubRepo = { url, name -> viewModel.addGitHubRepo(url, name) },
            onToggleGitHubRepo = viewModel::toggleGitHubRepoEnabled,
            onRemoveGitHubRepo = viewModel::removeGitHubRepo,
            onRestoreDefaults = viewModel::restoreDefaultRepositories,
            onSyncNow = triggerRepoSync
        )
    }

    if (showAddGitHubRepoDialog) {
        AddGitHubRepoDialog(
            isTvMode = isTvMode,
            onDismiss = { showAddGitHubRepoDialog = false },
            onSave = { url, name ->
                viewModel.addGitHubRepo(url, name)
                showAddGitHubRepoDialog = false
            }
        )
    }

    uiState.pickedLocalApk?.let { picked ->
        LocalApkUploadDialog(
            metadata = picked,
            isTvMode = isTvMode,
            onDismiss = viewModel::dismissLocalApkDialog,
            onConfirmUpload = { appName, version, md ->
                viewModel.uploadPickedLocalApk(picked, appName, version, md)
            }
        )
    }

    if (showUnknownSourcesDialog) {
        AlertDialog(
            onDismissRequest = {
                showUnknownSourcesDialog = false
                viewModel.clearPendingPermissionPrompt()
            },
            title = { Text("Permitir instalación de aplicaciones") },
            text = {
                Text("Para instalar APKs descargados desde wdandroidstore, activa el permiso «Instalar aplicaciones desconocidas» para esta app.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnknownSourcesDialog = false
                        runCatching {
                            context.startActivity(viewModel.buildUnknownSourcesSettingsIntent())
                        }
                    }
                ) {
                    Text("Abrir ajustes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnknownSourcesDialog = false
                        viewModel.clearPendingPermissionPrompt()
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun StoreTabTopBarRefreshAction(
    selectedTab: Int,
    isTvMode: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit
) {
    if (selectedTab == 1) {
        TvAdaptiveIconButton(
            onClick = onRefresh,
            isTvMode = isTvMode,
            modifier = Modifier.testTag("top_refresh_button")
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(20.dp)
                        .testTag("top_refresh_spinner"),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.action_refresh)
                )
            }
        }
    }
}

@Composable
fun InstalledTabTopBarActions(
    isOpenAppMode: Boolean,
    isShareMode: Boolean,
    isUninstallMode: Boolean,
    isTvMode: Boolean,
    onToggleOpenAppMode: () -> Unit,
    onShareClick: () -> Unit,
    onToggleUninstallMode: () -> Unit
) {
    TvAdaptiveIconButton(
        onClick = onToggleOpenAppMode,
        isTvMode = isTvMode,
        modifier = Modifier.testTag("top_open_mode_button")
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Abrir aplicación al pulsar",
            tint = if (isOpenAppMode) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
    TvAdaptiveIconButton(
        onClick = onShareClick,
        isTvMode = isTvMode,
        modifier = Modifier.testTag("top_share_mode_button")
    ) {
        Icon(
            imageVector = Icons.Default.Share,
            contentDescription = "Compartir APK de aplicaciones instaladas",
            tint = if (isShareMode) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
    TvAdaptiveIconButton(
        onClick = onToggleUninstallMode,
        isTvMode = isTvMode,
        modifier = Modifier.testTag("top_uninstall_mode_button")
    ) {
        Icon(
            imageVector = if (isUninstallMode) Icons.Default.Delete else Icons.Default.DeleteOutline,
            contentDescription = "Desinstalar múltiples aplicaciones",
            tint = if (isUninstallMode) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
