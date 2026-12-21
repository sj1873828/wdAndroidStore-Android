package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.model.MoveDestinationOption
import com.example.model.SdkVersionUtil
import com.example.model.StoreApp
import com.example.model.StoreVersion
import com.example.model.TransferProgress
import com.example.model.UiFormFactorMode
import com.example.ui.components.MarkdownText
import com.example.ui.components.StatusPill
import com.example.ui.components.StoreAppIcon
import com.example.ui.components.TransferProgressBanner
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.components.TvAdaptiveOutlinedTextField
import com.example.ui.components.horizontalAppSwipe
import com.example.ui.components.rememberIsTvMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: StoreApp,
    markdownContent: String?,
    isMarkdownLoading: Boolean,
    markdownError: String?,
    transferProgress: TransferProgress,
    moveDestinations: List<MoveDestinationOption>,
    imageLoader: ImageLoader,
    isFavorite: Boolean = false,
    hasPreviousApp: Boolean = false,
    hasNextApp: Boolean = false,
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onPreviousApp: () -> Unit = {},
    onNextApp: () -> Unit = {},
    onInstallVersion: (StoreApp, StoreVersion) -> Unit,
    onShareVersion: (StoreApp, StoreVersion) -> Unit,
    onMoveOrCopyApp: (app: StoreApp, destServerId: String, destRootUrl: String, copyOnly: Boolean) -> Unit,
    onCancelTransfer: () -> Unit,
    onSaveMarkdown: (StoreApp, String) -> Unit,
    onAppendLinks: (StoreApp, String) -> Unit,
    onDeleteVersion: (StoreApp, StoreVersion) -> Unit
) {
    BackHandler(onBack = onBack)

    var isEditingMarkdown by remember(app.key) { mutableStateOf(false) }
    var draftMarkdown by remember(markdownContent, app.key) { mutableStateOf(markdownContent.orEmpty()) }
    var showPreview by remember { mutableStateOf(false) }
    var showAddLinksDialog by remember { mutableStateOf(false) }
    var draftLinks by remember { mutableStateOf("") }
    var versionPendingDelete by remember { mutableStateOf<StoreVersion?>(null) }
    var showMoveDropdown by remember { mutableStateOf(false) }
    var copyInsteadOfMove by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = app.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    TvAdaptiveIconButton(
                        onClick = onBack,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a wdStore"
                        )
                    }
                },
                actions = {
                    TvAdaptiveIconButton(
                        onClick = onToggleFavorite,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("detail_favorite_button")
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
                        modifier = Modifier.testTag("detail_prev_button")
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
                        modifier = Modifier.testTag("detail_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Aplicación siguiente"
                        )
                    }
                    TvAdaptiveIconButton(
                        onClick = { onShareVersion(app, app.latest) },
                        isTvMode = isTvMode,
                        enabled = !transferProgress.isActive,
                        modifier = Modifier.testTag("detail_share_top_button")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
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
                    .testTag("app_detail_header_card")
                    .horizontalAppSwipe(
                        hasPreviousApp = hasPreviousApp,
                        hasNextApp = hasNextApp,
                        onPreviousApp = onPreviousApp,
                        onNextApp = onNextApp
                    )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreAppIcon(
                        name = app.name,
                        iconUrl = app.iconUrl,
                        imageLoader = imageLoader,
                        size = 84.dp,
                        cornerRadius = 20.dp
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (!app.packageName.isNullOrBlank()) {
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = "v${app.latest.label}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            StatusPill(
                                text = SdkVersionUtil.formatMinSdk(app.minSdk),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onInstallVersion(app, app.latest) },
                            enabled = !transferProgress.isActive,
                            modifier = Modifier.testTag("detail_install_latest_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Instalar (${SdkVersionUtil.formatFileSize(app.latest.sizeBytes)})")
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onShareVersion(app, app.latest) },
                                enabled = !transferProgress.isActive,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("detail_share_latest_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Compartir")
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showMoveDropdown = true },
                                    enabled = !transferProgress.isActive,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("detail_move_app_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copyInsteadOfMove) "Copiar" else "Mover")
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoveDropdown,
                                    onDismissRequest = { showMoveDropdown = false }
                                ) {
                                    if (moveDestinations.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Añade otras rutas o servidores en Ajustes",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            onClick = { showMoveDropdown = false },
                                            enabled = false
                                        )
                                    } else {
                                        moveDestinations.forEach { dest ->
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (dest.isSameServer) Icons.Default.FolderOpen else Icons.Default.Dns,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = "${if (copyInsteadOfMove) "Copiar a" else "Mover a"} · ${dest.serverName}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = dest.rootUrl,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    showMoveDropdown = false
                                                    onMoveOrCopyApp(app, dest.serverId, dest.rootUrl, copyInsteadOfMove)
                                                }
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = "Copiar",
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "No mover, duplicar en la ruta elegida",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        trailingIcon = {
                                            Checkbox(
                                                checked = copyInsteadOfMove,
                                                onCheckedChange = null
                                            )
                                        },
                                        onClick = { copyInsteadOfMove = !copyInsteadOfMove },
                                        modifier = Modifier.testTag("detail_move_copy_toggle")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stats Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(vertical = 12.dp)) {
                    StatCell(
                        label = "VERSIONES",
                        value = app.versions.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatCell(
                        label = "TAMAÑO",
                        value = SdkVersionUtil.formatFileSize(app.latest.sizeBytes),
                        modifier = Modifier.weight(1f)
                    )
                    val latestBackupTime = app.latestBackupTimestampMillis
                    val dateStr = if (latestBackupTime > 0L) {
                        SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(latestBackupTime))
                    } else "—"
                    StatCell(
                        label = "ACTUALIZADO",
                        value = dateStr,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Markdown Description Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Descripción",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (!isEditingMarkdown && markdownContent != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    draftLinks = ""
                                    showAddLinksDialog = true
                                },
                                modifier = Modifier.testTag("detail_add_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = "Agregar enlaces URL",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(
                                onClick = {
                                    draftMarkdown = markdownContent
                                    showPreview = false
                                    isEditingMarkdown = true
                                },
                                modifier = Modifier.testTag("detail_edit_markdown_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Editar")
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        when {
                            isMarkdownLoading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                }
                            }
                            isEditingMarkdown -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        SegmentedButton(
                                            selected = !showPreview,
                                            onClick = { showPreview = false },
                                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                                        ) { Text("Editar") }
                                        SegmentedButton(
                                            selected = showPreview,
                                            onClick = { showPreview = true },
                                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                                        ) { Text("Vista previa") }
                                    }

                                    if (showPreview) {
                                        MarkdownText(markdown = draftMarkdown)
                                    } else {
                                        TvAdaptiveOutlinedTextField(
                                            value = draftMarkdown,
                                            onValueChange = { draftMarkdown = it },
                                            label = "Descripción Markdown",
                                            isTvMode = isTvMode,
                                            singleLine = false,
                                            minLines = 6,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { isEditingMarkdown = false },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Cancelar")
                                        }
                                        Button(
                                            onClick = {
                                                onSaveMarkdown(app, draftMarkdown)
                                                isEditingMarkdown = false
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Guardar")
                                        }
                                    }
                                }
                            }
                            markdownError != null -> {
                                Text(
                                    text = "No se pudo cargar la descripción: $markdownError",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            markdownContent != null -> {
                                MarkdownText(markdown = markdownContent)
                            }
                        }
                    }
                }
            }

            // Versions List
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versiones disponibles",
                    style = MaterialTheme.typography.titleLarge
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        app.versions.forEachIndexed { index, version ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = version.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (index == 0) {
                                            StatusPill(
                                                text = "Última",
                                                containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                                contentColor = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                    val verTime = version.backupTimestampMillis
                                    val verDate = if (verTime > 0L) {
                                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                            .format(Date(verTime))
                                    } else "—"
                                    Text(
                                        text = "$verDate · ${SdkVersionUtil.formatFileSize(version.sizeBytes)} · ${SdkVersionUtil.formatMinSdk(version.minSdk)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onInstallVersion(app, version) },
                                    enabled = !transferProgress.isActive,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Instalar")
                                }
                                Spacer(Modifier.width(2.dp))
                                IconButton(
                                    onClick = { onShareVersion(app, version) },
                                    enabled = !transferProgress.isActive
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Compartir versión ${version.label}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { versionPendingDelete = version }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Eliminar versión ${version.label}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    versionPendingDelete?.let { ver ->
        AlertDialog(
            onDismissRequest = { versionPendingDelete = null },
            title = { Text("¿Eliminar versión «${ver.label}»?") },
            text = {
                Text(
                    if (app.versions.size == 1) {
                        "Es la única versión de ${app.name}. Si la eliminas, desaparecerá de la tienda."
                    } else {
                        "Se borrará ${ver.fileName} del servidor WebDAV."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVersion(app, ver)
                        versionPendingDelete = null
                    }
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { versionPendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showAddLinksDialog) {
        AlertDialog(
            onDismissRequest = { showAddLinksDialog = false },
            title = { Text("Agregar enlace(s) de la app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Escribe una o varias URLs (una por línea o separadas por espacios) para guardarlas como hipervínculos en la descripción.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TvAdaptiveOutlinedTextField(
                        value = draftLinks,
                        onValueChange = { draftLinks = it },
                        label = "Enlaces",
                        placeholder = "https://github.com/usuario/app\nhttps://play.google.com/...",
                        isTvMode = isTvMode,
                        singleLine = false,
                        minLines = 3,
                        testTagName = "detail_links_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAppendLinks(app, draftLinks)
                        showAddLinksDialog = false
                    },
                    enabled = draftLinks.isNotBlank()
                ) {
                    Text("Agregar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLinksDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
