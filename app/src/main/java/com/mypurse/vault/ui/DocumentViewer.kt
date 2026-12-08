package com.mypurse.vault.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.mypurse.vault.data.VaultDocument
import com.mypurse.vault.data.VaultRepository
import com.mypurse.vault.data.readableSize
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

@Composable
fun DocumentViewer(
    doc: VaultDocument,
    repository: VaultRepository,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onBeforeShare: () -> Unit = {},
    onShareLaunchFailed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var file by remember(doc.id) { mutableStateOf<File?>(null) }
    var bitmap by remember(doc.id) { mutableStateOf<Bitmap?>(null) }
    var error by remember(doc.id) { mutableStateOf<String?>(null) }
    var shareError by remember(doc.id) { mutableStateOf<String?>(null) }
    var page by rememberSaveable(doc.id) { mutableIntStateOf(0) }
    var pageCount by remember(doc.id) { mutableIntStateOf(1) }
    var retryTick by remember(doc.id) { mutableIntStateOf(0) }
    var zoom by remember(doc.id) { mutableFloatStateOf(1f) }
    var pan by remember(doc.id) { mutableStateOf(Offset.Zero) }
    var sharing by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val latestBitmap by rememberUpdatedState(bitmap)
    val latestContainerSize by rememberUpdatedState(containerSize)

    fun clampPan(rawPan: Offset, targetZoom: Float): Offset {
        if (targetZoom <= 1f) return Offset.Zero
        val bmp = latestBitmap ?: return Offset.Zero
        val cw = latestContainerSize.width.toFloat()
        val ch = latestContainerSize.height.toFloat()
        if (cw <= 0f || ch <= 0f || bmp.width <= 0 || bmp.height <= 0) return Offset.Zero
        val fitScale = min(cw / bmp.width.toFloat(), ch / bmp.height.toFloat())
        val scaledW = bmp.width * fitScale * targetZoom
        val scaledH = bmp.height * fitScale * targetZoom
        val maxX = ((scaledW - cw) / 2f).coerceAtLeast(0f)
        val maxY = ((scaledH - ch) / 2f).coerceAtLeast(0f)
        return Offset(
            x = rawPan.x.coerceIn(-maxX, maxX),
            y = rawPan.y.coerceIn(-maxY, maxY)
        )
    }

    LaunchedEffect(doc.id, retryTick) {
        file = null
        bitmap = null
        error = null
        shareError = null
        pageCount = 1
        zoom = 1f
        pan = Offset.Zero
        var decoded: File? = null
        try {
            decoded = repository.decryptedFile(doc)
            file = decoded
        } catch (e: Exception) {
            error = e.message ?: "Cannot open this document."
        } finally {
            if (!isActive) decoded?.delete()
        }
    }

    LaunchedEffect(file, page, retryTick) {
        val currentFile = file ?: return@LaunchedEffect
        bitmap = null
        error = null
        zoom = 1f
        pan = Offset.Zero
        try {
            val result = repository.render(currentFile, doc.mime, page, width = 1600)
            bitmap = result.first
            pageCount = result.second
        } catch (e: Exception) {
            error = e.message ?: "Preview unavailable."
        }
    }

    DisposableEffect(file) {
        val current = file
        onDispose { current?.delete() }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SecureDialogWindow()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.onBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    ToolIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onClose)
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )
                    ToolIcon(Icons.Rounded.Edit, "Edit document", onClick = onEdit)
                    ToolIcon(
                        icon = if (doc.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        label = "Favorite document",
                        selected = doc.favorite,
                        onClick = onFavorite
                    )
                    if (sharing) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Sharing document" },
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary
                            )
                        }
                    } else {
                        ToolIcon(Icons.Rounded.Share, "Share document") {
                            scope.launch {
                                sharing = true
                                shareError = null
                                try {
                                    val exported = repository.decryptedFile(doc, share = true)
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.files",
                                        exported
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = doc.mime
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    onBeforeShare()
                                    try {
                                        context.startActivity(Intent.createChooser(intent, "Share document"))
                                    } catch (t: Throwable) {
                                        onShareLaunchFailed()
                                        throw t
                                    }
                                } catch (e: Exception) {
                                    shareError = e.message ?: "Cannot share this document."
                                } finally {
                                    sharing = false
                                }
                            }
                        }
                    }
                    ToolIcon(Icons.Rounded.DeleteOutline, "Delete document", onClick = onDelete)
                }

                HorizontalDivider(color = colors.outlineVariant)

                shareError?.let { message ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { shareError = null },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss share error",
                                    tint = colors.onErrorContainer
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { containerSize = it }
                        .pointerInput(doc.id) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (zoom > 1f) {
                                        zoom = 1f
                                        pan = Offset.Zero
                                    } else {
                                        zoom = 2.5f
                                        pan = clampPan(Offset.Zero, 2.5f)
                                    }
                                }
                            )
                        }
                        .pointerInput(doc.id) {
                            detectTransformGestures { _, movement, scale, _ ->
                                val nextZoom = (zoom * scale).coerceIn(1f, 5f)
                                zoom = nextZoom
                                pan = clampPan(pan + movement, nextZoom)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        bitmap != null -> Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = doc.title,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = pan.x
                                    translationY = pan.y
                                },
                            contentScale = ContentScale.Fit
                        )
                        error != null -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = error ?: "Preview unavailable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.error,
                                textAlign = TextAlign.Center
                            )
                            FilledTonalButton(
                                onClick = {
                                    error = null
                                    retryTick++
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                        else -> CircularProgressIndicator(color = colors.primary)
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                error = null
                                page--
                            },
                            enabled = page > 0,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                        }
                        Text(
                            text = "${page + 1} / $pageCount",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = colors.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                error = null
                                page++
                            },
                            enabled = page < pageCount - 1,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
                        }
                        Spacer(Modifier.size(4.dp))
                        ToolIcon(
                            icon = Icons.Rounded.CenterFocusStrong,
                            label = "Reset zoom",
                            enabled = zoom > 1f || pan != Offset.Zero
                        ) {
                            zoom = 1f
                            pan = Offset.Zero
                        }
                    }
                    Text(
                        text = "${doc.category} · ${readableSize(doc.size)}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
