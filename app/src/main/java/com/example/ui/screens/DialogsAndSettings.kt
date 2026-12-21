package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppThemeMode
import com.example.model.GitHubRepoProject
import com.example.model.GitHubReposUtil
import com.example.model.LocalApkMetadata
import com.example.model.RepoApkAsset
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoConfig
import com.example.model.SdkVersionUtil
import com.example.model.ServerSettings
import com.example.model.UiFormFactorMode
import com.example.model.WebDavServerProfile
import com.example.ui.MainUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.TvAdaptiveButton
import com.example.ui.components.TvAdaptiveCard
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.components.TvAdaptiveOutlinedButton
import com.example.ui.components.TvAdaptiveOutlinedTextField
import com.example.ui.components.rememberIsTvMode
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsDialog(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onTestConnection: (String, String, String) -> Unit,
    onSaveServer: (String, String, String) -> Unit,
    onSelectServer: (String) -> Unit,
    onAddServer: (name: String, rootUrl: String, username: String, password: String) -> Unit,
    onUpdateServer: (serverId: String, name: String, rootUrl: String, username: String, password: String) -> Unit,
    onRemoveServer: (String) -> Unit,
    onSelectRootUrl: (String) -> Unit,
    onAddRootUrl: (String) -> Unit,
    onRemoveRootUrl: (String) -> Unit,
    onMoveOrCopyStoreToTarget: (destServerId: String?, destRootUrl: String, copyOnly: Boolean, switchAfterMove: Boolean) -> Unit,
    onExportJson: () -> String,
    onImportJson: (rawJson: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onUiModeChange: (UiFormFactorMode) -> Unit,
    onCleanupTempFiles: () -> Unit,
    onDeleteAllOldVersions: () -> Unit,
    onOpenRepositoriesManager: () -> Unit,
    onUnattendedInstallChange: (Boolean) -> Unit,
    onSaveLibreTranslate: (url: String, apiKey: String) -> Unit
) {
    val context = LocalContext.current
    val activeServer = uiState.settings.activeServer
    val isTvMode = rememberIsTvMode(uiState.settings.uiMode)

    var url by remember(activeServer.id, activeServer.normalizedActiveRootUrl) {
        mutableStateOf(activeServer.normalizedActiveRootUrl)
    }
    var username by remember(activeServer.id, activeServer.username) {
        mutableStateOf(activeServer.username)
    }
    var password by remember(activeServer.id, activeServer.password) {
        mutableStateOf(activeServer.password)
    }
    var libreTranslateUrl by remember(uiState.settings.libreTranslateUrl) {
        mutableStateOf(uiState.settings.libreTranslateUrl)
    }
    var libreTranslateApiKey by remember(uiState.settings.libreTranslateApiKey) {
        mutableStateOf(uiState.settings.libreTranslateApiKey)
    }
    var newRootUrlInput by remember { mutableStateOf("") }

    var showServerEditorDialog by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<WebDavServerProfile?>(null) }

    var showMoveStoreDialog by remember { mutableStateOf(false) }
    var moveDestServerId by remember { mutableStateOf<String?>(null) }
    var moveDestUrlInput by remember { mutableStateOf("") }
    var moveStoreCopyOnly by remember { mutableStateOf(false) }
    var switchAfterMove by remember { mutableStateOf(true) }

    var exportedJsonPreview by remember { mutableStateOf<String?>(null) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }
    var importJsonError by remember { mutableStateOf<String?>(null) }

    var confirmOldCleanup by remember { mutableStateOf(false) }

    val serverUrlFocus = remember { FocusRequester() }
    val serverUserFocus = remember { FocusRequester() }
    val serverPasswordFocus = remember { FocusRequester() }
    val serverActionsFocus = remember { FocusRequester() }
    val serverSaveButtonFocus = remember { FocusRequester() }
    val newRootUrlFocus = remember { FocusRequester() }
    val newRootButtonFocus = remember { FocusRequester() }
    val libreUrlFocus = remember { FocusRequester() }
    val libreKeyFocus = remember { FocusRequester() }
    val libreSaveFocus = remember { FocusRequester() }

    val saveJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = exportedJsonPreview ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Archivo JSON guardado", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Error al guardar JSON: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val openJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                }.orEmpty()
            }.onSuccess { text ->
                importJsonInput = text
                importJsonError = null
            }.onFailure { err ->
                importJsonError = "No se pudo leer el archivo: ${err.message}"
            }
        }
    }

    val oldVersionsCount = remember(uiState.storeApps) {
        uiState.storeApps.sumOf { (it.versions.size - 1).coerceAtLeast(0) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Ajustes y Servidores WebDAV",
                    style = MaterialTheme.typography.headlineSmall
                )

                // Saved WebDAV servers list
                Text("Servidores WebDAV (${uiState.settings.servers.size})", style = MaterialTheme.typography.titleMedium)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.settings.servers.forEachIndexed { index, srv ->
                        val isActive = srv.id == activeServer.id
                        val canRemove = uiState.settings.servers.size > 1
                        val cardFocus = remember(srv.id) { FocusRequester() }
                        val editFocus = remember(srv.id) { FocusRequester() }
                        val deleteFocus = remember(srv.id) { FocusRequester() }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TvAdaptiveCard(
                                onClick = { onSelectServer(srv.id) },
                                isTvMode = isTvMode,
                                selected = isActive,
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(cardFocus)
                                    .focusProperties {
                                        right = editFocus
                                        next = editFocus
                                    }
                                    .testTag("settings_server_card_$index")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dns,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = srv.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isActive) {
                                                StatusPill(
                                                    text = "Activo",
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${srv.normalizedActiveRootUrl} · ${srv.rootUrls.size} ruta(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            TvAdaptiveIconButton(
                                onClick = {
                                    editingServer = srv
                                    showServerEditorDialog = true
                                },
                                isTvMode = isTvMode,
                                modifier = Modifier
                                    .size(48.dp)
                                    .focusRequester(editFocus)
                                    .focusProperties {
                                        left = cardFocus
                                        previous = cardFocus
                                        if (canRemove) {
                                            right = deleteFocus
                                            next = deleteFocus
                                        }
                                    }
                                    .testTag("settings_edit_server_button_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar servidor ${srv.name}",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (canRemove) {
                                TvAdaptiveIconButton(
                                    onClick = { onRemoveServer(srv.id) },
                                    isTvMode = isTvMode,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusRequester(deleteFocus)
                                        .focusProperties {
                                            left = editFocus
                                            previous = editFocus
                                        }
                                        .testTag("settings_remove_server_button_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Eliminar servidor ${srv.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                TvAdaptiveOutlinedButton(
                    onClick = {
                        editingServer = null
                        showServerEditorDialog = true
                    },
                    isTvMode = isTvMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_add_server_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Añadir otro servidor WebDAV")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Conexión del servidor activo (${activeServer.name})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Desde la URL raíz activa parten las carpetas apks/ y md/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TvAdaptiveOutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = "URL del servidor WebDAV",
                    placeholder = "http://192.168.1.116/dav/store/android/",
                    isTvMode = isTvMode,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    focusRequester = serverUrlFocus,
                    nextFocusRequester = serverUserFocus,
                    testTagName = "settings_url_input",
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Usuario WebDAV",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = serverUserFocus,
                    nextFocusRequester = serverPasswordFocus,
                    previousFocusRequester = serverUrlFocus,
                    testTagName = "settings_user_input",
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Contraseña WebDAV",
                    isTvMode = isTvMode,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    isFinalField = true,
                    focusRequester = serverPasswordFocus,
                    nextFocusRequester = serverActionsFocus,
                    previousFocusRequester = serverUserFocus,
                    testTagName = "settings_password_input",
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvAdaptiveOutlinedButton(
                        onClick = { onTestConnection(url, username, password) },
                        isTvMode = isTvMode,
                        enabled = !uiState.isTestingConnection,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(serverActionsFocus)
                            .focusProperties {
                                up = serverPasswordFocus
                                right = serverSaveButtonFocus
                                next = serverSaveButtonFocus
                                previous = serverPasswordFocus
                            }
                            .testTag("settings_test_button")
                    ) {
                        if (uiState.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Probar")
                    }
                    TvAdaptiveButton(
                        onClick = {
                            onSaveServer(url, username, password)
                            onDismiss()
                        },
                        isTvMode = isTvMode,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(serverSaveButtonFocus)
                            .focusProperties {
                                up = serverPasswordFocus
                                left = serverActionsFocus
                                previous = serverActionsFocus
                            }
                            .testTag("settings_save_button")
                    ) {
                        Text("Guardar")
                    }
                }

                uiState.connectionTestResult?.let { res ->
                    val isErr = res.startsWith("Error", ignoreCase = true)
                    Text(
                        text = res,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Saved Root Paths & Move/Copy Store
                Text("Rutas raíz de ${activeServer.name} (apks/ y md/)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Define varias rutas dentro del servidor para distintos usuarios y mueve o copia apks/ y md/ entre rutas o servidores.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.settings.savedRootUrls.forEachIndexed { index, savedUrl ->
                        val isActive = ServerSettings.normalizeRootUrl(savedUrl) == uiState.settings.normalizedBaseUrl
                        val canRemove = !isActive && uiState.settings.savedRootUrls.size > 1
                        val cardFocus = remember(savedUrl) { FocusRequester() }
                        val deleteFocus = remember(savedUrl) { FocusRequester() }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TvAdaptiveCard(
                                onClick = {
                                    url = savedUrl
                                    onSelectRootUrl(savedUrl)
                                },
                                isTvMode = isTvMode,
                                selected = isActive,
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(cardFocus)
                                    .focusProperties {
                                        if (canRemove) {
                                            right = deleteFocus
                                            next = deleteFocus
                                        }
                                    }
                                    .testTag("settings_root_card_$index")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = savedUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isActive) {
                                        Spacer(Modifier.width(6.dp))
                                        StatusPill(
                                            text = "Activa",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            if (canRemove) {
                                TvAdaptiveIconButton(
                                    onClick = { onRemoveRootUrl(savedUrl) },
                                    isTvMode = isTvMode,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusRequester(deleteFocus)
                                        .focusProperties {
                                            left = cardFocus
                                            previous = cardFocus
                                        }
                                        .testTag("settings_remove_root_button_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Quitar ruta $savedUrl",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvAdaptiveOutlinedTextField(
                        value = newRootUrlInput,
                        onValueChange = { newRootUrlInput = it },
                        label = "Nueva ruta raíz",
                        placeholder = "http://192.168.1.116/dav/store/usuario2/",
                        isTvMode = isTvMode,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                        isFinalField = true,
                        focusRequester = newRootUrlFocus,
                        nextFocusRequester = newRootButtonFocus,
                        testTagName = "settings_new_root_input",
                        modifier = Modifier.weight(1f)
                    )
                    TvAdaptiveOutlinedButton(
                        onClick = {
                            onAddRootUrl(newRootUrlInput)
                            newRootUrlInput = ""
                        },
                        isTvMode = isTvMode,
                        enabled = newRootUrlInput.isNotBlank(),
                        modifier = Modifier
                            .focusRequester(newRootButtonFocus)
                            .focusProperties {
                                left = newRootUrlFocus
                                previous = newRootUrlFocus
                            }
                            .testTag("settings_add_root_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Añadir")
                    }
                }

                TvAdaptiveOutlinedButton(
                    onClick = {
                        val allDestinations = uiState.settings.allMoveDestinations()
                        val firstDest = allDestinations.firstOrNull()
                        moveDestServerId = firstDest?.serverId ?: activeServer.id
                        moveDestUrlInput = firstDest?.rootUrl ?: uiState.settings.normalizedBaseUrl
                        moveStoreCopyOnly = false
                        switchAfterMove = true
                        showMoveStoreDialog = true
                    },
                    isTvMode = isTvMode,
                    enabled = !uiState.transferProgress.isActive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_move_store_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Mover o copiar apks/ y md/ a otra ruta o servidor")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // JSON Export / Import Parameters Management
                Text("Parámetros de la aplicación (JSON)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Exporta todos los servidores, rutas y ajustes en JSON (con copia automática al portapapeles) o impórtalos desde texto o archivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvAdaptiveOutlinedButton(
                        onClick = {
                            exportedJsonPreview = onExportJson()
                        },
                        isTvMode = isTvMode,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_export_json_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar JSON", maxLines = 1)
                    }
                    TvAdaptiveOutlinedButton(
                        onClick = {
                            importJsonInput = ""
                            importJsonError = null
                            showImportJsonDialog = true
                        },
                        isTvMode = isTvMode,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_import_json_button")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Importar JSON", maxLines = 1)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Theme Selector
                Text("Tema de la aplicación", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = uiState.settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, AppThemeMode.entries.size),
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }

                // UI Mode Selector (Auto / Mobile / Android TV)
                Text("Modo de interfaz (Móvil / Android TV)", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    UiFormFactorMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = uiState.settings.uiMode == mode,
                            onClick = { onUiModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, UiFormFactorMode.entries.size),
                            modifier = Modifier.testTag("settings_uimode_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Maintenance & Old Versions Cleanup
                Text("Almacenamiento y limpieza", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Descargas temporales: Download/wdandroidstore/ (${uiState.tempFilesCount} archivos · ${SdkVersionUtil.formatFileSize(uiState.tempFilesBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TvAdaptiveOutlinedButton(
                    onClick = onCleanupTempFiles,
                    isTvMode = isTvMode,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Limpiar archivos temporales")
                }

                TvAdaptiveButton(
                    onClick = { confirmOldCleanup = true },
                    isTvMode = isTvMode,
                    enabled = oldVersionsCount > 0 && !uiState.transferProgress.isActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_delete_old_versions_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (oldVersionsCount > 0) {
                            "Borrar versiones antiguas ($oldVersionsCount APKs)"
                        } else {
                            "Sin versiones antiguas en el servidor"
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Last Settings Option: Repositorios + Unattended Sequential Install right below
                Text("Repositorios", style = MaterialTheme.typography.titleMedium)
                val enabledReposCount = uiState.settings.repositories.count { it.enabled } +
                    uiState.gitHubRepos.count { it.enabled }
                val totalReposCount = uiState.settings.repositories.size + uiState.gitHubRepos.size
                TvAdaptiveCard(
                    onClick = { onOpenRepositoriesManager() },
                    isTvMode = isTvMode,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_repositories_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Source,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Repositorios",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$enabledReposCount activo(s) de $totalReposCount · F-Droid, populares, GitHub y personalizados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = "Gestionar",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                TvAdaptiveCard(
                    onClick = { onUnattendedInstallChange(!uiState.settings.unattendedInstallEnabled) },
                    isTvMode = isTvMode,
                    selected = uiState.settings.unattendedInstallEnabled,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_unattended_install_row")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Instalar una tras otra sin pedir confirmación",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "En «Instalar todo» o al instalar, omite la confirmación manual cuando Android 12+ lo permite y encadena las instalaciones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = uiState.settings.unattendedInstallEnabled,
                            onCheckedChange = onUnattendedInstallChange,
                            modifier = Modifier
                                .focusProperties { if (isTvMode) canFocus = false }
                                .testTag("settings_unattended_install_switch")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // LibreTranslate translation service configuration
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Traducción (LibreTranslate)", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Configura la URL de tu servidor LibreTranslate (por defecto http://192.168.1.116:5001/) y la clave API si tu instancia la requiere.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TvAdaptiveOutlinedTextField(
                    value = libreTranslateUrl,
                    onValueChange = { libreTranslateUrl = it },
                    label = "URL de LibreTranslate",
                    placeholder = ServerSettings.DEFAULT_LIBRETRANSLATE_URL,
                    isTvMode = isTvMode,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    focusRequester = libreUrlFocus,
                    nextFocusRequester = libreKeyFocus,
                    testTagName = "settings_libretranslate_url_input",
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedTextField(
                    value = libreTranslateApiKey,
                    onValueChange = { libreTranslateApiKey = it },
                    label = "API Key de LibreTranslate (opcional)",
                    isTvMode = isTvMode,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    isFinalField = true,
                    focusRequester = libreKeyFocus,
                    nextFocusRequester = libreSaveFocus,
                    previousFocusRequester = libreUrlFocus,
                    testTagName = "settings_libretranslate_apikey_input",
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedButton(
                    onClick = { onSaveLibreTranslate(libreTranslateUrl, libreTranslateApiKey) },
                    isTvMode = isTvMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(libreSaveFocus)
                        .focusProperties {
                            up = libreKeyFocus
                            previous = libreKeyFocus
                        }
                        .testTag("settings_libretranslate_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar configuración de traducción")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TvAdaptiveOutlinedButton(
                        onClick = onDismiss,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("settings_close_button")
                    ) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }

    if (showServerEditorDialog) {
        ServerProfileEditorDialog(
            initial = editingServer,
            isTvMode = isTvMode,
            onDismiss = { showServerEditorDialog = false },
            onSave = { name, rootUrl, user, pass ->
                val target = editingServer
                if (target == null) {
                    onAddServer(name, rootUrl, user, pass)
                } else {
                    onUpdateServer(target.id, name, rootUrl, user, pass)
                }
                showServerEditorDialog = false
            }
        )
    }

    exportedJsonPreview?.let { jsonText ->
        AlertDialog(
            onDismissRequest = { exportedJsonPreview = null },
            title = { Text("Parámetros exportados (.json)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "El JSON se copió automáticamente al portapapeles. También puedes guardarlo como archivo .json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = jsonText,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("wdandroidstore_config.json", jsonText))
                                Toast.makeText(context, "Copiado al portapapeles", Toast.LENGTH_SHORT).show()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copiar", maxLines = 1)
                        }
                        Button(
                            onClick = { saveJsonFileLauncher.launch("wdandroidstore_config.json") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Guardar .json", maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { exportedJsonPreview = null }) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showImportJsonDialog) {
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = { Text("Importar parámetros JSON") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pega aquí el contenido JSON exportado previamente (o carga un archivo .json). Los ajustes actuales no se modificarán si el JSON no es válido.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    importJsonInput = clipText
                                    importJsonError = null
                                } else {
                                    Toast.makeText(context, "El portapapeles está vacío", Toast.LENGTH_SHORT).show()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pegar", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                openJsonFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archivo .json", maxLines = 1)
                        }
                    }
                    TvAdaptiveOutlinedTextField(
                        value = importJsonInput,
                        onValueChange = {
                            importJsonInput = it
                            importJsonError = null
                        },
                        label = "Contenido JSON",
                        placeholder = "{\n  \"activeServerId\": \"default\",\n  ...\n}",
                        isTvMode = isTvMode,
                        singleLine = false,
                        minLines = 6,
                        maxLines = 10,
                        isError = importJsonError != null,
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        testTagName = "import_json_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                    importJsonError?.let { errMsg ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("import_json_error_text")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportJson(
                            importJsonInput,
                            {
                                showImportJsonDialog = false
                                importJsonError = null
                            },
                            { errMsg ->
                                importJsonError = errMsg
                            }
                        )
                    },
                    enabled = importJsonInput.isNotBlank(),
                    modifier = Modifier.testTag("import_json_confirm_button")
                ) {
                    Text("Importar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (confirmOldCleanup) {
        AlertDialog(
            onDismissRequest = { confirmOldCleanup = false },
            title = { Text("¿Borrar todas las versiones antiguas?") },
            text = {
                Text("Se eliminarán $oldVersionsCount APKs antiguos en el servidor WebDAV, conservando únicamente la última versión disponible de cada aplicación.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmOldCleanup = false
                        onDeleteAllOldVersions()
                    }
                ) {
                    Text("Borrar antiguas")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmOldCleanup = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showMoveStoreDialog) {
        val destinations = uiState.settings.allMoveDestinations()
        val selectedServerObj = uiState.settings.servers.firstOrNull { it.id == moveDestServerId } ?: activeServer
        val isSameDestination = selectedServerObj.id == activeServer.id &&
            ServerSettings.normalizeRootUrl(moveDestUrlInput) == uiState.settings.normalizedBaseUrl

        AlertDialog(
            onDismissRequest = { showMoveStoreDialog = false },
            title = { Text("Mover o copiar apks/ y md/") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Origen: ${activeServer.name}\n${uiState.settings.normalizedBaseUrl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Servidor de destino:", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        uiState.settings.servers.forEach { srv ->
                            val isSelectedSrv = srv.id == selectedServerObj.id
                            OutlinedButton(
                                onClick = {
                                    moveDestServerId = srv.id
                                    if (srv.id != activeServer.id) {
                                        moveDestUrlInput = srv.normalizedActiveRootUrl
                                    } else {
                                        val otherRoot = srv.rootUrls.firstOrNull {
                                            ServerSettings.normalizeRootUrl(it) != uiState.settings.normalizedBaseUrl
                                        }
                                        if (otherRoot != null) moveDestUrlInput = otherRoot
                                    }
                                },
                                border = BorderStroke(
                                    width = if (isSelectedSrv) 2.dp else 1.dp,
                                    color = if (isSelectedSrv) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isSelectedSrv) "✓ ${srv.name}" else srv.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (destinations.isNotEmpty()) {
                        Text(
                            text = "Rutas guardadas disponibles:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        destinations.forEach { dest ->
                            OutlinedButton(
                                onClick = {
                                    moveDestServerId = dest.serverId
                                    moveDestUrlInput = dest.rootUrl
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${dest.serverName} · ${dest.rootUrl}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    TvAdaptiveOutlinedTextField(
                        value = moveDestUrlInput,
                        onValueChange = { moveDestUrlInput = it },
                        label = "Ruta raíz de destino",
                        placeholder = "http://192.168.1.116/dav/store/otro_usuario/",
                        isTvMode = isTvMode,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                        isFinalField = true,
                        testTagName = "move_store_dest_input",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { moveStoreCopyOnly = !moveStoreCopyOnly }
                    ) {
                        Checkbox(
                            checked = moveStoreCopyOnly,
                            onCheckedChange = { moveStoreCopyOnly = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Copiar (mantener también en la ruta actual)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { switchAfterMove = !switchAfterMove }
                    ) {
                        Checkbox(
                            checked = switchAfterMove,
                            onCheckedChange = { switchAfterMove = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Cambiar la tienda al destino al terminar",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMoveStoreDialog = false
                        onMoveOrCopyStoreToTarget(
                            selectedServerObj.id,
                            moveDestUrlInput,
                            moveStoreCopyOnly,
                            switchAfterMove
                        )
                        onDismiss()
                    },
                    enabled = moveDestUrlInput.isNotBlank() && !isSameDestination,
                    modifier = Modifier.testTag("move_store_confirm_button")
                ) {
                    Text(if (moveStoreCopyOnly) "Copiar" else "Mover")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoveStoreDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ServerProfileEditorDialog(
    initial: WebDavServerProfile?,
    isTvMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, rootUrl: String, username: String, password: String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var rootUrl by remember(initial) { mutableStateOf(initial?.normalizedActiveRootUrl ?: "http://") }
    var username by remember(initial) { mutableStateOf(initial?.username ?: "") }
    var password by remember(initial) { mutableStateOf(initial?.password ?: "") }

    val srvNameFocus = remember { FocusRequester() }
    val srvUrlFocus = remember { FocusRequester() }
    val srvUserFocus = remember { FocusRequester() }
    val srvPassFocus = remember { FocusRequester() }
    val srvSaveFocus = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Nuevo servidor WebDAV" else "Editar servidor WebDAV")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvAdaptiveOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nombre identificativo",
                    placeholder = "Ej: NAS Casa, Servidor Backup",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = srvNameFocus,
                    nextFocusRequester = srvUrlFocus,
                    testTagName = "server_editor_name_input",
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = rootUrl,
                    onValueChange = { rootUrl = it },
                    label = "URL raíz WebDAV",
                    placeholder = "http://192.168.1.200/dav/android/",
                    isTvMode = isTvMode,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    focusRequester = srvUrlFocus,
                    nextFocusRequester = srvUserFocus,
                    previousFocusRequester = srvNameFocus,
                    testTagName = "server_editor_url_input",
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Usuario",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = srvUserFocus,
                    nextFocusRequester = srvPassFocus,
                    previousFocusRequester = srvUrlFocus,
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Contraseña",
                    isTvMode = isTvMode,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    isFinalField = true,
                    focusRequester = srvPassFocus,
                    nextFocusRequester = srvSaveFocus,
                    previousFocusRequester = srvUserFocus,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TvAdaptiveButton(
                onClick = { onSave(name, rootUrl, username, password) },
                isTvMode = isTvMode,
                enabled = rootUrl.isNotBlank() && (rootUrl.startsWith("http://", true) || rootUrl.startsWith("https://", true)),
                modifier = Modifier
                    .focusRequester(srvSaveFocus)
                    .focusProperties {
                        up = srvPassFocus
                        previous = srvPassFocus
                    }
                    .testTag("server_editor_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun LocalApkUploadDialog(
    metadata: LocalApkMetadata,
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onDismiss: () -> Unit,
    onConfirmUpload: (appName: String, version: String, markdown: String) -> Unit
) {
    var appName by remember(metadata) { mutableStateOf(metadata.appName) }
    var version by remember(metadata) { mutableStateOf(metadata.versionName) }
    var markdown by remember(metadata) { mutableStateOf("") }

    val iconBitmap = remember(metadata.iconPngBytes) {
        metadata.iconPngBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subir APK a WebDAV") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = "Icono del APK",
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            text = metadata.packageName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${SdkVersionUtil.formatFileSize(metadata.sizeBytes)} · ${SdkVersionUtil.formatMinSdk(metadata.minSdk)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val apkNameFocus = remember { FocusRequester() }
                val apkVersionFocus = remember { FocusRequester() }
                val apkMdFocus = remember { FocusRequester() }

                TvAdaptiveOutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = "Nombre de la app en tienda",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = apkNameFocus,
                    nextFocusRequester = apkVersionFocus,
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = "Versión",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = apkVersionFocus,
                    nextFocusRequester = apkMdFocus,
                    previousFocusRequester = apkNameFocus,
                    modifier = Modifier.fillMaxWidth()
                )

                TvAdaptiveOutlinedTextField(
                    value = markdown,
                    onValueChange = { markdown = it },
                    label = "Descripción Markdown (opcional)",
                    isTvMode = isTvMode,
                    singleLine = false,
                    minLines = 3,
                    focusRequester = apkMdFocus,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmUpload(appName, version, markdown) },
                enabled = appName.isNotBlank() && version.isNotBlank()
            ) {
                Text("Subir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun RepositoriesManagerDialog(
    repositories: List<RepoConfig>,
    gitHubRepos: List<GitHubRepoProject> = emptyList(),
    popularRepositories: List<RepoConfig> = RepoConfig.popularRepositories(),
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onDismiss: () -> Unit,
    onAddRepository: (name: String, url: String, fingerprint: String) -> Unit,
    onAddPresetRepository: (RepoConfig) -> Unit = {},
    onUpdateRepository: (id: String, name: String, url: String, fingerprint: String, enabled: Boolean) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onRemoveRepository: (String) -> Unit,
    onAddGitHubRepo: (url: String, name: String) -> Unit = { _, _ -> },
    onToggleGitHubRepo: (String) -> Unit = {},
    onRemoveGitHubRepo: (String) -> Unit = {},
    onRestoreDefaults: () -> Unit,
    onSyncNow: () -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingRepo by remember { mutableStateOf<RepoConfig?>(null) }
    var showAddGitHubDialog by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Repositorios (${repositories.size + gitHubRepos.size})",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    TextButton(onClick = onRestoreDefaults) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restaurar")
                    }
                }

                Text(
                    text = "Gestiona F-Droid, IzzyOnDroid, repositorios populares o proyectos de GitHub sincronizados vía WebDAV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (repositories.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No hay repositorios F-Droid configurados. Añade uno nuevo, elige uno popular o restaura F-Droid e IzzyOnDroid.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repositories.forEach { repo ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (repo.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (repo.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = repo.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (repo.appCount > 0) {
                                                StatusPill(
                                                    text = "${repo.appCount} apps",
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = repo.normalizedBaseUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (repo.lastSyncedMillis > 0L) {
                                            val syncedStr = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
                                                .format(Date(repo.lastSyncedMillis))
                                            Text(
                                                text = "Sincronizado: $syncedStr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = repo.enabled,
                                        onCheckedChange = { onToggleEnabled(repo.id) },
                                        modifier = Modifier.testTag("repo_toggle_${repo.id}")
                                    )
                                    TvAdaptiveIconButton(
                                        onClick = {
                                            editingRepo = repo
                                            showEditor = true
                                        },
                                        isTvMode = isTvMode,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Editar ${repo.name}",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    TvAdaptiveIconButton(
                                        onClick = { onRemoveRepository(repo.id) },
                                        isTvMode = isTvMode,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("repo_delete_${repo.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar ${repo.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                TvAdaptiveOutlinedButton(
                    onClick = {
                        editingRepo = null
                        showEditor = true
                    },
                    isTvMode = isTvMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Añadir nuevo repositorio")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Obtainium-style GitHub projects synced via WebDAV (repositorio_github.json)
                Text(
                    text = "Repositorios de GitHub (${gitHubRepos.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Cada proyecto GitHub (estilo Obtainium) obtiene sus APK desde Releases y se sincroniza en WebDAV (repositorio_github.json).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (gitHubRepos.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No hay proyectos de GitHub añadidos todavía.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        gitHubRepos.forEach { proj ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (proj.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (proj.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("github_repo_card_${proj.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Code,
                                        contentDescription = null,
                                        tint = if (proj.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = proj.name.ifBlank { "${proj.owner}/${proj.repo}" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (proj.latestVersionTag.isNotBlank()) {
                                                StatusPill(
                                                    text = proj.latestVersionTag,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = proj.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (proj.knownPackageName.isNotBlank()) {
                                            Text(
                                                text = proj.knownPackageName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = proj.enabled,
                                        onCheckedChange = { onToggleGitHubRepo(proj.id) },
                                        modifier = Modifier.testTag("github_repo_toggle_${proj.id}")
                                    )
                                    TvAdaptiveIconButton(
                                        onClick = { onRemoveGitHubRepo(proj.id) },
                                        isTvMode = isTvMode,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("github_repo_delete_${proj.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar ${proj.owner}/${proj.repo}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                TvAdaptiveOutlinedButton(
                    onClick = { showAddGitHubDialog = true },
                    isTvMode = isTvMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_repo_add_button")
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Añadir proyecto GitHub")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Popular F-Droid / Official Repositories Catalog
                Text(
                    text = "Repositorios populares",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Añade con un toque repositorios oficiales verificados (F-Droid, IzzyOnDroid, Brave, NewPipe, Bitwarden, Guardian Project, microG, Mullvad).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    popularRepositories.forEach { preset ->
                        val existing = repositories.firstOrNull {
                            it.id == preset.id || it.normalizedBaseUrl.equals(preset.normalizedBaseUrl, ignoreCase = true)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("popular_repo_card_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preset.normalizedBaseUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (existing != null && existing.enabled) {
                                    StatusPill(
                                        text = "Activo",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    TvAdaptiveOutlinedButton(
                                        onClick = { onAddPresetRepository(preset) },
                                        isTvMode = isTvMode,
                                        modifier = Modifier.testTag("popular_repo_add_${preset.id}")
                                    ) {
                                        Text(if (existing == null) "Añadir" else "Activar")
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvAdaptiveButton(
                        onClick = {
                            onSyncNow()
                            onDismiss()
                        },
                        isTvMode = isTvMode,
                        enabled = repositories.any { it.enabled } || gitHubRepos.any { it.enabled }
                    ) {
                        Text("Sincronizar ahora")
                    }
                    TvAdaptiveOutlinedButton(
                        onClick = onDismiss,
                        isTvMode = isTvMode
                    ) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }

    if (showEditor) {
        RepositoryEditorDialog(
            initial = editingRepo,
            isTvMode = isTvMode,
            onDismiss = { showEditor = false },
            onSave = { name, url, fingerprint ->
                val target = editingRepo
                if (target == null) {
                    onAddRepository(name, url, fingerprint)
                } else {
                    onUpdateRepository(target.id, name, url, fingerprint, target.enabled)
                }
                showEditor = false
            }
        )
    }

    if (showAddGitHubDialog) {
        AddGitHubRepoDialog(
            isTvMode = isTvMode,
            onDismiss = { showAddGitHubDialog = false },
            onSave = { url, name ->
                onAddGitHubRepo(url, name)
                showAddGitHubDialog = false
            }
        )
    }
}

@Composable
fun AddGitHubRepoDialog(
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onDismiss: () -> Unit,
    onSave: (url: String, name: String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    val parsedRepo = remember(url) { GitHubReposUtil.parseGitHubRepoInput(url) }

    val urlFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val saveFocus = remember { FocusRequester() }

    val effectiveName = customName.trim().ifBlank { parsedRepo?.second.orEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text("Agregar repo GitHub")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Introduce la URL de un repositorio de GitHub (estilo Obtainium). Se sincronizará vía WebDAV en repositorio_github.json y se comprobará su firma al actualizar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TvAdaptiveOutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = "URL o usuario/proyecto de GitHub",
                    placeholder = "https://github.com/TeamNewPipe/NewPipe",
                    isTvMode = isTvMode,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    focusRequester = urlFocus,
                    nextFocusRequester = nameFocus,
                    testTagName = "github_repo_url_input",
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = "Nombre visible (opcional)",
                    placeholder = parsedRepo?.second ?: "Ej: NewPipe GitHub",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Done,
                    isFinalField = true,
                    focusRequester = nameFocus,
                    nextFocusRequester = saveFocus,
                    previousFocusRequester = urlFocus,
                    testTagName = "github_repo_name_input",
                    modifier = Modifier.fillMaxWidth()
                )
                if (url.isNotBlank() && parsedRepo == null) {
                    Text(
                        text = "Introduce una URL válida de GitHub (ej. https://github.com/owner/repo o owner/repo).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (parsedRepo != null) {
                    StatusPill(
                        text = "Proyecto: ${parsedRepo.first}/${parsedRepo.second}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        },
        confirmButton = {
            TvAdaptiveButton(
                onClick = { onSave(url.trim(), effectiveName) },
                isTvMode = isTvMode,
                enabled = parsedRepo != null,
                modifier = Modifier
                    .focusRequester(saveFocus)
                    .focusProperties {
                        up = nameFocus
                        previous = nameFocus
                    }
                    .testTag("github_repo_save_button")
            ) {
                Text("Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun RepositoryEditorDialog(
    initial: RepoConfig?,
    isTvMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, fingerprint: String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var url by remember(initial) { mutableStateOf(initial?.normalizedBaseUrl ?: "https://") }
    var fingerprint by remember(initial) { mutableStateOf(initial?.fingerprint ?: "") }

    val repoNameFocus = remember { FocusRequester() }
    val repoUrlFocus = remember { FocusRequester() }
    val repoFpFocus = remember { FocusRequester() }
    val repoSaveFocus = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Nuevo repositorio F-Droid" else "Editar repositorio")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvAdaptiveOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nombre del repositorio",
                    placeholder = "Ej: F-Droid, IzzyOnDroid, Obtainium...",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Next,
                    focusRequester = repoNameFocus,
                    nextFocusRequester = repoUrlFocus,
                    testTagName = "repo_editor_name_input",
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = "URL del repositorio",
                    placeholder = "https://f-droid.org/repo",
                    isTvMode = isTvMode,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                    focusRequester = repoUrlFocus,
                    nextFocusRequester = repoFpFocus,
                    previousFocusRequester = repoNameFocus,
                    testTagName = "repo_editor_url_input",
                    modifier = Modifier.fillMaxWidth()
                )
                TvAdaptiveOutlinedTextField(
                    value = fingerprint,
                    onValueChange = { fingerprint = it },
                    label = "Huella digital / Fingerprint (opcional)",
                    isTvMode = isTvMode,
                    imeAction = ImeAction.Done,
                    isFinalField = true,
                    focusRequester = repoFpFocus,
                    nextFocusRequester = repoSaveFocus,
                    previousFocusRequester = repoUrlFocus,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TvAdaptiveButton(
                onClick = { onSave(name, url, fingerprint) },
                isTvMode = isTvMode,
                enabled = url.startsWith("http://", true) || url.startsWith("https://", true),
                modifier = Modifier
                    .focusRequester(repoSaveFocus)
                    .focusProperties {
                        up = repoFpFocus
                        previous = repoFpFocus
                    }
                    .testTag("repo_editor_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun RepoApkAssetChooserDialog(
    app: RepoApp,
    isSignatureCompatible: Boolean,
    isTvMode: Boolean,
    onDismiss: () -> Unit,
    onSelectApk: (RepoAppVersion, RepoApkAsset) -> Unit
) {
    val choices = remember(app) { app.allSelectableApkChoices }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Elegir APK (${app.name})",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isSignatureCompatible) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Existe incompatibilidad de firma o variante. Elige qué archivo APK quieres descargar (si Android rechaza la actualización por firma, desinstala la app anterior primero).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Selecciona el archivo APK compatible con tu dispositivo:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                choices.forEachIndexed { idx, (version, asset) ->
                    val isRecommended = asset.downloadUrl == app.latest.apkUrl
                    TvAdaptiveCard(
                        onClick = { onSelectApk(version, asset) },
                        isTvMode = isTvMode,
                        selected = isRecommended,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apk_choice_row_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = asset.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        text = "v${version.versionName}",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (asset.sizeBytes > 0L) {
                                        StatusPill(
                                            text = SdkVersionUtil.formatFileSize(asset.sizeBytes),
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isRecommended) {
                                        StatusPill(
                                            text = "Sugerido",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = "Descargar ${asset.fileName}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("apk_choice_cancel_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}

