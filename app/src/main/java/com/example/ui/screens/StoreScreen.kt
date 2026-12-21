package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.model.FavoritesUtil
import com.example.model.InstalledAppInfo
import com.example.model.InstalledStoreStatus
import com.example.model.SdkVersionUtil
import com.example.model.SortMode
import com.example.model.StoreApp
import com.example.model.StoreFilterMode
import com.example.model.StoreFilterSortUtil
import com.example.model.StoreVersion
import com.example.model.UpdateCandidate
import com.example.ui.MainUiState
import com.example.ui.components.ListScrollEdgeButtons
import com.example.ui.components.SortPickerButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StoreAppIcon
import com.example.ui.components.TvAdaptiveCard
import com.example.ui.components.TvAdaptiveOutlinedTextField
import com.example.ui.components.UsageStatsPermissionBanner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StoreScreen(
    uiState: MainUiState,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    onSearchChange: (String) -> Unit,
    onSortChange: (SortMode) -> Unit,
    onFilterChange: (StoreFilterMode) -> Unit,
    onGrantUsageStats: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickLocalApk: () -> Unit,
    onOpenAppDetail: (StoreApp) -> Unit,
    onInstallLatest: (StoreApp, StoreVersion) -> Unit,
    onUploadUpdateCandidate: (UpdateCandidate) -> Unit,
    modifier: Modifier = Modifier
) {
    val favoritesCount = remember(uiState.storeApps, uiState.favorites) {
        uiState.storeApps.count { FavoritesUtil.isStoreAppFavorite(it, uiState.favorites) }
    }

    val storeItemsWithMatches = remember(
        uiState.storeApps,
        uiState.installedApps,
        uiState.updateCandidates,
        uiState.favorites,
        uiState.storeSearchQuery,
        uiState.settings.storeSortMode,
        uiState.storeFilterMode
    ) {
        StoreFilterSortUtil.filterAndSort(
            storeApps = uiState.storeApps,
            installedApps = uiState.installedApps,
            updateCandidates = uiState.updateCandidates,
            favorites = uiState.favorites,
            searchQuery = uiState.storeSearchQuery,
            filterMode = uiState.storeFilterMode,
            sortMode = uiState.settings.storeSortMode
        )
    }

    val showUpdatesBanner = uiState.updateCandidates.isNotEmpty() &&
        uiState.storeFilterMode != StoreFilterMode.FAVORITES

    val showCachePermissionPrompt = !uiState.hasUsageStatsPermission &&
        (uiState.settings.storeSortMode == SortMode.CACHE_DESC || uiState.settings.storeSortMode == SortMode.CACHE_ASC)

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "wdStore (WebDAV)",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    val totalVersions = remember(uiState.storeApps) {
                        uiState.storeApps.sumOf { it.versions.size }
                    }
                    val totalServerBytes = remember(uiState.storeApps) {
                        uiState.storeApps.sumOf { app -> app.versions.sumOf { it.sizeBytes } }
                    }
                    val totalSizeLabel = remember(totalServerBytes) {
                        if (totalServerBytes > 0L) SdkVersionUtil.formatFileSize(totalServerBytes) else "0 MB"
                    }
                    Text(
                        text = "${storeItemsWithMatches.size} mostradas · ${uiState.storeApps.size} apps · $totalVersions versiones · $totalSizeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onPickLocalApk,
                    modifier = Modifier.testTag("store_upload_local_apk_btn")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Subir APK")
                }
            }

            Spacer(Modifier.height(10.dp))

            TvAdaptiveOutlinedTextField(
                value = uiState.storeSearchQuery,
                onValueChange = onSearchChange,
                label = "Buscar en wdStore",
                placeholder = "Buscar en la tienda o descripción .md...",
                isTvMode = isTvMode,
                imeAction = ImeAction.Search,
                isFinalField = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                testTagName = "store_search_input",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SortPickerButton(
                    currentSort = uiState.settings.storeSortMode,
                    onSelectSort = onSortChange,
                    isTvMode = isTvMode,
                    modifier = Modifier.testTag("store_sort_button")
                )
            }

            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StoreFilterMode.entries) { mode ->
                    val label = when {
                        mode == StoreFilterMode.UPDATES && uiState.updateCandidates.isNotEmpty() ->
                            "${mode.label} (${uiState.updateCandidates.size})"
                        mode == StoreFilterMode.FAVORITES && favoritesCount > 0 ->
                            "${mode.label} ($favoritesCount)"
                        else -> mode.label
                    }
                    FilterChip(
                        selected = uiState.storeFilterMode == mode,
                        onClick = { onFilterChange(mode) },
                        leadingIcon = if (mode == StoreFilterMode.FAVORITES) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = { Text(label) },
                        modifier = Modifier.testTag("store_filter_${mode.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            if (showCachePermissionPrompt) {
                Spacer(Modifier.height(8.dp))
                UsageStatsPermissionBanner(onGrantPermission = onGrantUsageStats)
            }
        }

        AnimatedVisibility(
            visible = uiState.isLoadingStore &&
                (uiState.storeApps.isNotEmpty() || uiState.storeRefreshStatus != null)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_refresh_banner")
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Conectando con servidor WebDAV…",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = uiState.storeRefreshStatus
                                    ?: "Actualizando aplicaciones desde ${uiState.settings.normalizedBaseUrl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                uiState.isLoadingStore && uiState.storeApps.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Sincronizando con ${uiState.settings.normalizedBaseUrl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.storeError != null && uiState.storeApps.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Sin conexión al servidor WebDAV",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = uiState.storeError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = onRefresh) { Text("Reintentar") }
                                OutlinedButton(onClick = onOpenSettings) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Servidor")
                                }
                            }
                        }
                    }
                }

                storeItemsWithMatches.isEmpty() && !showUpdatesBanner -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val isFavoritesFilter = uiState.storeFilterMode == StoreFilterMode.FAVORITES &&
                                uiState.storeSearchQuery.isBlank()
                            Icon(
                                imageVector = if (isFavoritesFilter) Icons.Default.StarBorder else Icons.Default.Android,
                                contentDescription = null,
                                tint = if (isFavoritesFilter) Color(0xFFFACC15) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = when {
                                    isFavoritesFilter -> "Sin aplicaciones favoritas"
                                    uiState.storeSearchQuery.isBlank() && uiState.storeFilterMode == StoreFilterMode.ALL ->
                                        "La tienda está vacía"
                                    else -> "Sin resultados"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when {
                                    isFavoritesFilter ->
                                        "Abre cualquier aplicación y pulsa la estrella ★ para guardarla en favoritos."
                                    uiState.storeSearchQuery.isBlank() && uiState.storeFilterMode == StoreFilterMode.ALL ->
                                        "Haz backup desde la pestaña Instaladas o sube un APK desde tu almacenamiento."
                                    else -> "Prueba con otro filtro o búsqueda."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                isTvMode -> {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (showUpdatesBanner) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                UpdatesAlertCard(
                                    candidates = uiState.updateCandidates,
                                    isTvMode = true,
                                    onUploadCandidate = onUploadUpdateCandidate
                                )
                            }
                        }
                        items(storeItemsWithMatches, key = { it.first.key }) { (app, matched) ->
                            StoreAppCard(
                                app = app,
                                matchedInstalled = matched,
                                isFavorite = FavoritesUtil.isStoreAppFavorite(app, uiState.favorites),
                                isTvMode = true,
                                imageLoader = imageLoader,
                                onCardClick = { onOpenAppDetail(app) },
                                onInstallClick = { onInstallLatest(app, app.latest) }
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (showUpdatesBanner) {
                            item(key = "update_banner") {
                                UpdatesAlertCard(
                                    candidates = uiState.updateCandidates,
                                    isTvMode = false,
                                    onUploadCandidate = onUploadUpdateCandidate
                                )
                            }
                        }
                        items(storeItemsWithMatches, key = { it.first.key }) { (app, matched) ->
                            StoreAppCard(
                                app = app,
                                matchedInstalled = matched,
                                isFavorite = FavoritesUtil.isStoreAppFavorite(app, uiState.favorites),
                                isTvMode = false,
                                imageLoader = imageLoader,
                                onCardClick = { onOpenAppDetail(app) },
                                onInstallClick = { onInstallLatest(app, app.latest) }
                            )
                        }
                    }
                }
            }

            ListScrollEdgeButtons(
                totalItems = storeItemsWithMatches.size + if (showUpdatesBanner) 1 else 0,
                listState = listState,
                gridState = gridState,
                isTvMode = isTvMode,
                tagPrefix = "store"
            )
        }
    }
}

