package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.model.SdkVersionUtil
import com.example.model.SortMode
import com.example.model.TransferProgress
import com.example.model.UiFormFactorMode
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.abs

@Composable
fun StoreAppIcon(
    name: String,
    iconUrl: String?,
    imageLoader: ImageLoader,
    size: Dp = 54.dp,
    cornerRadius: Dp = 14.dp,
    fallbackIconUrl: String? = null
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    var useFallback by remember(iconUrl, fallbackIconUrl) { mutableStateOf(false) }
    val activeUrl = if (useFallback && !fallbackIconUrl.isNullOrBlank()) fallbackIconUrl else iconUrl

    if (!activeUrl.isNullOrBlank()) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(activeUrl)
                .crossfade(false)
                .build(),
            imageLoader = imageLoader,
            contentDescription = "Icono de $name",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant, shape),
            loading = {
                LetterAppBadge(name = name, size = size, cornerRadius = cornerRadius)
            },
            error = {
                if (!useFallback && !fallbackIconUrl.isNullOrBlank() && fallbackIconUrl != iconUrl) {
                    useFallback = true
                }
                LetterAppBadge(name = name, size = size, cornerRadius = cornerRadius)
            }
        )
    } else {
        LetterAppBadge(name = name, size = size, cornerRadius = cornerRadius)
    }
}

@Composable
fun LetterAppBadge(
    name: String,
    size: Dp = 54.dp,
    cornerRadius: Dp = 14.dp
) {
    val hue = remember(name) { (abs(name.hashCode()) % 360).toFloat() }
    val c1 = remember(hue) { Color.hsl(hue, 0.62f, 0.44f) }
    val c2 = remember(hue) { Color.hsl((hue + 40f) % 360f, 0.68f, 0.34f) }
    val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontSize = (size.value * 0.44f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InstalledAppIcon(
    packageName: String,
    appName: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    size: Dp = 50.dp,
    cornerRadius: Dp = 13.dp
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = loadIcon(packageName)
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "Icono de $appName",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        LetterAppBadge(name = appName, size = size, cornerRadius = cornerRadius)
    }
}

@Composable
fun TvAdaptiveCard(
    onClick: () -> Unit,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isTvMode && isFocused) 1.025f else 1f,
        animationSpec = spring(),
        label = "tv_card_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "tv_card_border"
    )
    val borderWidth = if (isFocused) 2.5.dp else if (selected) 1.5.dp else 1.dp

    Surface(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else containerColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = if (isFocused) 6.dp else 1.dp
    ) {
        content()
    }
}

@Composable
fun TvAdaptiveButton(
    onClick: () -> Unit,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isTvMode && isFocused) 1.035f else 1f,
        animationSpec = spring(),
        label = "tv_btn_scale"
    )
    val focusBorder = if (isTvMode && isFocused) {
        BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
    } else null

    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        border = focusBorder,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        modifier = modifier.scale(scale),
        content = content
    )
}

@Composable
fun TvAdaptiveOutlinedButton(
    onClick: () -> Unit,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isTvMode && isFocused) 1.035f else 1f,
        animationSpec = spring(),
        label = "tv_obtn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isTvMode && isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        },
        label = "tv_obtn_border"
    )
    val containerColor = if (isTvMode && isFocused) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = containerColor),
        border = BorderStroke(if (isTvMode && isFocused) 2.5.dp else 1.dp, borderColor),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        modifier = modifier.scale(scale),
        content = content
    )
}

