package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.model.FavoriteAppEntry
import com.example.model.FavoritesUtil
import com.example.model.GitHubReposUtil
import com.example.model.InstalledAppInfo
import com.example.model.RepoApkAsset
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoBatchPhase
import com.example.model.RepoFilterSortUtil
import com.example.model.RepoSignatureUtil
import com.example.model.RepoSortMode
import com.example.model.RepoSubTab
import com.example.model.RepoUpdateCandidate
import com.example.model.RepoUpdateDownloadStatus
import com.example.model.RepoUpdateItemState
import com.example.model.RepoVersionCompareUtil
import com.example.model.SdkVersionUtil
import com.example.ui.MainUiState
import com.example.ui.components.ListScrollEdgeButtons
import com.example.ui.components.StatusPill
import com.example.ui.components.StoreAppIcon
import com.example.ui.components.TvAdaptiveCard
import com.example.ui.components.TvAdaptiveOutlinedTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoriesScreen(
    uiState: MainUiState,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    exploreListState: LazyListState = rememberLazyListState(),
    exploreGridState: LazyGridState = rememberLazyGridState(),
    installedListState: LazyListState = rememberLazyListState(),
    installedGridState: LazyGridState = rememberLazyGridState(),
    updatesListState: LazyListState = rememberLazyListState(),
    updatesGridState: LazyGridState = rememberLazyGridState(),
    onSelectSubTab: (RepoSubTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onClearSourceFilter: () -> Unit,
    onSyncRepositories: () -> Unit,
    onCancelSyncRepositories: () -> Unit,
    onOpenRepoSettings: () -> Unit,
    onOpenAppDetail: (RepoApp) -> Unit,
    onInstallApp: (RepoApp, RepoAppVersion) -> Unit,
    onInstallApkChoice: (RepoApp, RepoAppVersion, RepoApkAsset, Boolean) -> Unit = { app, version, asset, _ ->
        onInstallApp(app, version.withSelectedAsset(asset))
    },
    onUpdateAll: () -> Unit,
    onInstallDownloadedSequential: () -> Unit = {},
    onCancelUpdateAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val installedByPkg = remember(uiState.installedApps) {
        uiState.installedApps.associateBy { it.packageName.lowercase(Locale.ROOT) }
    }
    var chooserTarget by remember { mutableStateOf<Pair<RepoApp, Boolean>?>(null) }

    val selectedRepoName = remember(uiState.selectedRepoSourceId, uiState.settings.repositories, uiState.gitHubRepos) {
        when (val id = uiState.selectedRepoSourceId) {
            null -> null
            GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> GitHubReposUtil.ALL_GITHUB_SOURCE_LABEL
            else -> uiState.settings.repositories.firstOrNull { it.id == id }?.name
                ?: uiState.gitHubRepos.firstOrNull { it.repoId == id }?.displayRepoName
        }
    }

    val exploreItems = remember(
        uiState.repoApps,
        uiState.repoSearchQuery,
        uiState.selectedRepoSourceId,
        uiState.settings.repoSortMode,
        uiState.favorites
    ) {
        RepoFilterSortUtil.filterAndSortExplore(
            apps = uiState.repoApps,
            query = uiState.repoSearchQuery,
            sourceId = uiState.selectedRepoSourceId,
            sortMode = uiState.settings.repoSortMode,
            favorites = uiState.favorites
        )
    }

    val installedItems = remember(
        uiState.repoInstalledApps,
        uiState.repoSearchQuery,
        uiState.selectedRepoSourceId,
        uiState.settings.repoSortMode,
        uiState.favorites
    ) {
        RepoFilterSortUtil.filterAndSortInstalled(
            items = uiState.repoInstalledApps,
            query = uiState.repoSearchQuery,
            sourceId = uiState.selectedRepoSourceId,
            sortMode = uiState.settings.repoSortMode,
            favorites = uiState.favorites
        )
    }

    val updateItems = remember(
        uiState.repoUpdates,
        uiState.repoSearchQuery,
        uiState.selectedRepoSourceId,
        uiState.settings.repoSortMode,
        uiState.favorites
    ) {
        RepoFilterSortUtil.filterAndSortUpdates(
            items = uiState.repoUpdates,
            query = uiState.repoSearchQuery,
            sourceId = uiState.selectedRepoSourceId,
            sortMode = uiState.settings.repoSortMode,
            favorites = uiState.favorites
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Droid-ify style 3 sub-tabs: Explorar, Instalado, Actualizaciones
            SecondaryTabRow(
                selectedTabIndex = uiState.selectedRepoSubTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                RepoSubTab.entries.forEach { tab ->
                    val label = when {
                        tab == RepoSubTab.UPDATES && uiState.repoUpdates.isNotEmpty() ->
                            "${tab.label} (${uiState.repoUpdates.size})"
                        tab == RepoSubTab.INSTALLED && uiState.repoInstalledApps.isNotEmpty() ->
                            "${tab.label} (${uiState.repoInstalledApps.size})"
                        else -> tab.label
                    }
                    Tab(
                        selected = uiState.selectedRepoSubTab == tab,
                        onClick = { onSelectSubTab(tab) },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (uiState.selectedRepoSubTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("repo_subtab_${tab.name.lowercase()}")
                    )
                }
            }

            // Expandable Search Bar triggered from TopAppBar search icon
            AnimatedVisibility(visible = uiState.isRepoSearchVisible || uiState.repoSearchQuery.isNotEmpty()) {
                TvAdaptiveOutlinedTextField(
                    value = uiState.repoSearchQuery,
                    onValueChange = onSearchChange,
                    label = "Buscar en repositorios",
                    placeholder = "Buscar apps en F-Droid / IzzyOnDroid…",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Search,
                    isFinalField = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (uiState.repoSearchQuery.isNotEmpty()) {
                                    onSearchChange("")
                                } else {
                                    onCloseSearch()
                                }
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar búsqueda")
                        }
                    },
                    testTagName = "repo_search_input",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Syncing indicator banner with percentage
            AnimatedVisibility(visible = uiState.isSyncingRepos) {
                val pct = uiState.repoSyncPercent.coerceIn(0, 100)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${uiState.repoSyncStatus.ifBlank { "Sincronizando repositorios…" }} ($pct%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = onCancelSyncRepositories,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancelar sincronización",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (pct > 0) {
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Compact status & active filter bar
            if (uiState.repoApps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isFavFilter = uiState.settings.repoSortMode == RepoSortMode.FAVORITES
                    StatusPill(
                        text = uiState.settings.repoSortMode.label,
                        containerColor = if (isFavFilter) {
                            Color(0xFFFACC15).copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (isFavFilter) {
                            Color(0xFFB45309)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (selectedRepoName != null) {
                        Surface(
                            onClick = onClearSourceFilter,
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedRepoName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Quitar filtro de repositorio",
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    } else {
                        StatusPill(
                            text = "Todos los repositorios",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    val countShown = when (uiState.selectedRepoSubTab) {
                        RepoSubTab.EXPLORE -> exploreItems.size
                        RepoSubTab.INSTALLED -> installedItems.size
                        RepoSubTab.UPDATES -> updateItems.size
                    }
                    Text(
                        text = "$countShown apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val hasAnyEnabledSource = uiState.settings.repositories.any { it.enabled } ||
                uiState.gitHubRepos.any { it.enabled }

            // Main sub-tab content
            when {
                !hasAnyEnabledSource -> {
                    RepoEmptyState(
                        icon = Icons.Default.Apps,
                        title = "Sin repositorios activos",
                        subtitle = "Activa o añade un repositorio (F-Droid, IzzyOnDroid, GitHub u otro) desde Ajustes → Repositorios.",
                        primaryButtonLabel = "Gestionar repositorios",
                        onPrimaryClick = onOpenRepoSettings
                    )
                }

                uiState.repoApps.isEmpty() && !uiState.isSyncingRepos -> {
                    val activeNames = buildList {
                        uiState.settings.repositories.filter { it.enabled }.forEach { add(it.name) }
                        uiState.gitHubRepos.filter { it.enabled }.forEach { add(it.displayRepoName) }
                    }.joinToString(", ")
                    RepoEmptyState(
                        icon = Icons.Default.Sync,
                        title = "Repositorios sin sincronizar",
                        subtitle = "Repositorios configurados: $activeNames.\nPor defecto no se descargan automáticamente hasta que pulses sincronizar.",
                        primaryButtonLabel = "Sincronizar repositorios",
                        onPrimaryClick = onSyncRepositories
                    )
                }

                uiState.selectedRepoSubTab == RepoSubTab.EXPLORE -> {
                    if (exploreItems.isEmpty()) {
                        val isFavFilter = uiState.settings.repoSortMode == RepoSortMode.FAVORITES &&
                            uiState.repoSearchQuery.isBlank()
                        val canSyncFiltered = !isFavFilter &&
                            selectedRepoName != null &&
                            uiState.repoSearchQuery.isBlank()
                        RepoEmptyState(
                            icon = if (isFavFilter) Icons.Default.StarBorder else Icons.Default.Search,
                            title = if (isFavFilter) "Sin aplicaciones favoritas" else "Sin aplicaciones encontradas",
                            subtitle = if (isFavFilter) {
                                "Abre cualquier aplicación y pulsa la estrella ★ para guardarla en favoritos."
                            } else if (canSyncFiltered) {
                                "No hay aplicaciones en caché para $selectedRepoName."
                            } else {
                                "Prueba con otra búsqueda o cambia el filtro de repositorio."
                            },
                            primaryButtonLabel = if (canSyncFiltered) "Sincronizar $selectedRepoName" else null,
                            onPrimaryClick = onSyncRepositories
                        )
                    } else {
                        RepoAppsListOrGrid(
                            apps = exploreItems,
                            installedList = uiState.installedApps,
                            installedByPkg = installedByPkg,
                            favorites = uiState.favorites,
                            updateItemStates = uiState.repoUpdateItemStates,
                            isTvMode = isTvMode,
                            imageLoader = imageLoader,
                            listState = exploreListState,
                            gridState = exploreGridState,
                            bottomPadding = 80.dp,
                            onOpenAppDetail = onOpenAppDetail,
                            onInstallClick = { app -> onInstallApp(app, app.latest) },
                            onChooseApkClick = { app, isCompat -> chooserTarget = app to isCompat }
                        )
                    }
                }

                uiState.selectedRepoSubTab == RepoSubTab.INSTALLED -> {
                    if (installedItems.isEmpty()) {
                        val isFavFilter = uiState.settings.repoSortMode == RepoSortMode.FAVORITES &&
                            uiState.repoSearchQuery.isBlank()
                        RepoEmptyState(
                            icon = if (isFavFilter) Icons.Default.StarBorder else Icons.Default.Apps,
                            title = if (isFavFilter) "Sin apps instaladas favoritas" else "No hay apps instaladas de estos repositorios",
                            subtitle = if (isFavFilter) {
                                "Marca aplicaciones instaladas con la estrella ★ para filtrarlas aquí."
                            } else {
                                "Cuando instales aplicaciones desde F-Droid o IzzyOnDroid aparecerán aquí."
                            },
                            primaryButtonLabel = null,
                            onPrimaryClick = {}
                        )
                    } else {
                        RepoInstalledListOrGrid(
                            itemsList = installedItems,
                            favorites = uiState.favorites,
                            updateItemStates = uiState.repoUpdateItemStates,
                            isTvMode = isTvMode,
                            imageLoader = imageLoader,
                            listState = installedListState,
                            gridState = installedGridState,
                            onOpenAppDetail = onOpenAppDetail,
                            onActionClick = { app, installed ->
                                val hasUpdate = RepoVersionCompareUtil.isVersionNewer(
                                    candidate = app.latest,
                                    installed = installed,
                                    isGitHubSource = app.isGitHubSource
                                )
                                val isCompatible = RepoSignatureUtil.checkSignatureCompatibility(
                                    installed = installed,
                                    candidateApp = app,
                                    candidateVersion = app.latest,
                                    resolvedOriginId = installed.installedOriginRepoId,
                                    resolvedOriginName = installed.installedOriginRepoName
                                ).first
                                if (hasUpdate && isCompatible) {
                                    onInstallApp(app, app.latest)
                                } else if (!isCompatible) {
                                    chooserTarget = app to false
                                } else {
                                    onOpenAppDetail(app)
                                }
                            },
                            onChooseApkClick = { app, isCompat -> chooserTarget = app to isCompat }
                        )
                    }
                }

                uiState.selectedRepoSubTab == RepoSubTab.UPDATES -> {
                    val downloadedReadyCount = remember(updateItems, uiState.repoUpdateItemStates) {
                        updateItems.count { cand ->
                            val st = uiState.repoUpdateItemStates[cand.repoApp.packageName.lowercase(Locale.ROOT)]
                            st?.status == RepoUpdateDownloadStatus.DOWNLOADED
                        }
                    }

                    // Batch download / sequential install progress banner or ready-to-install action strip
                    AnimatedVisibility(visible = uiState.repoBatchUpdateState.isRunning || downloadedReadyCount > 0) {
                        val batch = uiState.repoBatchUpdateState
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("repo_updates_batch_banner")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (batch.isRunning) {
                                    val titleText = when (batch.phase) {
                                        RepoBatchPhase.DOWNLOADING ->
                                            "Descargando actualizaciones (${batch.downloadedCount}/${batch.totalCount})"
                                        RepoBatchPhase.INSTALLING ->
                                            "Instalando en secuencia (${(batch.completedCount + 1).coerceAtMost(batch.totalCount)}/${batch.totalCount})"
                                        RepoBatchPhase.IDLE -> "Procesando actualizaciones…"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = titleText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            if (batch.currentAppName.isNotBlank()) {
                                                Text(
                                                    text = batch.currentAppName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = onCancelUpdateAll,
                                            modifier = Modifier.testTag("repo_batch_cancel_inline_button")
                                        ) {
                                            Text("Cancelar", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    val fraction = if (batch.totalCount > 0) {
                                        when (batch.phase) {
                                            RepoBatchPhase.DOWNLOADING ->
                                                (batch.downloadedCount.toFloat() / batch.totalCount.toFloat()).coerceIn(0f, 1f)
                                            RepoBatchPhase.INSTALLING ->
                                                (batch.completedCount.toFloat() / batch.totalCount.toFloat()).coerceIn(0f, 1f)
                                            RepoBatchPhase.IDLE -> 0f
                                        }
                                    } else 0f
                                    if (fraction > 0f) {
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CloudDone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "$downloadedReadyCount APK(s) descargados y listos",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = onInstallDownloadedSequential,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("repo_install_sequential_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.InstallMobile,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Instalar en serie ($downloadedReadyCount)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (updateItems.isEmpty()) {
                        val isFavFilter = uiState.settings.repoSortMode == RepoSortMode.FAVORITES &&
                            uiState.repoSearchQuery.isBlank()
                        RepoEmptyState(
                            icon = if (isFavFilter) Icons.Default.StarBorder else Icons.Default.CheckCircle,
                            title = if (isFavFilter) "Sin actualizaciones favoritas" else "Todo está actualizado",
                            subtitle = if (isFavFilter) {
                                "Ninguna aplicación marcada con estrella tiene actualizaciones pendientes."
                            } else {
                                "Las aplicaciones instaladas de tus repositorios están en su última versión."
                            },
                            primaryButtonLabel = if (isFavFilter) null else "Sincronizar de nuevo",
                            onPrimaryClick = onSyncRepositories
                        )
                    } else {
                        RepoUpdatesListOrGrid(
                            updates = updateItems,
                            updateItemStates = uiState.repoUpdateItemStates,
                            batchState = uiState.repoBatchUpdateState,
                            isTvMode = isTvMode,
                            imageLoader = imageLoader,
                            listState = updatesListState,
                            gridState = updatesGridState,
                            onOpenAppDetail = onOpenAppDetail,
                            onUpdateSingle = { cand -> onInstallApp(cand.repoApp, cand.repoApp.latest) },
                            onChooseApk = { cand -> chooserTarget = cand.repoApp to cand.isSignatureCompatible }
                        )
                    }
                }
            }
        }

        val compatibleUpdatesCount = remember(uiState.repoUpdates) {
            uiState.repoUpdates.count { it.isSignatureCompatible }
        }
        val downloadedReadyCountAll = remember(uiState.repoUpdates, uiState.repoUpdateItemStates) {
            uiState.repoUpdates.count { cand ->
                cand.isSignatureCompatible &&
                    uiState.repoUpdateItemStates[cand.repoApp.packageName.lowercase(Locale.ROOT)]?.status ==
                    RepoUpdateDownloadStatus.DOWNLOADED
            }
        }
        val pendingDownloadCountAll = remember(uiState.repoUpdates, uiState.repoUpdateItemStates) {
            uiState.repoUpdates.count { cand ->
                if (!cand.isSignatureCompatible) return@count false
                val st = uiState.repoUpdateItemStates[cand.repoApp.packageName.lowercase(Locale.ROOT)]?.status
                st == null || st == RepoUpdateDownloadStatus.PENDING || st == RepoUpdateDownloadStatus.DOWNLOADING
            }
        }
        val readyToInstallPhase = downloadedReadyCountAll > 0 && pendingDownloadCountAll == 0
        val showUpdateAllFab = uiState.selectedRepoSubTab == RepoSubTab.UPDATES &&
            (compatibleUpdatesCount > 0 || uiState.repoBatchUpdateState.isRunning)

        val visibleCountForScroll = when {
            uiState.settings.repositories.none { it.enabled } && uiState.gitHubRepos.none { it.enabled } -> 0
            uiState.repoApps.isEmpty() && !uiState.isSyncingRepos -> 0
            uiState.selectedRepoSubTab == RepoSubTab.EXPLORE -> exploreItems.size
            uiState.selectedRepoSubTab == RepoSubTab.INSTALLED -> installedItems.size
            uiState.selectedRepoSubTab == RepoSubTab.UPDATES -> updateItems.size
            else -> 0
        }
        val activeListState = when (uiState.selectedRepoSubTab) {
            RepoSubTab.EXPLORE -> exploreListState
            RepoSubTab.INSTALLED -> installedListState
            RepoSubTab.UPDATES -> updatesListState
        }
        val activeGridState = when (uiState.selectedRepoSubTab) {
            RepoSubTab.EXPLORE -> exploreGridState
            RepoSubTab.INSTALLED -> installedGridState
            RepoSubTab.UPDATES -> updatesGridState
        }

        ListScrollEdgeButtons(
            totalItems = visibleCountForScroll,
            listState = activeListState,
            gridState = activeGridState,
            isTvMode = isTvMode,
            tagPrefix = "repo",
            bottomEndOffset = if (showUpdateAllFab) 72.dp else 0.dp
        )

        // Bottom-right "Descargar todo" / "Instalar todo" button on Actualizaciones sub-tab
        if (showUpdateAllFab) {
            val batch = uiState.repoBatchUpdateState
            ExtendedFloatingActionButton(
                onClick = {
                    when {
                        batch.isRunning -> onCancelUpdateAll()
                        readyToInstallPhase -> onInstallDownloadedSequential()
                        else -> onUpdateAll()
                    }
                },
                containerColor = when {
                    batch.isRunning -> MaterialTheme.colorScheme.errorContainer
                    readyToInstallPhase -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
                contentColor = when {
                    batch.isRunning -> MaterialTheme.colorScheme.onErrorContainer
                    readyToInstallPhase -> MaterialTheme.colorScheme.onTertiary
                    else -> MaterialTheme.colorScheme.onPrimary
                },
                elevation = FloatingActionButtonDefaults.elevation(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("repo_update_all_fab")
            ) {
                Icon(
                    imageVector = when {
                        batch.isRunning -> Icons.Default.Close
                        readyToInstallPhase -> Icons.Default.InstallMobile
                        else -> Icons.Default.Download
                    },
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                val labelText = when {
                    batch.isRunning -> when (batch.phase) {
                        RepoBatchPhase.DOWNLOADING -> "Cancelar (${batch.downloadedCount}/${batch.totalCount})"
                        RepoBatchPhase.INSTALLING -> "Cancelar (${batch.completedCount}/${batch.totalCount})"
                        RepoBatchPhase.IDLE -> "Cancelar"
                    }
                    readyToInstallPhase -> "Instalar todo ($downloadedReadyCountAll)"
                    else -> {
                        val downloadCount = if (pendingDownloadCountAll > 0) pendingDownloadCountAll else compatibleUpdatesCount
                        "Descargar todo ($downloadCount)"
                    }
                }
                Text(
                    text = labelText,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        chooserTarget?.let { (targetApp, isCompat) ->
            RepoApkAssetChooserDialog(
                app = targetApp,
                isSignatureCompatible = isCompat,
                isTvMode = isTvMode,
                onDismiss = { chooserTarget = null },
                onSelectApk = { selectedVer, selectedAsset ->
                    chooserTarget = null
                    onInstallApkChoice(targetApp, selectedVer, selectedAsset, !isCompat)
                }
            )
        }
    }
}

@Composable
private fun RepoAppsListOrGrid(
    apps: List<RepoApp>,
    installedList: List<InstalledAppInfo>,
    installedByPkg: Map<String, InstalledAppInfo>,
    favorites: List<FavoriteAppEntry>,
    updateItemStates: Map<String, RepoUpdateItemState>,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    listState: LazyListState,
    gridState: LazyGridState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onOpenAppDetail: (RepoApp) -> Unit,
    onInstallClick: (RepoApp) -> Unit,
    onChooseApkClick: (RepoApp, Boolean) -> Unit
) {
    if (isTvMode) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 320.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(apps, key = { it.key }) { app ->
                val installed = RepoSignatureUtil.findMatchingInstalledForRepoApp(
                    repoApp = app,
                    installedByPkg = installedByPkg,
                    installedList = installedList
                )
                val itemState = updateItemStates[app.packageName.lowercase(Locale.ROOT)]
                    ?.takeIf { it.versionCode == app.latest.versionCode }
                DroidifyAppCard(
                    app = app,
                    installed = installed,
                    isFavorite = FavoritesUtil.isRepoAppFavorite(app, favorites),
                    itemState = itemState,
                    isTvMode = true,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(app) },
                    onInstallClick = { onInstallClick(app) },
                    onChooseApkClick = { isCompat -> onChooseApkClick(app, isCompat) }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(apps, key = { it.key }) { app ->
                val installed = RepoSignatureUtil.findMatchingInstalledForRepoApp(
                    repoApp = app,
                    installedByPkg = installedByPkg,
                    installedList = installedList
                )
                val itemState = updateItemStates[app.packageName.lowercase(Locale.ROOT)]
                    ?.takeIf { it.versionCode == app.latest.versionCode }
                DroidifyAppCard(
                    app = app,
                    installed = installed,
                    isFavorite = FavoritesUtil.isRepoAppFavorite(app, favorites),
                    itemState = itemState,
                    isTvMode = false,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(app) },
                    onInstallClick = { onInstallClick(app) },
                    onChooseApkClick = { isCompat -> onChooseApkClick(app, isCompat) }
                )
            }
        }
    }
}

@Composable
private fun RepoInstalledListOrGrid(
    itemsList: List<Pair<RepoApp, InstalledAppInfo>>,
    favorites: List<FavoriteAppEntry>,
    updateItemStates: Map<String, RepoUpdateItemState>,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    listState: LazyListState,
    gridState: LazyGridState,
    onOpenAppDetail: (RepoApp) -> Unit,
    onActionClick: (RepoApp, InstalledAppInfo) -> Unit,
    onChooseApkClick: (RepoApp, Boolean) -> Unit
) {
    if (isTvMode) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 320.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(itemsList, key = { it.first.key }) { (app, inst) ->
                val itemState = updateItemStates[app.packageName.lowercase(Locale.ROOT)]
                    ?.takeIf { it.versionCode == app.latest.versionCode }
                DroidifyAppCard(
                    app = app,
                    installed = inst,
                    isFavorite = FavoritesUtil.isRepoAppFavorite(app, favorites),
                    itemState = itemState,
                    isTvMode = true,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(app) },
                    onInstallClick = { onActionClick(app, inst) },
                    onChooseApkClick = { isCompat -> onChooseApkClick(app, isCompat) }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(itemsList, key = { it.first.key }) { (app, inst) ->
                val itemState = updateItemStates[app.packageName.lowercase(Locale.ROOT)]
                    ?.takeIf { it.versionCode == app.latest.versionCode }
                DroidifyAppCard(
                    app = app,
                    installed = inst,
                    isFavorite = FavoritesUtil.isRepoAppFavorite(app, favorites),
                    itemState = itemState,
                    isTvMode = false,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(app) },
                    onInstallClick = { onActionClick(app, inst) },
                    onChooseApkClick = { isCompat -> onChooseApkClick(app, isCompat) }
                )
            }
        }
    }
}

@Composable
private fun RepoUpdatesListOrGrid(
    updates: List<RepoUpdateCandidate>,
    updateItemStates: Map<String, RepoUpdateItemState>,
    batchState: com.example.model.RepoBatchUpdateState,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    listState: LazyListState,
    gridState: LazyGridState,
    onOpenAppDetail: (RepoApp) -> Unit,
    onUpdateSingle: (RepoUpdateCandidate) -> Unit,
    onChooseApk: (RepoUpdateCandidate) -> Unit
) {
    val contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 150.dp)
    if (isTvMode) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 320.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(updates, key = { it.repoApp.key }) { cand ->
                val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
                val itemState = updateItemStates[pkgLower]
                    ?.takeIf { it.versionCode == cand.repoApp.latest.versionCode }
                DroidifyUpdateCard(
                    candidate = cand,
                    itemState = itemState,
                    batchState = batchState,
                    isTvMode = true,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(cand.repoApp) },
                    onUpdateClick = { onUpdateSingle(cand) },
                    onChooseApkClick = { onChooseApk(cand) }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(updates, key = { it.repoApp.key }) { cand ->
                val pkgLower = cand.repoApp.packageName.lowercase(Locale.ROOT)
                val itemState = updateItemStates[pkgLower]
                    ?.takeIf { it.versionCode == cand.repoApp.latest.versionCode }
                DroidifyUpdateCard(
                    candidate = cand,
                    itemState = itemState,
                    batchState = batchState,
                    isTvMode = false,
                    imageLoader = imageLoader,
                    onClick = { onOpenAppDetail(cand.repoApp) },
                    onUpdateClick = { onUpdateSingle(cand) },
                    onChooseApkClick = { onChooseApk(cand) }
                )
            }
        }
    }
}

@Composable
private fun DroidifyAppCard(
    app: RepoApp,
    installed: InstalledAppInfo?,
    isFavorite: Boolean,
    itemState: RepoUpdateItemState? = null,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onInstallClick: () -> Unit,
    onChooseApkClick: (Boolean) -> Unit = {}
) {
    val hasUpdate = installed != null && RepoVersionCompareUtil.isVersionNewer(
        candidate = app.latest,
        installed = installed,
        isGitHubSource = app.isGitHubSource
    )
    val isSignatureCompatible = if (installed != null) {
        RepoSignatureUtil.checkSignatureCompatibility(
            installed = installed,
            candidateApp = app,
            candidateVersion = app.latest,
            resolvedOriginId = installed.installedOriginRepoId,
            resolvedOriginName = installed.installedOriginRepoName
        ).first
    } else {
        true
    }
    val isDownloaded = itemState?.status == RepoUpdateDownloadStatus.DOWNLOADED
    val isDownloading = itemState?.status == RepoUpdateDownloadStatus.DOWNLOADING
    val isInstalling = itemState?.status == RepoUpdateDownloadStatus.INSTALLING
    val dateLabel = remember(app.lastUpdatedMillis) {
        if (app.lastUpdatedMillis > 0L) {
            SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(app.lastUpdatedMillis))
        } else "—"
    }

    TvAdaptiveCard(
        onClick = onClick,
        isTvMode = isTvMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_app_card_${app.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StoreAppIcon(
                name = app.name,
                iconUrl = app.iconUrl,
                fallbackIconUrl = app.fallbackIconUrl,
                imageLoader = imageLoader,
                size = if (isTvMode) 58.dp else 52.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Favorita",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (app.summary.isNotBlank()) {
                    Text(
                        text = app.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(5.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        StatusPill(
                            text = app.repoName,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    item {
                        StatusPill(
                            text = "v${app.latest.versionName} · ${SdkVersionUtil.formatFileSize(app.latest.sizeBytes)}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        StatusPill(
                            text = dateLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isSignatureCompatible && installed != null) {
                        item {
                            val originTxt = installed.installedOriginRepoName.takeIf { it.isNotBlank() }
                            StatusPill(
                                text = if (originTxt != null) "Firma: $originTxt" else "Firma incompatible",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    } else if (isDownloaded) {
                        item {
                            StatusPill(
                                text = "APK descargado",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    } else if (hasUpdate) {
                        item {
                            StatusPill(
                                text = "Actualizar",
                                containerColor = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                contentColor = Color(0xFFF59E0B)
                            )
                        }
                    } else if (installed != null) {
                        item {
                            StatusPill(
                                text = "Instalada",
                                containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                contentColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
            if ((hasUpdate && isSignatureCompatible) || installed == null) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onInstallClick,
                    enabled = !isDownloading && !isInstalling && isSignatureCompatible,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDownloaded) {
                            MaterialTheme.colorScheme.tertiary
                        } else if (hasUpdate) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (isDownloaded) {
                            MaterialTheme.colorScheme.onTertiary
                        } else if (hasUpdate) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    ),
                    modifier = Modifier.testTag("repo_quick_install_${app.packageName}")
                ) {
                    Icon(
                        imageVector = when {
                            isDownloaded || isInstalling -> Icons.Default.InstallMobile
                            hasUpdate -> Icons.Default.Update
                            else -> Icons.Default.Download
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            isDownloading -> "${itemState?.progressPercent ?: 0}%"
                            isInstalling -> "Instalando…"
                            isDownloaded -> "Instalar"
                            hasUpdate -> "Actualizar"
                            else -> "Instalar"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (!isSignatureCompatible || app.hasMultipleApkOptions) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { onChooseApkClick(isSignatureCompatible) },
                    enabled = !isDownloading && !isInstalling,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("repo_explore_choose_apk_${app.packageName}")
                ) {
                    Text(
                        text = "Elegir APK",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DroidifyUpdateCard(
    candidate: RepoUpdateCandidate,
    itemState: RepoUpdateItemState?,
    batchState: com.example.model.RepoBatchUpdateState,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onChooseApkClick: () -> Unit = {}
) {
    val app = candidate.repoApp
    val inst = candidate.installedApp
    val isCompatible = candidate.isSignatureCompatible
    val status = itemState?.status ?: RepoUpdateDownloadStatus.PENDING
    val isDownloading = status == RepoUpdateDownloadStatus.DOWNLOADING
    val isDownloaded = status == RepoUpdateDownloadStatus.DOWNLOADED
    val isInstalling = status == RepoUpdateDownloadStatus.INSTALLING
    val isError = status == RepoUpdateDownloadStatus.ERROR
    val isButtonEnabled = isCompatible &&
        !isDownloading &&
        !isInstalling &&
        !(batchState.isRunning && batchState.phase == RepoBatchPhase.INSTALLING)

    TvAdaptiveCard(
        onClick = onClick,
        isTvMode = isTvMode,
        selected = isDownloaded || isInstalling,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_update_card_${app.packageName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StoreAppIcon(
                    name = app.name,
                    iconUrl = app.iconUrl,
                    fallbackIconUrl = app.fallbackIconUrl,
                    imageLoader = imageLoader,
                    size = if (isTvMode) 56.dp else 50.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "v${inst.versionName} → v${app.latest.versionName} · ${SdkVersionUtil.formatFileSize(app.latest.sizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCompatible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPill(
                            text = app.repoName,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (candidate.installedOriginRepoName.isNotBlank()) {
                            StatusPill(
                                text = "Instalada desde ${candidate.installedOriginRepoName}",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.testTag("repo_update_origin_pill_${app.packageName}")
                            )
                        }
                        if (!isCompatible) {
                            StatusPill(
                                text = "Firma incompatible",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("repo_update_incompatible_badge_${app.packageName}")
                            )
                        } else when (status) {
                            RepoUpdateDownloadStatus.DOWNLOADING -> {
                                val pctLabel = if ((itemState?.totalBytes ?: 0L) > 0L) {
                                    "Descargando ${itemState?.progressPercent ?: 0}%"
                                } else {
                                    "Descargando…"
                                }
                                StatusPill(
                                    text = pctLabel,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("repo_update_status_downloading_${app.packageName}")
                                )
                            }
                            RepoUpdateDownloadStatus.DOWNLOADED -> {
                                StatusPill(
                                    text = "APK descargado",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.testTag("repo_update_downloaded_badge_${app.packageName}")
                                )
                            }
                            RepoUpdateDownloadStatus.INSTALLING -> {
                                StatusPill(
                                    text = "Instalando…",
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("repo_update_status_installing_${app.packageName}")
                                )
                            }
                            RepoUpdateDownloadStatus.ERROR -> {
                                StatusPill(
                                    text = "Error",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("repo_update_status_error_${app.packageName}")
                                )
                            }
                            RepoUpdateDownloadStatus.PENDING -> {
                                StatusPill(
                                    text = "Pendiente",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("repo_update_status_pending_${app.packageName}")
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onUpdateClick,
                    enabled = isButtonEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            !isCompatible -> MaterialTheme.colorScheme.errorContainer
                            isDownloaded -> MaterialTheme.colorScheme.tertiary
                            isError -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        },
                        contentColor = when {
                            !isCompatible -> MaterialTheme.colorScheme.onErrorContainer
                            isDownloaded -> MaterialTheme.colorScheme.onTertiary
                            isError -> MaterialTheme.colorScheme.onError
                            else -> MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("repo_update_action_button_${app.packageName}")
                ) {
                    Icon(
                        imageVector = when {
                            !isCompatible -> Icons.Default.Close
                            isDownloaded || isInstalling -> Icons.Default.InstallMobile
                            isDownloading -> Icons.Default.Download
                            else -> Icons.Default.Update
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            !isCompatible -> "Firma distinta"
                            status == RepoUpdateDownloadStatus.DOWNLOADING -> "${itemState?.progressPercent ?: 0}%"
                            status == RepoUpdateDownloadStatus.DOWNLOADED -> "Instalar"
                            status == RepoUpdateDownloadStatus.INSTALLING -> "Instalando…"
                            status == RepoUpdateDownloadStatus.ERROR -> "Reintentar"
                            else -> "Actualizar"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isCompatible && candidate.incompatibilityReason.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = candidate.incompatibilityReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("repo_update_incompatible_reason_${app.packageName}")
                )
            }
            if (!isCompatible || app.hasMultipleApkOptions) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onChooseApkClick,
                        enabled = !isDownloading && !isInstalling,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("repo_update_choose_apk_${app.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (!isCompatible) "Elegir APK para descargar" else "Elegir APK (${app.allSelectableApkChoices.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (isDownloading) {
                Spacer(Modifier.height(8.dp))
                val fraction = itemState?.progressFraction ?: -1f
                if (fraction >= 0f) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }
            } else if (isInstalling) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            } else if (isError && !itemState?.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = itemState?.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RepoEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    primaryButtonLabel: String?,
    onPrimaryClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(54.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryButtonLabel != null) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onPrimaryClick) {
                    Text(primaryButtonLabel)
                }
            }
        }
    }
}