@Composable
private fun UpdatesAlertCard(
    candidates: List<UpdateCandidate>,
    isTvMode: Boolean,
    onUploadCandidate: (UpdateCandidate) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_updates_alert_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${candidates.size} app(s) para actualizar en la tienda",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Toca una aplicación para subir su nueva versión instalada al servidor WebDAV.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(candidates, key = { it.installedApp.packageName }) { cand ->
                    TvAdaptiveCard(
                        onClick = { onUploadCandidate(cand) },
                        isTvMode = isTvMode,
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("update_candidate_${cand.storeApp.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = cand.installedApp.appName,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tienda: ${cand.storeApp.latest.label} → Local: v${cand.installedApp.versionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreAppCard(
    app: StoreApp,
    matchedInstalled: InstalledAppInfo?,
    isFavorite: Boolean,
    isTvMode: Boolean,
    imageLoader: ImageLoader,
    onCardClick: () -> Unit,
    onInstallClick: () -> Unit
) {
    val displayTime = app.latestBackupTimestampMillis
    val dateLabel = remember(displayTime) {
        if (displayTime > 0L) {
            SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()).format(Date(displayTime))
        } else "—"
    }

    TvAdaptiveCard(
        onClick = onCardClick,
        isTvMode = isTvMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_app_card_${app.key}")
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
                imageLoader = imageLoader,
                size = if (isTvMode) 60.dp else 54.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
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
                Spacer(Modifier.height(2.dp))
                val cacheLabel = matchedInstalled?.cacheSizeBytes?.takeIf { it > 0L }?.let {
                    " · Caché: ${SdkVersionUtil.formatFileSize(it)}"
                }.orEmpty()
                Text(
                    text = "v${app.latest.label} · ${SdkVersionUtil.formatFileSize(app.latest.sizeBytes)} · $dateLabel$cacheLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        StatusPill(
                            text = SdkVersionUtil.formatMinSdk(app.minSdk),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (matchedInstalled != null) {
                        item {
                            when (matchedInstalled.storeStatus) {
                                InstalledStoreStatus.BACKED_UP_SAME_VERSION -> {
                                    StatusPill(
                                        text = "Instalada · Backup hecho",
                                        containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                        contentColor = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                InstalledStoreStatus.UPDATE_AVAILABLE_FOR_STORE -> {
                                    StatusPill(
                                        text = "Instalada v${matchedInstalled.versionName}",
                                        containerColor = Color(0xFFF59E0B).copy(alpha = 0.2f),
                                        contentColor = Color(0xFFF59E0B)
                                    )
                                }
                                else -> Unit
                            }
                        }
                    } else {
                        item {
                            StatusPill(
                                text = "No instalada",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onInstallClick,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("install_button_${app.key}")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Instalar", fontWeight = FontWeight.Bold)
            }
        }
    }
}
