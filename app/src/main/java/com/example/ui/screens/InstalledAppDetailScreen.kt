package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ExternalAppStore
import com.example.model.InstalledAppInfo
import com.example.model.InstalledAppPermission
import com.example.model.InstalledStoreStatus
import com.example.model.SdkVersionUtil
import com.example.model.StoreApp
import com.example.model.TransferProgress
import com.example.model.UiFormFactorMode
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.MarkdownText
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBanner
import com.example.ui.components.TvAdaptiveButton
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.components.TvAdaptiveOutlinedButton
import com.example.ui.components.horizontalAppSwipe
import com.example.ui.components.rememberIsTvMode
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InstalledAppDetailScreen(
    app: InstalledAppInfo,
    matchedStoreApp: StoreApp? = null,
    permissions: List<InstalledAppPermission> = emptyList(),
    installedExternalStores: Set<ExternalAppStore> = emptySet(),
    transferProgress: TransferProgress,
    loadIcon: suspend (String) -> ImageBitmap?,
    hasPreviousApp: Boolean = false,
    hasNextApp: Boolean = false,
    isFavorite: Boolean = false,
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onPreviousApp: () -> Unit = {},
    onNextApp: () -> Unit = {},
    onLaunchApp: (String) -> Unit,
    onShareApp: (InstalledAppInfo) -> Unit,
    onBackupApp: (InstalledAppInfo) -> Unit,
    onUninstallApp: (String) -> Unit,
    onOpenAppSystemInfo: (String) -> Unit = {},
    onOpenInStore: (String, ExternalAppStore) -> Unit = { _, _ -> },
    onCancelTransfer: () -> Unit,
    snackbarHost: @Composable () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var showStoreSelectorMenu by remember(app.packageName) { mutableStateOf(false) }
    var permissionsExpanded by remember(app.packageName) { mutableStateOf(true) }

    val updatedText = remember(app.lastUpdateTime) {
        if (app.lastUpdateTime > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(app.lastUpdateTime))
        } else "—"
    }

    Scaffold(
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = app.appName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    TvAdaptiveIconButton(
                        onClick = onBack,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("installed_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a Instaladas"
                        )
                    }
                },
                actions = {
                    TvAdaptiveIconButton(
                        onClick = onToggleFavorite,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("installed_detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                            tint = if (isFavorite) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TvAdaptiveIconButton(
                        onClick = onPreviousApp,
                        isTvMode = isTvMode,
                        enabled = hasPreviousApp,
                        modifier = Modifier.testTag("installed_detail_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Aplicación anterior"
                        )
                    }
                    TvAdaptiveIconButton(
                        onClick = onNextApp,
                        isTvMode = isTvMode,
                        enabled = hasNextApp,
                        modifier = Modifier.testTag("installed_detail_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Aplicación siguiente"
                        )
                    }
                    TvAdaptiveIconButton(
                        onClick = { onShareApp(app) },
                        isTvMode = isTvMode,
                        enabled = !transferProgress.isActive,
                        modifier = Modifier.testTag("installed_detail_share_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir APK"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val scrollState = rememberScrollState()
        LaunchedEffect(app.packageName) {
            scrollState.scrollTo(0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TransferProgressBanner(
                progress = transferProgress,
                onCancel = onCancelTransfer
            )

            // Header Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("installed_detail_header_card")
                    .horizontalAppSwipe(
                        hasPreviousApp = hasPreviousApp,
                        hasNextApp = hasNextApp,
                        onPreviousApp = onPreviousApp,
                        onNextApp = onNextApp
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InstalledAppIcon(
                            packageName = app.packageName,
                            appName = app.appName,
                            loadIcon = loadIcon,
                            size = 80.dp,
                            cornerRadius = 20.dp
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = "v${app.versionName}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                StatusPill(
                                    text = SdkVersionUtil.formatMinSdk(app.minSdk),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (app.installedOriginRepoName.isNotBlank()) {
                                    StatusPill(
                                        text = "Repo: ${app.installedOriginRepoName}",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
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
                                if (app.isSystemApp) {
                                    StatusPill(
                                        text = "Sistema",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TvAdaptiveButton(
                            onClick = { onLaunchApp(app.packageName) },
                            isTvMode = isTvMode,
                            modifier = Modifier.testTag("installed_detail_open_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Abrir", fontWeight = FontWeight.Bold)
                        }

                        TvAdaptiveOutlinedButton(
                            onClick = { onShareApp(app) },
                            isTvMode = isTvMode,
                            enabled = !transferProgress.isActive,
                            modifier = Modifier.testTag("installed_detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Compartir")
                        }

                        TvAdaptiveOutlinedButton(
                            onClick = { onBackupApp(app) },
                            isTvMode = isTvMode,
                            enabled = !transferProgress.isActive,
                            modifier = Modifier.testTag("installed_detail_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Backup")
                        }

                        if (!app.isSystemApp) {
                            TvAdaptiveOutlinedButton(
                                onClick = { onUninstallApp(app.packageName) },
                                isTvMode = isTvMode,
                                modifier = Modifier.testTag("installed_detail_uninstall_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Desinstalar",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvAdaptiveOutlinedButton(
                                onClick = { onOpenAppSystemInfo(app.packageName) },
                                isTvMode = isTvMode,
                                modifier = Modifier.testTag("installed_detail_sysinfo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Info sistema")
                            }

                            Box {
                                TvAdaptiveOutlinedButton(
                                    onClick = { showStoreSelectorMenu = true },
                                    isTvMode = isTvMode,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("installed_detail_store_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = "Abrir en tienda externa",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showStoreSelectorMenu,
                                    onDismissRequest = { showStoreSelectorMenu = false }
                                ) {
                                    ExternalAppStore.entries.forEach { store ->
                                        val isClientInstalled = store in installedExternalStores
                                        val supportingLabel = when {
                                            isClientInstalled -> "App instalada"
                                            store.webUrlTemplate != null && store.targetPackages.isNotEmpty() -> "App / Web"
                                            store.targetPackages.isNotEmpty() -> "Requiere app instalada"
                                            else -> store.subtitle
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = store.label,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = supportingLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Storefront,
                                                    contentDescription = null,
                                                    tint = if (isClientInstalled) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            onClick = {
                                                showStoreSelectorMenu = false
                                                onOpenInStore(app.packageName, store)
                                            },
                                            modifier = Modifier.testTag("external_store_option_${store.name.lowercase(Locale.ROOT)}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick metrics card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InstalledMetricColumn(label = "Versión", value = "v${app.versionName}")
                    InstalledMetricColumn(label = "APK", value = SdkVersionUtil.formatFileSize(app.apkSizeBytes))
                    InstalledMetricColumn(
                        label = "Caché",
                        value = if (app.cacheSizeBytes > 0L) SdkVersionUtil.formatFileSize(app.cacheSizeBytes) else "—"
                    )
                    InstalledMetricColumn(label = "Actualizada", value = updatedText)
                }
            }

            // Technical details card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Información del paquete",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    HorizontalDivider()
                    InstalledDetailRow("Paquete", app.packageName, monospace = true)
                    InstalledDetailRow("Código de versión", app.versionCode.toString(), monospace = true)
                    InstalledDetailRow(
                        "SDK mínimo",
                        if (app.minSdk > 0) "${SdkVersionUtil.formatMinSdk(app.minSdk)} (API ${app.minSdk})" else "—"
                    )
                    InstalledDetailRow(
                        "SDK objetivo",
                        if (app.targetSdk > 0) "API ${app.targetSdk}" else "—"
                    )
                    InstalledDetailRow(
                        "Tipo",
                        if (app.isSystemApp) "Aplicación del sistema" else "Aplicación de usuario"
                    )
                    InstalledDetailRow("Ruta APK", app.apkPath, monospace = true)
                    if (app.matchedStoreAppName != null) {
                        InstalledDetailRow("En wdStore", app.matchedStoreAppName)
                    }
                }
            }

            // Linked wdStore markdown description if available
            val storeMd = matchedStoreApp?.markdownText
            if (!storeMd.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Notas de wdStore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        HorizontalDivider()
                        MarkdownText(markdown = storeMd)
                    }
                }
            }

            // Permissions section at the bottom ("Permisos")
            val grantedCount = remember(permissions) { permissions.count { it.isGranted } }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("installed_detail_permissions_section")
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = permissions.isNotEmpty()) {
                                permissionsExpanded = !permissionsExpanded
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Permisos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (permissions.isNotEmpty()) {
                            StatusPill(
                                text = "$grantedCount/${permissions.size}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = if (permissionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (permissionsExpanded) "Ocultar permisos" else "Mostrar permisos"
                            )
                        }
                    }

                    if (permissions.isEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Esta aplicación no declara permisos especiales.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        AnimatedVisibility(visible = permissionsExpanded) {
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                permissions.forEachIndexed { idx, perm ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = perm.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = perm.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = if (perm.isGranted) "Concedido" else "No concedido",
                                            containerColor = if (perm.isGranted) {
                                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            contentColor = if (perm.isGranted) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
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
private fun InstalledMetricColumn(label: String, value: String) {
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InstalledDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily
        )
    }
}