@Composable
fun TvAdaptiveIconButton(
    onClick: () -> Unit,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isTvMode && isFocused) 1.08f else 1f,
        animationSpec = spring(),
        label = "tv_ibtn_scale"
    )
    val focusModifier = if (isTvMode && isFocused) {
        Modifier
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), CircleShape)
            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        Modifier
    }

    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .scale(scale)
            .then(focusModifier),
        content = content
    )
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TransferProgressBanner(
    progress: TransferProgress,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null
) {
    if (!progress.isActive) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progress.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (progress.totalBytes > 0L) {
                        val pct = (progress.fraction * 100).toInt()
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (progress.isCancellable && onCancel != null) {
                        TextButton(
                            onClick = onCancel,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("transfer_cancel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancelar",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Cancelar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            if (progress.detail.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = progress.detail,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            if (progress.fraction >= 0f) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${SdkVersionUtil.formatFileSize(progress.bytesTransferred)} / ${SdkVersionUtil.formatFileSize(progress.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }
        }
    }
}

@Composable
fun SortPickerButton(
    currentSort: SortMode,
    onSelectSort: (SortMode) -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false
) {
    var showDialog by remember { mutableStateOf(false) }

    TvAdaptiveOutlinedButton(
        onClick = { showDialog = true },
        isTvMode = isTvMode,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Sort,
            contentDescription = "Ordenar",
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = currentSort.label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Ordenar por") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SortMode.entries.forEach { mode ->
                        val selected = mode == currentSort
                        TvAdaptiveCard(
                            onClick = {
                                onSelectSort(mode)
                                showDialog = false
                            },
                            isTvMode = isTvMode,
                            selected = selected,
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TvAdaptiveOutlinedButton(
                    onClick = { showDialog = false },
                    isTvMode = isTvMode
                ) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
fun UsageStatsPermissionBanner(
    onGrantPermission: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Permiso requerido para leer caché",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Concede Acceso de uso para obtener el tamaño de caché real de las apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(8.dp))
            TvAdaptiveButton(
                onClick = onGrantPermission,
                isTvMode = isTvMode,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Permitir")
            }
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    val openExternalUrl: (String) -> Unit = remember(context) {
        { rawUrl ->
            val normalized = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    }
                    Text(
                        text = buildInlineMarkdown(block.text, codeBg, primary, openExternalUrl),
                        style = style,
                        color = onSurface
                    )
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, codeBg, primary, openExternalUrl),
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurface
                    )
                }
                is MdBlock.ListItem -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = block.bullet,
                            style = MaterialTheme.typography.bodyLarge,
                            color = primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, codeBg, primary, openExternalUrl),
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(codeBg.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .background(primary)
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, codeBg, primary, openExternalUrl),
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                is MdBlock.CodeBlock -> {
                    Surface(
                        color = codeBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.code,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                MdBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class ListItem(val bullet: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class CodeBlock(val code: String) : MdBlock
    data object Divider : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val out = mutableListOf<MdBlock>()
    var inCode = false
    val codeBuf = StringBuilder()
    val paraBuf = StringBuilder()

    fun flushPara() {
        val text = paraBuf.toString().trim()
        if (text.isNotEmpty()) {
            out.add(MdBlock.Paragraph(text))
        }
        paraBuf.clear()
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            flushPara()
            if (inCode) {
                out.add(MdBlock.CodeBlock(codeBuf.toString().trimEnd()))
                codeBuf.clear()
                inCode = false
            } else {
                inCode = true
            }
            continue
        }
        if (inCode) {
            codeBuf.appendLine(line)
            continue
        }
        if (trimmed.isEmpty()) {
            flushPara()
            continue
        }
        if (trimmed.matches(Regex("""^(-{3,}|\*{3,}|_{3,})$"""))) {
            flushPara()
            out.add(MdBlock.Divider)
            continue
        }
        val headingMatch = Regex("""^(#{1,6})\s+(.*)$""").matchEntire(trimmed)
        if (headingMatch != null) {
            flushPara()
            out.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            continue
        }
        if (trimmed.startsWith(">")) {
            flushPara()
            out.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            continue
        }
        val ulMatch = Regex("""^[-*+]\s+(.*)$""").matchEntire(trimmed)
        if (ulMatch != null) {
            flushPara()
            out.add(MdBlock.ListItem("•", ulMatch.groupValues[1]))
            continue
        }
        val olMatch = Regex("""^(\d+[.)])\s+(.*)$""").matchEntire(trimmed)
        if (olMatch != null) {
            flushPara()
            out.add(MdBlock.ListItem(olMatch.groupValues[1], olMatch.groupValues[2]))
            continue
        }
        if (paraBuf.isNotEmpty()) paraBuf.append(' ')
        paraBuf.append(trimmed)
    }
    flushPara()
    if (inCode && codeBuf.isNotEmpty()) {
        out.add(MdBlock.CodeBlock(codeBuf.toString().trimEnd()))
    }
    return out
}

private fun buildInlineMarkdown(
    text: String,
    codeBg: Color,
    linkColor: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex(
        """(`[^`]+`|\*\*[^*]+\*\*|__[^_]+__|~~[^~]+~~|\*[^*\n]+\*|\[([^\]]+)\]\(([^)]+)\)|https?://[^\s<>\)\]]+)"""
    )
    var cursor = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            (token.startsWith("**") && token.endsWith("**")) || (token.startsWith("__") && token.endsWith("__")) -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("~~") && token.endsWith("~~") -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("*") && token.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            token.startsWith("[") -> {
                val label = match.groupValues[2]
                val url = match.groupValues[3]
                withLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        ),
                        linkInteractionListener = { onOpenUrl(url) }
                    )
                ) {
                    append(label)
                }
            }
            token.startsWith("http://", ignoreCase = true) || token.startsWith("https://", ignoreCase = true) -> {
                withLink(
                    LinkAnnotation.Url(
                        url = token,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        ),
                        linkInteractionListener = { onOpenUrl(token) }
                    )
                ) {
                    append(token)
                }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

/**
 * Allows Android TV on-screen keyboard Enter/Next/Done keys, hardware Enter/Tab/Escape,
 * and remote D-pad Up/Down arrows to exit a single-line TextField so focus can advance
 * cleanly through credential fields and action buttons.
 */
fun Modifier.tvTextFieldExit(
    isFinalField: Boolean = false,
    nextFocusRequester: FocusRequester? = null,
    previousFocusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null
): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val view = LocalView.current

    fun hideIme() {
        keyboardController?.hide()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun moveForward() {
        if (isFinalField) {
            hideIme()
        }
        val movedToTarget = nextFocusRequester?.let {
            runCatching {
                it.requestFocus()
                true
            }.getOrDefault(false)
        } ?: false
        if (!movedToTarget) {
            if (!focusManager.moveFocus(FocusDirection.Down)) {
                if (!focusManager.moveFocus(FocusDirection.Next)) {
                    hideIme()
                    focusManager.clearFocus()
                }
            }
        }
        if (isFinalField) {
            onSubmit?.invoke()
        }
    }

    fun moveBackward() {
        val movedToTarget = previousFocusRequester?.let {
            runCatching {
                it.requestFocus()
                true
            }.getOrDefault(false)
        } ?: false
        if (!movedToTarget) {
            if (!focusManager.moveFocus(FocusDirection.Up)) {
                focusManager.moveFocus(FocusDirection.Previous)
            }
        }
    }

    onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type != KeyEventType.KeyDown) {
            return@onPreviewKeyEvent false
        }
        when (keyEvent.key) {
            Key.Enter, Key.NumPadEnter -> {
                moveForward()
                true
            }
            Key.Tab -> {
                if (keyEvent.isShiftPressed) moveBackward() else moveForward()
                true
            }
            Key.DirectionDown -> {
                moveForward()
                true
            }
            Key.DirectionUp -> {
                moveBackward()
                true
            }
            Key.Escape -> {
                hideIme()
                focusManager.clearFocus()
                true
            }
            else -> false
        }
    }
}

@Composable
fun rememberTvKeyboardActions(
    isFinalField: Boolean = false,
    nextFocusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null
): KeyboardActions {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val view = LocalView.current

    return remember(focusManager, keyboardController, context, view, isFinalField, nextFocusRequester, onSubmit) {
        fun hideIme() {
            keyboardController?.hide()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
        }

        fun moveForward() {
            if (isFinalField) {
                hideIme()
            }
            val movedToTarget = nextFocusRequester?.let {
                runCatching {
                    it.requestFocus()
                    true
                }.getOrDefault(false)
            } ?: false
            if (!movedToTarget) {
                if (!focusManager.moveFocus(FocusDirection.Down)) {
                    if (!focusManager.moveFocus(FocusDirection.Next)) {
                        hideIme()
                        focusManager.clearFocus()
                    }
                }
            }
            if (isFinalField) {
                onSubmit?.invoke()
            }
        }

        KeyboardActions(
            onNext = { moveForward() },
            onDone = { moveForward() },
            onSearch = { moveForward() },
            onGo = { moveForward() },
            onSend = { moveForward() }
        )
    }
}

@Composable
fun rememberIsTvMode(mode: UiFormFactorMode): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isHardwareTv = remember(configuration, context) {
        val isTvUiMode = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
        val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasTvFeature = context.packageManager.hasSystemFeature("android.hardware.type.television")
        isTvUiMode || hasLeanback || hasTvFeature
    }
    return when (mode) {
        UiFormFactorMode.AUTO -> isHardwareTv
        UiFormFactorMode.TV -> true
        UiFormFactorMode.MOBILE -> false
    }
}

/**
 * Adaptive text input field:
 * - On Mobile/Tablet (`isTvMode == false`), renders standard Material3 `OutlinedTextField` with
 *   IME/Enter focus advancement.
 * - On Android TV (`isTvMode == true`), renders a D-pad focusable outlined box that does NOT trap
 *   the remote or pop the keyboard while scrolling. Clicking OK opens a dedicated TV input dialog
 *   backed by native `EditText` with `IME_ACTION_DONE` so pressing Enter on the Android TV keyboard
 *   immediately confirms the text, closes the keyboard, and advances focus to the next credential.
 */
@Composable
fun TvAdaptiveOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isTvMode: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    isFinalField: Boolean = imeAction == ImeAction.Done || imeAction == ImeAction.Search,
    isError: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    focusRequester: FocusRequester? = null,
    nextFocusRequester: FocusRequester? = null,
    previousFocusRequester: FocusRequester? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    testTagName: String? = null
) {
    var showPassword by remember { mutableStateOf(false) }

    if (!isTvMode) {
        val fieldModifier = modifier
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .let {
                if (singleLine) {
                    it.tvTextFieldExit(
                        isFinalField = isFinalField,
                        nextFocusRequester = nextFocusRequester,
                        previousFocusRequester = previousFocusRequester
                    )
                } else {
                    it
                }
            }
            .let { if (testTagName != null) it.testTag(testTagName) else it }

        val resolvedTrailing: (@Composable () -> Unit)? = trailingIcon ?: if (isPassword) {
            {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showPassword) "Ocultar" else "Mostrar"
                    )
                }
            }
        } else null

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            } else null,
            leadingIcon = leadingIcon,
            trailingIcon = resolvedTrailing,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            textStyle = textStyle,
            visualTransformation = if (isPassword && !showPassword) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction
            ),
            keyboardActions = if (singleLine) {
                rememberTvKeyboardActions(
                    isFinalField = isFinalField,
                    nextFocusRequester = nextFocusRequester
                )
            } else {
                KeyboardActions.Default
            },
            modifier = fieldModifier
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var showTvEditor by remember { mutableStateOf(false) }
    var pendingFocusTarget by remember { mutableStateOf<FocusRequester?>(null) }
    var pendingWindowRestoreTarget by remember { mutableStateOf<FocusRequester?>(null) }
    val ownFocusRequester = focusRequester ?: remember { FocusRequester() }
    val windowInfo = LocalWindowInfo.current
    val hostView = LocalView.current

    LaunchedEffect(showTvEditor, pendingFocusTarget) {
        val target = pendingFocusTarget
        if (!showTvEditor && target != null) {
            withFrameNanos { }
            runCatching {
                hostView.requestFocus()
                target.requestFocus()
            }
            pendingFocusTarget = null
            if (!windowInfo.isWindowFocused) {
                pendingWindowRestoreTarget = target
            }
        }
    }

    LaunchedEffect(showTvEditor, pendingWindowRestoreTarget, windowInfo.isWindowFocused) {
        val restoreTarget = pendingWindowRestoreTarget
        if (!showTvEditor && restoreTarget != null && windowInfo.isWindowFocused) {
            withFrameNanos { }
            runCatching {
                hostView.requestFocus()
                restoreTarget.requestFocus()
            }
            pendingWindowRestoreTarget = null
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline
        },
        label = "tv_input_border"
    )
    val borderWidth = if (isFocused || isError) 2.5.dp else 1.dp

    val displayText = when {
        value.isEmpty() -> placeholder.ifBlank { "Pulsa OK para escribir…" }
        isPassword && !showPassword -> "•".repeat(value.length.coerceIn(1, 24))
        else -> value
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isFocused) 0.55f else 0.30f),
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .focusRequester(ownFocusRequester)
                .focusProperties {
                    if (nextFocusRequester != null) {
                        down = nextFocusRequester
                        next = nextFocusRequester
                    }
                    if (previousFocusRequester != null) {
                        up = previousFocusRequester
                        previous = previousFocusRequester
                    }
                }
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = { showTvEditor = true }
                )
                .let { if (testTagName != null) it.testTag(testTagName) else it }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (value.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = if (singleLine) 1 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Editar $label",
                    tint = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (isPassword) {
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = { showPassword = !showPassword },
                modifier = Modifier
                    .size(48.dp)
                    .focusProperties {
                        left = ownFocusRequester
                        if (nextFocusRequester != null) {
                            down = nextFocusRequester
                            next = nextFocusRequester
                        }
                        if (previousFocusRequester != null) {
                            up = previousFocusRequester
                            previous = previousFocusRequester
                        }
                    }
            ) {
                Icon(
                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (showPassword) "Ocultar" else "Mostrar",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            trailingIcon()
        }
    }

    if (showTvEditor) {
        TvTextEntryDialog(
            title = label,
            initialValue = value,
            placeholder = placeholder,
            singleLine = singleLine,
            isPassword = isPassword,
            keyboardType = keyboardType,
            onDismiss = {
                showTvEditor = false
                pendingFocusTarget = ownFocusRequester
            },
            onConfirm = { committedValue ->
                onValueChange(committedValue)
                showTvEditor = false
                pendingFocusTarget = nextFocusRequester ?: ownFocusRequester
            }
        )
    }
}

