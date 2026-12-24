package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.model.InstalledAppInfo
import com.example.model.RepoApkAsset
import com.example.model.RepoApp
import com.example.model.RepoAppVersion
import com.example.model.RepoSignatureUtil
import com.example.model.RepoTextTranslation
import com.example.model.RepoUpdateDownloadStatus
import com.example.model.RepoUpdateItemState
import com.example.model.RepoVersionCompareUtil
import com.example.model.SdkVersionUtil
import com.example.model.TransferProgress
import com.example.model.UiFormFactorMode
import com.example.ui.components.StatusPill
import com.example.ui.components.StoreAppIcon
import com.example.ui.components.TransferProgressBanner
import com.example.ui.components.TvAdaptiveIconButton
import com.example.ui.components.horizontalAppSwipe
import com.example.ui.components.rememberIsTvMode
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepoAppDetailScreen(
    app: RepoApp,
    installedApp: InstalledAppInfo?,
    updateItemState: RepoUpdateItemState? = null,
    transferProgress: TransferProgress,
    translationState: RepoTextTranslation?,
    hasPreviousApp: Boolean,
    hasNextApp: Boolean,
    imageLoader: ImageLoader,
    isFavorite: Boolean = false,
    isTvMode: Boolean = rememberIsTvMode(UiFormFactorMode.AUTO),
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onPreviousApp: () -> Unit,
    onNextApp: () -> Unit,
    onTranslateAbout: () -> Unit,
    onInstallVersion: (RepoApp, RepoAppVersion) -> Unit,
    onInstallApkChoice: (RepoApp, RepoAppVersion, RepoApkAsset, Boolean) -> Unit = { selectedApp, ver, asset, _ ->
        onInstallVersion(selectedApp, ver.withSelectedAsset(asset))
    },
    onOpenInstalledApp: (String) -> Unit,
    onDownloadVersion: (RepoApp, RepoAppVersion) -> Unit = { _, _ -> },
    onUninstallApp: (String) -> Unit,
    onCancelTransfer: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var permissionsExpanded by remember(app.key) { mutableStateOf(false) }
    var previewScreenshotIndex by remember(app.key) { mutableStateOf<Int?>(null) }
    var showApkChooserDialog by remember(app.key) { mutableStateOf(false) }

    val openUrl: (String) -> Unit = remember(context) {
        { rawUrl ->
            val normalized = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    val hasUpdate = installedApp != null && RepoVersionCompareUtil.isVersionNewer(
        candidate = app.latest,
        installed = installedApp,
        isGitHubSource = app.isGitHubSource
    )
    val isSameInstalled = installedApp != null && !hasUpdate && (
        if (app.isGitHubSource || app.latest.isSyntheticVersionCode) {
            RepoVersionCompareUtil.compareVersionNames(app.latest.versionName, installedApp.versionName) == 0
        } else {
            app.latest.versionCode == installedApp.versionCode
        }
    )
    val (latestSignatureCompatible, latestIncompatibilityReason) = remember(app, installedApp) {
        if (installedApp == null) {
            true to ""
        } else {
            RepoSignatureUtil.checkSignatureCompatibility(
                installed = installedApp,
                candidateApp = app,
                candidateVersion = app.latest,
                resolvedOriginId = installedApp.installedOriginRepoId,
                resolvedOriginName = installedApp.installedOriginRepoName
            )
        }
    }
    val latestItemState = updateItemState?.takeIf { it.versionCode == app.latest.versionCode }
    val latestStatus = latestItemState?.status

    val links = remember(app) {
        buildList {
            if (app.sourceCodeUrl.isNotBlank()) add(Triple("Código fuente", app.sourceCodeUrl, Icons.Default.Code))
            if (app.webSiteUrl.isNotBlank()) add(Triple("Sitio web", app.webSiteUrl, Icons.Default.Language))
            if (app.issueTrackerUrl.isNotBlank()) add(Triple("Seguimiento de errores", app.issueTrackerUrl, Icons.Default.BugReport))
            if (app.changelogUrl.isNotBlank()) add(Triple("Registro de cambios", app.changelogUrl, Icons.Default.History))
            if (app.donateUrl.isNotBlank()) add(Triple("Donar", app.donateUrl, Icons.Default.FavoriteBorder))
            if (app.repoBaseUrl.isNotBlank()) add(Triple("Repositorio (${app.repoName})", app.repoBaseUrl, Icons.Default.Source))
        }
    }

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
                        modifier = Modifier.testTag("repo_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a Repositorios"
                        )
                    }
                },
                actions = {
                    TvAdaptiveIconButton(
                        onClick = onToggleFavorite,
                        isTvMode = isTvMode,
                        modifier = Modifier.testTag("repo_detail_favorite_button")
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
                        modifier = Modifier.testTag("repo_detail_prev_button")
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
                        modifier = Modifier.testTag("repo_detail_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Aplicación siguiente"
                        )
                    }
                    val shareUrl = app.sourceCodeUrl.ifBlank { app.webSiteUrl.ifBlank { app.repoBaseUrl } }
                    if (shareUrl.isNotBlank()) {
                        TvAdaptiveIconButton(
                            onClick = { openUrl(shareUrl) },
                            isTvMode = isTvMode
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = "Abrir en navegador"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val detailScrollState = rememberScrollState()
        LaunchedEffect(app.key) {
            detailScrollState.scrollTo(0)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(detailScrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TransferProgressBanner(
                progress = transferProgress,
                onCancel = onCancelTransfer
            )

            // Header Card (Droid-ify / F-Droid style)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("repo_detail_header_card")
                    .horizontalAppSwipe(
                        hasPreviousApp = hasPreviousApp,
                        hasNextApp = hasNextApp,
                        onPreviousApp = onPreviousApp,
                        onNextApp = onNextApp
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StoreAppIcon(
                            name = app.name,
                            iconUrl = app.iconUrl,
                            fallbackIconUrl = app.fallbackIconUrl,
                            imageLoader = imageLoader,
                            size = 80.dp,
                            cornerRadius = 20.dp
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.name,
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
                            if (app.authorName.isNotBlank()) {
                                Text(
                                    text = "Por ${app.authorName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = app.repoName,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (app.license.isNotBlank()) {
                                    StatusPill(
                                        text = app.license,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = SdkVersionUtil.formatMinSdk(app.latest.minSdk),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (installedApp?.installedOriginRepoName?.isNotBlank() == true) {
                                    StatusPill(
                                        text = "Instalada desde ${installedApp.installedOriginRepoName}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.testTag("repo_detail_origin_pill")
                                    )
                                }
                                if (latestStatus == RepoUpdateDownloadStatus.DOWNLOADED) {
                                    StatusPill(
                                        text = "APK descargado",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.testTag("repo_detail_downloaded_pill")
                                    )
                                }
                            }
                        }
                    }

                    if (!latestSignatureCompatible) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repo_detail_signature_warning")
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
                                    text = latestIncompatibilityReason.ifBlank {
                                        "La firma instalada no coincide con la de ${app.repoName}."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Primary Install / Update / Open / Uninstall buttons
                    val isBusyWithLatest = transferProgress.isActive ||
                        latestStatus == RepoUpdateDownloadStatus.DOWNLOADING ||
                        latestStatus == RepoUpdateDownloadStatus.INSTALLING
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onInstallVersion(app, app.latest) },
                            enabled = !isBusyWithLatest && latestSignatureCompatible,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("repo_detail_install_button")
                        ) {
                            Icon(
                                imageVector = when {
                                    !latestSignatureCompatible -> Icons.Default.Warning
                                    latestStatus == RepoUpdateDownloadStatus.DOWNLOADED ||
                                        latestStatus == RepoUpdateDownloadStatus.INSTALLING -> Icons.Default.InstallMobile
                                    hasUpdate -> Icons.Default.Update
                                    else -> Icons.Default.Download
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    !latestSignatureCompatible -> "Firma incompatible"
                                    latestStatus == RepoUpdateDownloadStatus.DOWNLOADING ->
                                        "Descargando (${latestItemState.progressPercent}%)…"
                                    latestStatus == RepoUpdateDownloadStatus.INSTALLING ->
                                        "Instalando…"
                                    latestStatus == RepoUpdateDownloadStatus.DOWNLOADED && hasUpdate ->
                                        "Instalar actualización v${app.latest.versionName}"
                                    latestStatus == RepoUpdateDownloadStatus.DOWNLOADED ->
                                        "Instalar APK descargado"
                                    hasUpdate -> "Actualizar a v${app.latest.versionName}"
                                    isSameInstalled -> "Reinstalar v${app.latest.versionName}"
                                    else -> "Instalar (${SdkVersionUtil.formatFileSize(app.latest.sizeBytes)})"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (installedApp != null) {
                            OutlinedButton(
                                onClick = { onOpenInstalledApp(app.packageName) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("Abrir", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onDownloadVersion(app, app.latest) },
                                enabled = !isBusyWithLatest,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("repo_detail_download_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Descargar", maxLines = 1)
                            }
                            IconButton(
                                onClick = { onUninstallApp(app.packageName) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Desinstalar",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (!latestSignatureCompatible || app.hasMultipleApkOptions) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showApkChooserDialog = true },
                            enabled = !isBusyWithLatest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repo_detail_choose_apk_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (!latestSignatureCompatible) {
                                    "Elegir APK para descargar"
                                } else {
                                    "Elegir APK (${app.allSelectableApkChoices.size} opciones)"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Stats Strip: Versión, Tamaño, Descargas, Actualizado
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)) {
                    RepoStatCell(
                        label = "VERSIÓN",
                        value = "v${app.latest.versionName}",
                        modifier = Modifier.weight(1f)
                    )
                    RepoStatCell(
                        label = "TAMAÑO",
                        value = SdkVersionUtil.formatFileSize(app.latest.sizeBytes),
                        modifier = Modifier.weight(1f)
                    )
                    RepoStatCell(
                        label = "DESCARGAS",
                        value = app.downloadsCount?.toString() ?: "Directa",
                        modifier = Modifier.weight(1f)
                    )
                    val dateStr = if (app.lastUpdatedMillis > 0L) {
                        SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(app.lastUpdatedMillis))
                    } else "—"
                    RepoStatCell(
                        label = "ACTUALIZADO",
                        value = dateStr,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Screenshots Carousel ("imágenes de la app")
            if (app.screenshots.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Capturas de pantalla",
                        style = MaterialTheme.typography.titleLarge
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(app.screenshots.size) { index ->
                            val shotUrl = app.screenshots[index]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(280.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { previewScreenshotIndex = index }
                                    .testTag("repo_screenshot_$index")
                            ) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(shotUrl)
                                        .crossfade(false)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = "Captura ${index + 1} de ${app.name}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    loading = {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Text Description ("Acerca de esta aplicación") with Translate button
            if (app.summary.isNotBlank() || app.description.isNotBlank()) {
                val isTranslated = translationState?.isShowingTranslated == true
                val isTranslating = translationState?.isTranslating == true
                val shownSummary = if (isTranslated && translationState?.translatedSummary?.isNotBlank() == true) {
                    translationState.translatedSummary
                } else {
                    app.summary
                }
                val shownDescription = if (isTranslated && translationState?.translatedDescription?.isNotBlank() == true) {
                    translationState.translatedDescription
                } else {
                    app.description
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Acerca de esta aplicación",
                                style = MaterialTheme.typography.titleLarge
                            )
                            if (isTranslated) {
                                StatusPill(
                                    text = "ES",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        IconButton(
                            onClick = onTranslateAbout,
                            enabled = !isTranslating,
                            modifier = Modifier.testTag("repo_detail_translate_button")
                        ) {
                            if (isTranslating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = if (isTranslated) {
                                        "Ver texto original"
                                    } else {
                                        "Traducir al español con LibreTranslate"
                                    },
                                    tint = if (isTranslated) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (shownSummary.isNotBlank()) {
                                Text(
                                    text = shownSummary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (shownDescription.isNotBlank()) {
                                Text(
                                    text = shownDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            translationState?.errorMessage?.takeIf { it.isNotBlank() }?.let { errMsg ->
                                Text(
                                    text = "Error de traducción: $errMsg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Enlaces ("debajo Enlaces, que remitirá a los link como el código, ...")
            if (links.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enlaces",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            links.forEachIndexed { index, (label, url, icon) ->
                                if (index > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                RepoLinkRow(
                                    label = label,
                                    url = url,
                                    icon = icon,
                                    onClick = { openUrl(url) }
                                )
                            }
                        }
                    }
                }
            }

            // Permisos ("Permisos")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Permisos",
                    style = MaterialTheme.typography.titleLarge
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = app.latest.permissions.isNotEmpty()) {
                                    permissionsExpanded = !permissionsExpanded
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (app.latest.permissions.isEmpty()) {
                                    "Esta versión no solicita permisos especiales"
                                } else {
                                    "${app.latest.permissions.size} permiso(s) solicitado(s)"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (app.latest.permissions.isNotEmpty()) {
                                Icon(
                                    imageVector = if (permissionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (permissionsExpanded) "Ocultar permisos" else "Mostrar permisos"
                                )
                            }
                        }

                        AnimatedVisibility(visible = permissionsExpanded && app.latest.permissions.isNotEmpty()) {
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                app.latest.permissions.forEach { perm ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = formatPermissionLabel(perm),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = perm,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Versiones anteriores ("y debajo las diferentes anteriores versiones de la aplicación")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versiones (${app.versions.size})",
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
                            val isInstalledVer = installedApp?.let { inst ->
                                if (app.isGitHubSource || version.isSyntheticVersionCode) {
                                    RepoVersionCompareUtil.compareVersionNames(version.versionName, inst.versionName) == 0
                                } else {
                                    inst.versionCode == version.versionCode
                                }
                            } == true
                            val isDownloadedVer = updateItemState?.versionCode == version.versionCode &&
                                updateItemState.status == RepoUpdateDownloadStatus.DOWNLOADED
                            val isVerCompatible = installedApp == null || RepoSignatureUtil.checkSignatureCompatibility(
                                installed = installedApp,
                                candidateApp = app,
                                candidateVersion = version,
                                resolvedOriginId = installedApp.installedOriginRepoId,
                                resolvedOriginName = installedApp.installedOriginRepoName
                            ).first
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "v${version.versionName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (index == 0) {
                                            StatusPill(
                                                text = "Sugerida",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        if (isInstalledVer) {
                                            StatusPill(
                                                text = "Instalada",
                                                containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                                contentColor = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        if (isDownloadedVer) {
                                            StatusPill(
                                                text = "Descargado",
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                    val dateText = if (version.addedMillis > 0L) {
                                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(version.addedMillis))
                                    } else "—"
                                    Text(
                                        text = "Código ${version.versionCode} · $dateText · ${SdkVersionUtil.formatFileSize(version.sizeBytes)} · ${SdkVersionUtil.formatMinSdk(version.minSdk)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                val assetChoices = version.availableApkChoices()
                                OutlinedButton(
                                    onClick = {
                                        if (assetChoices.size > 1) {
                                            showApkChooserDialog = true
                                        } else {
                                            onInstallVersion(app, version)
                                        }
                                    },
                                    enabled = !transferProgress.isActive && (isVerCompatible || assetChoices.size > 1),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (!isVerCompatible) Icons.Default.Warning else if (isDownloadedVer) Icons.Default.InstallMobile else Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        when {
                                            assetChoices.size > 1 -> "Elegir APK (${assetChoices.size})"
                                            !isVerCompatible -> "Firma distinta"
                                            else -> "Instalar"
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

    if (showApkChooserDialog) {
        RepoApkAssetChooserDialog(
            app = app,
            isSignatureCompatible = latestSignatureCompatible,
            isTvMode = isTvMode,
            onDismiss = { showApkChooserDialog = false },
            onSelectApk = { selectedVer, selectedAsset ->
                showApkChooserDialog = false
                onInstallApkChoice(app, selectedVer, selectedAsset, !latestSignatureCompatible)
            }
        )
    }

    previewScreenshotIndex?.let { initialIdx ->
        if (app.screenshots.isNotEmpty()) {
            val safeStart = initialIdx.coerceIn(0, app.screenshots.lastIndex)
            val pagerState = rememberPagerState(
                initialPage = safeStart,
                pageCount = { app.screenshots.size }
            )
            val scope = rememberCoroutineScope()

            Dialog(
                onDismissRequest = { previewScreenshotIndex = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("repo_fullscreen_screenshot_pager")
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { previewScreenshotIndex = null },
                            contentAlignment = Alignment.Center
                        ) {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(app.screenshots[page])
                                    .crossfade(false)
                                    .build(),
                                imageLoader = imageLoader,
                                contentDescription = "Vista previa de captura ${page + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 48.dp),
                                loading = {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Color.White)
                                    }
                                }
                            )
                        }
                    }

                    // Close button
                    IconButton(
                        onClick = { previewScreenshotIndex = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .testTag("repo_fullscreen_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar vista previa",
                            tint = Color.White
                        )
                    }

                    // Bottom indicator + prev/next arrows for TV / quick tap
                    if (app.screenshots.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage > 0) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    }
                                },
                                enabled = pagerState.currentPage > 0
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Imagen anterior",
                                    tint = if (pagerState.currentPage > 0) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1} / ${app.screenshots.size}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage < app.screenshots.lastIndex) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                },
                                enabled = pagerState.currentPage < app.screenshots.lastIndex
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Imagen siguiente",
                                    tint = if (pagerState.currentPage < app.screenshots.lastIndex) Color.White else Color.White.copy(alpha = 0.35f)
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
private fun RepoStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RepoLinkRow(
    label: String,
    url: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Abrir enlace",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun formatPermissionLabel(permission: String): String {
    val shortName = permission.substringAfterLast('.')
    return when (shortName) {
        "INTERNET" -> "Acceso completo a internet"
        "ACCESS_NETWORK_STATE" -> "Ver conexiones de red"
        "ACCESS_WIFI_STATE" -> "Ver conexiones Wi-Fi"
        "CAMERA" -> "Tomar fotos y vídeos (Cámara)"
        "RECORD_AUDIO" -> "Grabar audio (Micrófono)"
        "ACCESS_FINE_LOCATION" -> "Ubicación precisa (GPS)"
        "ACCESS_COARSE_LOCATION" -> "Ubicación aproximada"
        "READ_EXTERNAL_STORAGE" -> "Leer almacenamiento externo"
        "WRITE_EXTERNAL_STORAGE" -> "Modificar almacenamiento externo"
        "POST_NOTIFICATIONS" -> "Enviar notificaciones"
        "FOREGROUND_SERVICE" -> "Ejecutar servicio en primer plano"
        "WAKE_LOCK" -> "Evitar que el dispositivo entre en reposo"
        "RECEIVE_BOOT_COMPLETED" -> "Ejecutarse al iniciar el dispositivo"
        "VIBRATE" -> "Controlar la vibración"
        "REQUEST_INSTALL_PACKAGES" -> "Solicitar instalación de paquetes"
        "QUERY_ALL_PACKAGES" -> "Consultar aplicaciones instaladas"
        "BLUETOOTH", "BLUETOOTH_CONNECT", "BLUETOOTH_SCAN" -> "Conectividad Bluetooth"
        "NFC" -> "Controlar NFC"
        else -> shortName.replace('_', ' ').lowercase(Locale.getDefault())
            .replaceFirstChar { it.uppercase() }
    }
}
