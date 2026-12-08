package com.mypurse.vault.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import com.mypurse.vault.BuildConfig
import com.mypurse.vault.data.VaultRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SecureDialogWindow() {
    if (BuildConfig.DEBUG) return
    val view = LocalView.current
    val dialogWindow = remember(view) {
        generateSequence(view.parent) { it.parent }
            .filterIsInstance<DialogWindowProvider>()
            .firstOrNull()
            ?.window
    }
    DisposableEffect(dialogWindow) {
        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {}
    }
}

@Composable
fun ToolIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) colors.primaryContainer else colors.surface.copy(alpha = 0f),
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.38f)
        ),
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(22.dp)
        )
    }
}

private fun sensitiveExtras(): PersistableBundle = PersistableBundle().apply {
    val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ClipDescription.EXTRA_IS_SENSITIVE
    } else {
        "android.content.extra.IS_SENSITIVE"
    }
    putBoolean(key, true)
}

@Composable
fun CopyButton(label: String, value: String, sensitive: Boolean = false) {
    if (value.isBlank()) return
    val context = LocalContext.current
    var copied by remember(value) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = {
            val clip = ClipData.newPlainText(label, value)
            if (sensitive) clip.description.extras = sensitiveExtras()
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(clip)
            copied = true
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
            }
        },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (copied) colors.secondaryContainer else colors.surfaceContainerHigh,
            contentColor = if (copied) colors.onSecondaryContainer else colors.onSurfaceVariant
        ),
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = "Copy $label" }
    ) {
        AnimatedContent(targetState = copied, label = "CopyState") { isCopied ->
            if (isCopied) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            } else {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun CopyField(label: String, value: String, sensitive: Boolean = false, display: String = value) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (value.isBlank()) "Not added" else display,
                style = MaterialTheme.typography.bodyLarge.tabular(),
                color = if (value.isBlank()) colors.onSurfaceVariant.copy(alpha = 0.7f) else colors.onSurface
            )
        }
        CopyButton(label = label, value = value, sensitive = sensitive)
    }
}

@Composable
fun CopyImageButton(id: String, repository: VaultRepository, side: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copying by remember { mutableStateOf(false) }
    var copied by remember(id, side) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    val colors = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = {
            if (!copying) {
                scope.launch {
                    copying = true
                    try {
                        val doc = repository.dao.document(id) ?: error("Image unavailable")
                        val file = repository.decryptedFile(doc, share = true)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val clip = ClipData.newUri(context.contentResolver, "$side image", uri)
                        clip.description.extras = sensitiveExtras()
                        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        manager.setPrimaryClip(clip)
                        copied = true
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, "Image copied", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Cannot copy image", Toast.LENGTH_SHORT).show()
                    } finally {
                        copying = false
                    }
                }
            }
        },
        enabled = !copying,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (copied) colors.secondaryContainer else colors.surfaceContainerHigh,
            contentColor = if (copied) colors.onSecondaryContainer else colors.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "Copy $side image" }
    ) {
        if (copying) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(if (copied) "Copied" else "Copy ${side.lowercase()}")
    }
}

@Composable
fun EmptyVault(
    tab: Int,
    filtered: Boolean,
    modifier: Modifier = Modifier,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val icon = when {
        filtered -> Icons.Rounded.SearchOff
        tab == 0 -> Icons.Rounded.CreditCard
        else -> Icons.Rounded.Description
    }
    val heading = when {
        filtered && tab == 0 -> "No matching cards"
        filtered -> "No matching documents"
        tab == 0 -> "No cards yet"
        else -> "No documents yet"
    }
    val subtitle = when {
        filtered -> "Try a different search term or clear your active filters."
        tab == 0 -> "Store bank cards or front and back IDs securely on this device."
        else -> "Import PDF, JPEG, PNG, or WebP files up to 100 MB."
    }
    val ctaLabel = when {
        filtered -> "Clear filters"
        tab == 0 -> "Create your first card"
        else -> "Choose a document"
    }

    Surface(
        modifier = modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainerLow.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.outlineVariant),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text(
                text = heading,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = ctaLabel }
            ) {
                Text(ctaLabel)
            }
        }
    }
}