@Composable
private fun TvTextEntryDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    singleLine: Boolean,
    isPassword: Boolean,
    keyboardType: KeyboardType,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var draft by remember(initialValue) { mutableStateOf(initialValue) }
    var revealPassword by remember { mutableStateOf(false) }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }

    val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColorArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    fun finishConfirm(latest: String) {
        editTextRef?.let { et ->
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(et.windowToken, 0)
            et.clearFocus()
        }
        onConfirm(latest)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(16.dp)
                .testTag("tv_text_entry_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isPassword) {
                        IconButton(onClick = { revealPassword = !revealPassword }) {
                            Icon(
                                imageVector = if (revealPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (revealPassword) "Ocultar" else "Mostrar"
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("tv_text_entry_edittext"),
                        factory = { ctx ->
                            var confirmedOnce = false
                            var enterDownSeen = false
                            EditText(ctx).apply {
                                editTextRef = this
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                setTextColor(textColorArgb)
                                setHintTextColor(hintColorArgb)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                hint = placeholder
                                isSingleLine = singleLine
                                if (!singleLine) {
                                    minLines = 3
                                    maxLines = 6
                                    gravity = Gravity.TOP or Gravity.START
                                }
                                inputType = when {
                                    !singleLine -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                                    isPassword && !revealPassword -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                                    isPassword && revealPassword -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                    keyboardType == KeyboardType.Uri -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                                    else -> InputType.TYPE_CLASS_TEXT
                                }
                                imeOptions = if (singleLine) {
                                    EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_FULLSCREEN
                                } else {
                                    EditorInfo.IME_ACTION_NONE or EditorInfo.IME_FLAG_NO_FULLSCREEN
                                }
                                setText(initialValue)
                                setSelection(initialValue.length)

                                addTextChangedListener(object : TextWatcher {
                                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                    override fun afterTextChanged(s: Editable?) {
                                        draft = s?.toString().orEmpty()
                                    }
                                })

                                fun submitFromIme() {
                                    if (confirmedOnce) return
                                    confirmedOnce = true
                                    val valueNow = text?.toString().orEmpty()
                                    draft = valueNow
                                    finishConfirm(valueNow)
                                }

                                if (singleLine) {
                                    setOnEditorActionListener { _, actionId, event ->
                                        val isEnterKey = event != null && (
                                            event.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                                                event.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                                            )
                                        val isDoneAction = actionId == EditorInfo.IME_ACTION_DONE ||
                                            actionId == EditorInfo.IME_ACTION_NEXT ||
                                            actionId == EditorInfo.IME_ACTION_GO ||
                                            actionId == EditorInfo.IME_ACTION_SEARCH ||
                                            actionId == EditorInfo.IME_ACTION_SEND
                                        if (isDoneAction || (isEnterKey && event?.action == android.view.KeyEvent.ACTION_UP)) {
                                            submitFromIme()
                                            true
                                        } else isEnterKey && event?.action == android.view.KeyEvent.ACTION_DOWN
                                    }

                                    setOnKeyListener { _, keyCode, event ->
                                        if (keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                                            keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                                        ) {
                                            when (event.action) {
                                                android.view.KeyEvent.ACTION_DOWN -> {
                                                    enterDownSeen = true
                                                    true
                                                }
                                                android.view.KeyEvent.ACTION_UP -> {
                                                    if (enterDownSeen || event.flags and android.view.KeyEvent.FLAG_SOFT_KEYBOARD != 0) {
                                                        enterDownSeen = false
                                                        submitFromIme()
                                                    }
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else {
                                            false
                                        }
                                    }
                                }

                                isFocusable = true
                                isFocusableInTouchMode = true
                                post {
                                    requestFocus()
                                    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                                }
                            }
                        },
                        update = { et ->
                            et.setTextColor(textColorArgb)
                            et.setHintTextColor(hintColorArgb)
                            if (isPassword && singleLine) {
                                val desiredType = if (revealPassword) {
                                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                } else {
                                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                                }
                                if (et.inputType != desiredType) {
                                    val sel = et.selectionEnd.coerceAtLeast(0)
                                    et.inputType = desiredType
                                    et.setSelection(sel.coerceAtMost(et.text?.length ?: 0))
                                }
                            }
                        }
                    )
                }

                Text(
                    text = if (singleLine) {
                        "Pulsa Enter / Listo en el teclado de Android TV o «Aceptar» para confirmar y salir."
                    } else {
                        "Pulsa «Aceptar» cuando termines de escribir."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvAdaptiveOutlinedButton(
                        onClick = onDismiss,
                        isTvMode = true,
                        modifier = Modifier.testTag("tv_text_entry_cancel")
                    ) {
                        Text("Cancelar")
                    }
                    Spacer(Modifier.width(8.dp))
                    TvAdaptiveButton(
                        onClick = { finishConfirm(editTextRef?.text?.toString() ?: draft) },
                        isTvMode = true,
                        modifier = Modifier.testTag("tv_text_entry_confirm")
                    ) {
                        Text("Aceptar")
                    }
                }
            }
        }
    }
}

@Composable
fun ListScrollEdgeButtons(
    totalItems: Int,
    listState: LazyListState?,
    gridState: LazyGridState?,
    isTvMode: Boolean,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    bottomEndOffset: Dp = 0.dp
) {
    if (totalItems <= 0) return
    val scope = rememberCoroutineScope()

    val scrollToStart: () -> Unit = {
        scope.launch {
            if (isTvMode && gridState != null) {
                if (gridState.firstVisibleItemIndex > 24) {
                    gridState.scrollToItem(16)
                }
                gridState.animateScrollToItem(0)
            } else if (listState != null) {
                if (listState.firstVisibleItemIndex > 24) {
                    listState.scrollToItem(16)
                }
                listState.animateScrollToItem(0)
            } else if (gridState != null) {
                if (gridState.firstVisibleItemIndex > 24) {
                    gridState.scrollToItem(16)
                }
                gridState.animateScrollToItem(0)
            }
        }
    }

    val scrollToEnd: () -> Unit = {
        scope.launch {
            val lastIndex = (totalItems - 1).coerceAtLeast(0)
            if (isTvMode && gridState != null) {
                if (lastIndex - gridState.firstVisibleItemIndex > 24) {
                    gridState.scrollToItem((lastIndex - 16).coerceAtLeast(0))
                }
                gridState.animateScrollToItem(lastIndex)
            } else if (listState != null) {
                if (lastIndex - listState.firstVisibleItemIndex > 24) {
                    listState.scrollToItem((lastIndex - 16).coerceAtLeast(0))
                }
                listState.animateScrollToItem(lastIndex)
            } else if (gridState != null) {
                if (lastIndex - gridState.firstVisibleItemIndex > 24) {
                    gridState.scrollToItem((lastIndex - 16).coerceAtLeast(0))
                }
                gridState.animateScrollToItem(lastIndex)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SmallFloatingActionButton(
            onClick = scrollToStart,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.primary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 14.dp)
                .minimumInteractiveComponentSize()
                .testTag("${tagPrefix}_scroll_top_button")
        ) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = "Ir al inicio del listado"
            )
        }

        SmallFloatingActionButton(
            onClick = scrollToEnd,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.primary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 14.dp + bottomEndOffset)
                .minimumInteractiveComponentSize()
                .testTag("${tagPrefix}_scroll_bottom_button")
        ) {
            Icon(
                imageVector = Icons.Default.ArrowDownward,
                contentDescription = "Ir al final del listado"
            )
        }
    }
}

fun Modifier.horizontalAppSwipe(
    hasPreviousApp: Boolean,
    hasNextApp: Boolean,
    onPreviousApp: () -> Unit,
    onNextApp: () -> Unit
): Modifier = composed {
    val currentHasPrev by rememberUpdatedState(hasPreviousApp)
    val currentHasNext by rememberUpdatedState(hasNextApp)
    val currentOnPrev by rememberUpdatedState(onPreviousApp)
    val currentOnNext by rememberUpdatedState(onNextApp)
    val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }

    pointerInput(Unit) {
        var totalDrag = 0f
        detectHorizontalDragGestures(
            onDragStart = { totalDrag = 0f },
            onDragCancel = { totalDrag = 0f },
            onHorizontalDrag = { _, dragAmount ->
                totalDrag += dragAmount
            },
            onDragEnd = {
                when {
                    totalDrag < -thresholdPx && currentHasNext -> currentOnNext()
                    totalDrag > thresholdPx && currentHasPrev -> currentOnPrev()
                }
                totalDrag = 0f
            }
        )
    }
}



