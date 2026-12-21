package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.InstalledAppInfo
import com.example.model.InstalledFilterMode
import com.example.model.InstalledFilterSortUtil
import com.example.model.InstalledStoreStatus
import com.example.model.SdkVersionUtil
import com.example.model.SortMode
import com.example.ui.MainUiState
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.ListScrollEdgeButtons
import com.example.ui.components.SortPickerButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TvAdaptiveButton
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.components.TvAdaptiveOutlinedButton
import com.example.ui.components.TvAdaptiveOutlinedTextField
import com.example.ui.components.UsageStatsPermissionBanner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InstalledAppsScreen(
    uiState: MainUiState,
    isTvMode: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    onSearchChange: (String) -> Unit,
    onSortChange: (SortMode) -> Unit,
    onFilterChange: (InstalledFilterMode) -> Unit,
    onGrantUsageStats: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onBackupSelected: () -> Unit,
    onUninstallSelected: () -> Unit,
    onCancelUninstallMode: () -> Unit,
    onShareSingleApp: (InstalledAppInfo) -> Unit,
    onShareSelected: () -> Unit,
    onCancelShareMode: () -> Unit,
    onOpenAppDetail: (InstalledAppInfo) -> Unit = {},
    onLaunchApp: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val storeMarkdownLookup = remember(uiState.storeApps) {
        InstalledFilterSortUtil.buildStoreMarkdownLookup(uiState.storeApps)
    }

    val filteredAndSortedApps = remember(
        uiState.installedApps,
        uiState.installedSearchQuery,
        uiState.installedFilterMode,
        uiState.settings.installedSortMode,
        storeMarkdownLookup
    ) {
        InstalledFilterSortUtil.filterAndSort(
            installedApps = uiState.installedApps,
            storeMarkdownLookup = storeMarkdownLookup,
            searchQuery = uiState.installedSearchQuery,
            filterMode = uiState.installedFilterMode,
            sortMode = uiState.settings.installedSortMode
        )
    }

    val showCachePermissionPrompt = !uiState.hasUsageStatsPermission &&
        (uiState.settings.installedSortMode == SortMode.CACHE_DESC ||
            uiState.settings.installedSortMode == SortMode.CACHE_ASC)

    val showBottomActionBar = uiState.isUninstallMode || uiState.isShareMode || uiState.selectedPackages.isNotEmpty()
    val selectedCount = uiState.selectedPackages.size
    val searchFocus = remember { FocusRequester() }
    val sortFocus = remember { FocusRequester() }
    val topPrimaryFocus = remember { FocusRequester() }
    val bottomCancelFocus = remember { FocusRequester() }
    val bottomPrimaryFocus = remember { FocusRequester() }
    val bottomShareInlineFocus = remember { FocusRequester() }
    val bottomDeleteInlineFocus = remember { FocusRequester() }
    val currentIsOpenAppMode by rememberUpdatedState(uiState.isOpenAppMode)
    val currentOnLaunchApp by rememberUpdatedState(onLaunchApp)
    val currentOnOpenAppDetail by rememberUpdatedState(onOpenAppDetail)
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isTvMode) 4.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aplicaciones instaladas",
                        style = if (isTvMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = when {
                            uiState.isOpenAppMode -> "Modo Abrir activo: pulsa el área de una app para abrirla (☑ para multiselección)"
                            uiState.isUninstallMode -> "Modo desinstalación: marca con ☑ las apps y pulsa Desinstalar"
                            uiState.isShareMode -> "Modo compartir: marca con ☑ varias apps para compartir sus APK"
                            else -> "${filteredAndSortedApps.size} apps · Toca una app para ver detalles o usa ☑ para Backup/Borrar"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = if (isTvMode) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        color = when {
                            uiState.isOpenAppMode -> MaterialTheme.colorScheme.primary
                            uiState.isUninstallMode -> MaterialTheme.colorScheme.error
                            uiState.isShareMode -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(Modifier.width(8.dp))
                TvAdaptiveOutlinedButton(
                    onClick = { onSelectAllVisible(filteredAndSortedApps.map { it.packageName }) },
                    isTvMode = isTvMode,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("installed_select_all_btn")
                ) {
                    Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Todo", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(if (isTvMode) 4.dp else 8.dp))

            if (isTvMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvAdaptiveOutlinedTextField(
                        value = uiState.installedSearchQuery,
                        onValueChange = onSearchChange,
                        label = "Buscar apps instaladas",
                        placeholder = "Nombre o paquete...",
                        isTvMode = true,
                        imeAction = ImeAction.Search,
                        isFinalField = true,
                        focusRequester = searchFocus,
                        nextFocusRequester = sortFocus,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        testTagName = "installed_search_input",
                        modifier = Modifier.weight(1f)
                    )
                    SortPickerButton(
                        currentSort = uiState.settings.installedSortMode,
                        onSelectSort = onSortChange,
                        isTvMode = true,
                        modifier = Modifier
                            .focusRequester(sortFocus)
                            .focusProperties { left = searchFocus }
                            .testTag("installed_sort_button")
                    )
                }
            } else {
                TvAdaptiveOutlinedTextField(
                    value = uiState.installedSearchQuery,
                    onValueChange = onSearchChange,
                    label = "Buscar apps instaladas",
                    placeholder = "Buscar app instalada o paquete...",
                    isTvMode = false,
                    imeAction = ImeAction.Search,
                    isFinalField = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    testTagName = "installed_search_input",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SortPickerButton(
                        currentSort = uiState.settings.installedSortMode,
                        onSelectSort = onSortChange,
                        isTvMode = false,
                        modifier = Modifier.testTag("installed_sort_button")
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(InstalledFilterMode.entries) { mode ->
                    val chipInteraction = remember { MutableInteractionSource() }
                    val chipFocused by chipInteraction.collectIsFocusedAsState()
                    val selected = uiState.installedFilterMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(mode) },
                        label = { Text(mode.label) },
                        interactionSource = chipInteraction,
                        border = if (isTvMode && chipFocused) {
                            FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.primary,
                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                                borderWidth = 2.5.dp,
                                selectedBorderWidth = 2.5.dp
                            )
                        } else {
                            FilterChipDefaults.filterChipBorder(enabled = true, selected = selected)
                        },
                        modifier = Modifier.testTag("installed_filter_${mode.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            if (showCachePermissionPrompt) {
                Spacer(Modifier.height(8.dp))
                UsageStatsPermissionBanner(
                    onGrantPermission = onGrantUsageStats,
                    isTvMode = isTvMode
                )
            }

            val showTopActionBanner = isTvMode
            AnimatedVisibility(visible = showTopActionBanner) {
                Column {
                    Spacer(Modifier.height(6.dp))
                    when {
                        uiState.isUninstallMode -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvAdaptiveButton(
                                        onClick = onUninstallSelected,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        modifier = Modifier
                                            .then(if (isTvMode) Modifier.weight(1f) else Modifier)
                                            .focusRequester(topPrimaryFocus)
                                            .testTag("top_uninstall_selected_button")
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Desinstalar ($selectedCount)",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    TvAdaptiveOutlinedButton(
                                        onClick = onCancelUninstallMode,
                                        isTvMode = isTvMode,
                                        modifier = Modifier.testTag("top_exit_uninstall_button")
                                    ) {
                                        Text("Salir", maxLines = 1)
                                    }
                                    if (!isTvMode) {
                                        Spacer(Modifier.weight(1f))
                                    } else {
                                        Text(
                                            text = if (selectedCount == 0) "Marca ☑ abajo" else "$selectedCount marcada(s)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        uiState.isShareMode -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvAdaptiveButton(
                                        onClick = onShareSelected,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                        modifier = Modifier
                                            .then(if (isTvMode) Modifier.weight(1f) else Modifier)
                                            .focusRequester(topPrimaryFocus)
                                            .testTag("top_share_selected_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Compartir ($selectedCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    TvAdaptiveOutlinedButton(
                                        onClick = onCancelShareMode,
                                        isTvMode = isTvMode,
                                        modifier = Modifier.testTag("top_exit_share_button")
                                    ) {
                                        Text("Salir", maxLines = 1)
                                    }
                                    if (!isTvMode) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        else -> {
                            Surface(
                                color = if (selectedCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    width = if (selectedCount > 0) 1.5.dp else 1.dp,
                                    color = if (selectedCount > 0) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvAdaptiveButton(
                                        onClick = onBackupSelected,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(topPrimaryFocus)
                                            .testTag("top_backup_selected_button")
                                    ) {
                                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backup ($selectedCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    TvAdaptiveOutlinedButton(
                                        onClick = onUninstallSelected,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("top_delete_selected_inline_button")
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteForever,
                                            contentDescription = "Borrar seleccionadas",
                                            tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    TvAdaptiveOutlinedButton(
                                        onClick = onShareSelected,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("top_share_selected_inline_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Compartir APK", modifier = Modifier.size(18.dp))
                                    }
                                    TvAdaptiveOutlinedButton(
                                        onClick = onClearSelection,
                                        isTvMode = isTvMode,
                                        enabled = selectedCount > 0,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("top_clear_selection_button")
                                    ) {
                                        Text("Limpiar", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.isLoadingInstalled && uiState.installedApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("Leyendo aplicaciones instaladas…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (filteredAndSortedApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No hay aplicaciones que coincidan con el filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (isTvMode) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 330.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(filteredAndSortedApps, key = { _, app -> app.packageName }) { index, app ->
                        val isTopGridRow = gridState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == index }
                            ?.let { it.row == 0 }
                            ?: (index == 0)
                        val isBottomGridEdge = index == filteredAndSortedApps.lastIndex
                        val canUseTopPrimary = selectedCount > 0 && !uiState.transferProgress.isActive
                        val canUseBottomPrimary = showBottomActionBar && selectedCount > 0 && !uiState.transferProgress.isActive
                        InstalledAppRowCard(
                            app = app,
                            isSelected = app.packageName in uiState.selectedPackages,
                            isUninstallMode = uiState.isUninstallMode,
                            isOpenAppMode = uiState.isOpenAppMode,
                            isTvMode = true,
                            loadIcon = loadIcon,
                            upFocusRequester = if (isTopGridRow && canUseTopPrimary) topPrimaryFocus else null,
                            downFocusRequester = if (isBottomGridEdge && canUseBottomPrimary) bottomPrimaryFocus else null,
                            onToggleSelect = { currentOnToggleSelect(app.packageName) },
                            onClickApp = {
                                if (currentIsOpenAppMode) {
                                    currentOnLaunchApp(app.packageName)
                                } else {
                                    currentOnOpenAppDetail(app)
                                }
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 80.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(filteredAndSortedApps, key = { _, app -> app.packageName }) { _, app ->
                        InstalledAppRowCard(
                            app = app,
                            isSelected = app.packageName in uiState.selectedPackages,
                            isUninstallMode = uiState.isUninstallMode,
                            isOpenAppMode = uiState.isOpenAppMode,
                            isTvMode = false,
                            loadIcon = loadIcon,
                            onToggleSelect = { currentOnToggleSelect(app.packageName) },
                            onClickApp = {
                                if (currentIsOpenAppMode) {
                                    currentOnLaunchApp(app.packageName)
                                } else {
                                    currentOnOpenAppDetail(app)
                                }
                            }
                        )
                    }
                }
            }

            ListScrollEdgeButtons(
                totalItems = filteredAndSortedApps.size,
                listState = listState,
                gridState = gridState,
                isTvMode = isTvMode,
                tagPrefix = "installed"
            )
        }

        // Non-overlapping bottom action bar (sits below the weight(1f) grid/list so D-pad Down cleanly reaches it)
        AnimatedVisibility(visible = showBottomActionBar) {
            Surface(
                color = if (uiState.isUninstallMode) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvAdaptiveIconButton(
                        onClick = {
                            when {
                                uiState.isUninstallMode -> onCancelUninstallMode()
                                uiState.isShareMode -> onCancelShareMode()
                                else -> onClearSelection()
                            }
                        },
                        isTvMode = isTvMode,
                        modifier = Modifier
                            .focusRequester(bottomCancelFocus)
                            .focusProperties {
                                right = when {
                                    uiState.isUninstallMode && selectedCount > 0 -> bottomPrimaryFocus
                                    uiState.isShareMode && selectedCount > 0 -> bottomPrimaryFocus
                                    !uiState.isUninstallMode && !uiState.isShareMode -> bottomDeleteInlineFocus
                                    else -> FocusRequester.Default
                                }
                            }
                            .testTag("bottom_cancel_selection_button")
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Cancelar selección")
                    }
                    Text(
                        text = if (uiState.isShareMode && selectedCount == 0) {
                            "Marca ☑ para compartir"
                        } else {
                            "$selectedCount selec."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    when {
                        uiState.isUninstallMode -> {
                            TvAdaptiveButton(
                                onClick = onUninstallSelected,
                                isTvMode = isTvMode,
                                enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .focusRequester(bottomPrimaryFocus)
                                    .focusProperties { left = bottomCancelFocus }
                                    .testTag("uninstall_selected_button")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Desinstalar ($selectedCount)", fontWeight = FontWeight.Bold)
                            }
                        }
                        uiState.isShareMode -> {
                            TvAdaptiveButton(
                                onClick = onShareSelected,
                                isTvMode = isTvMode,
                                enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                modifier = Modifier
                                    .focusRequester(bottomPrimaryFocus)
                                    .focusProperties { left = bottomCancelFocus }
                                    .testTag("share_selected_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Compartir ($selectedCount)", fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvAdaptiveOutlinedButton(
                                    onClick = onUninstallSelected,
                                    isTvMode = isTvMode,
                                    enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .focusRequester(bottomDeleteInlineFocus)
                                        .focusProperties {
                                            left = bottomCancelFocus
                                            right = bottomShareInlineFocus
                                        }
                                        .testTag("delete_selected_inline_button")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteForever,
                                        contentDescription = "Borrar seleccionadas",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                TvAdaptiveOutlinedButton(
                                    onClick = onShareSelected,
                                    isTvMode = isTvMode,
                                    enabled = selectedCount > 0 && !uiState.transferProgress.isActive,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .focusRequester(bottomShareInlineFocus)
                                        .focusProperties {
                                            left = bottomDeleteInlineFocus
                                            right = bottomPrimaryFocus
                                        }
                                        .testTag("share_selected_inline_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Compartir APK", modifier = Modifier.size(18.dp))
                                }
                                TvAdaptiveButton(
                                    onClick = onBackupSelected,
                                    isTvMode = isTvMode,
                                    enabled = !uiState.transferProgress.isActive,
                                    modifier = Modifier
                                        .focusRequester(bottomPrimaryFocus)
                                        .focusProperties { left = bottomShareInlineFocus }
                                        .testTag("backup_selected_button")
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Backup", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledAppRowCard(
    app: InstalledAppInfo,
    isSelected: Boolean,
    isUninstallMode: Boolean,
    isOpenAppMode: Boolean,
    isTvMode: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onToggleSelect: () -> Unit,
    onClickApp: () -> Unit
) {
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val currentOnClickApp by rememberUpdatedState(onClickApp)
    val dateText = remember(app.lastUpdateTime) {
        if (app.lastUpdateTime > 0L) {
            SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(app.lastUpdateTime))
        } else "—"
    }

    val checkboxFocus = remember { FocusRequester() }
    val cardAreaFocus = remember { FocusRequester() }
    val checkboxInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val isCheckboxFocused by checkboxInteraction.collectIsFocusedAsState()
    val isCardFocused by cardInteraction.collectIsFocusedAsState()
    val isAnyFocused = isCheckboxFocused || isCardFocused

    val scale by animateFloatAsState(
        targetValue = if (isTvMode && isAnyFocused) 1.025f else 1f,
        animationSpec = spring(),
        label = "installed_card_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isAnyFocused -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            isOpenAppMode -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "installed_card_border"
    )
    val borderWidth = if (isAnyFocused) 2.5.dp else if (isSelected) 1.5.dp else 1.dp
    val baseContainer = if (isUninstallMode && isSelected) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
    } else if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = baseContainer,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = if (isAnyFocused) 6.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isTvMode && isCheckboxFocused) {
                            Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        } else Modifier
                    )
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { currentOnToggleSelect() },
                    interactionSource = checkboxInteraction,
                    modifier = Modifier
                        .focusRequester(checkboxFocus)
                        .focusProperties {
                            right = cardAreaFocus
                            if (upFocusRequester != null) up = upFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                        .testTag("installed_checkbox_${app.packageName}")
                )
            }

            Spacer(Modifier.width(2.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = ripple(),
                        onClick = { currentOnClickApp() }
                    )
                    .focusRequester(cardAreaFocus)
                    .focusProperties {
                        left = checkboxFocus
                        if (upFocusRequester != null) up = upFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("installed_app_card_${app.packageName}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InstalledAppIcon(
                    packageName = app.packageName,
                    appName = app.appName,
                    loadIcon = loadIcon,
                    size = if (isTvMode) 54.dp else 48.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val cacheSuffix = if (app.cacheSizeBytes > 0L) {
                        " · Caché: ${SdkVersionUtil.formatFileSize(app.cacheSizeBytes)}"
                    } else ""
                    Text(
                        text = "v${app.versionName} · ${SdkVersionUtil.formatFileSize(app.apkSizeBytes)} · $dateText$cacheSuffix",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = SdkVersionUtil.formatMinSdk(app.minSdk),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when (app.storeStatus) {
                            InstalledStoreStatus.BACKED_UP_SAME_VERSION -> {
                                StatusPill(
                                    text = "Backup hecho",
                                    containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                    contentColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            InstalledStoreStatus.UPDATE_AVAILABLE_FOR_STORE -> {
                                StatusPill(
                                    text = "Nueva versión (tienda: ${app.storeLatestVersionLabel ?: "?"})",
                                    containerColor = Color(0xFFF59E0B).copy(alpha = 0.2f),
                                    contentColor = Color(0xFFF59E0B)
                                )
                            }
                            InstalledStoreStatus.NOT_IN_STORE -> {
                                StatusPill(
                                    text = "Sin backup",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (app.storeStatus == InstalledStoreStatus.BACKED_UP_SAME_VERSION && !isUninstallMode) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Backup al día",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
