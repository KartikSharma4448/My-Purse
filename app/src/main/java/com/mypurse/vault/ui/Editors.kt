package com.mypurse.vault.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.mypurse.vault.data.CardValidation
import com.mypurse.vault.data.VaultCard
import com.mypurse.vault.data.VaultDocument
import com.mypurse.vault.data.VaultRepository
import com.mypurse.vault.data.readableSize
import kotlinx.coroutines.isActive
import java.io.File
import java.util.UUID
import kotlin.math.min

private class CardNumberVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = buildString {
            raw.forEachIndexed { index, ch ->
                if (index > 0 && index % 4 == 0) append(' ')
                append(ch)
            }
        }
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, raw.length)
                val spaces = if (clamped <= 0) 0 else (clamped - 1) / 4
                return (clamped + spaces).coerceAtMost(formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, formatted.length)
                val spaces = clamped / 5
                return (clamped - spaces).coerceIn(0, raw.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

private fun formatExpiryInput(
    previous: String,
    incoming: TextFieldValue
): Pair<String, TextFieldValue> {
    val newText = incoming.text
    val digits = newText.filter(Char::isDigit).take(4)
    val isDeleting = newText.length < previous.length

    val formatted = when {
        digits.isEmpty() -> ""
        digits.length == 1 -> digits
        digits.length == 2 -> {
            when {
                isDeleting && previous.endsWith("/") && !newText.endsWith("/") -> digits
                isDeleting && previous.length > 3 && newText.endsWith("/") -> "$digits/"
                !isDeleting -> "$digits/"
                else -> digits
            }
        }
        else -> "${digits.substring(0, 2)}/${digits.substring(2)}"
    }

    val cursor = when {
        formatted != newText -> formatted.length
        else -> incoming.selection.end.coerceIn(0, formatted.length)
    }
    return formatted to TextFieldValue(formatted, TextRange(cursor))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardEditor(
    card: VaultCard?,
    repository: VaultRepository,
    onClose: () -> Unit,
    busy: Boolean,
    saveError: String?,
    onClearSaveError: () -> Unit = {},
    onLaunchPicker: () -> Unit = {},
    onSave: (VaultCard, Uri?, Uri?) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    val cardKey = card?.id ?: "__new_card__"

    var title by rememberSaveable(cardKey) { mutableStateOf(card?.title ?: "") }
    var bank by rememberSaveable(cardKey) { mutableStateOf(card?.bank ?: "") }
    var holder by rememberSaveable(cardKey) { mutableStateOf(card?.holder ?: "") }
    var number by rememberSaveable(cardKey) { mutableStateOf(card?.number ?: "") }
    var expiry by rememberSaveable(cardKey) { mutableStateOf(card?.expiry ?: "") }
    var expiryField by remember(cardKey) {
        mutableStateOf(TextFieldValue(expiry, TextRange(expiry.length)))
    }
    var notes by rememberSaveable(cardKey) { mutableStateOf(card?.notes ?: "") }
    var color by rememberSaveable(cardKey) { mutableIntStateOf((card?.color ?: 0).coerceIn(0, CardPalettes.lastIndex)) }
    var kind by rememberSaveable(cardKey) { mutableStateOf(card?.kind ?: "BANK") }
    var network by rememberSaveable(cardKey) { mutableStateOf(card?.network ?: "Visa") }
    var cvv by rememberSaveable(cardKey) { mutableStateOf(card?.cvv ?: "") }
    var front by rememberSaveable(cardKey) { mutableStateOf<Uri?>(null) }
    var back by rememberSaveable(cardKey) { mutableStateOf<Uri?>(null) }
    var error by rememberSaveable(cardKey) { mutableStateOf<String?>(null) }

    val clearErrors = {
        error = null
        if (saveError != null) onClearSaveError()
    }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            front = uri
            clearErrors()
        }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            back = uri
            clearErrors()
        }
    }

    val closeEditor = {
        clearErrors()
        onClose()
    }

    val submit = {
        val validationError = if (kind == "BANK") {
            CardValidation.error(title, bank, holder, number, expiry)
                ?: CardValidation.cvvError(cvv, network)
        } else {
            when {
                title.isBlank() -> "Enter a card title."
                front == null && card?.frontImageId.isNullOrEmpty() -> "Upload the front image."
                back == null && card?.backImageId.isNullOrEmpty() -> "Upload the back image."
                else -> null
            }
        }
        error = validationError
        if (validationError == null && !busy) {
            keyboard?.hide()
            onSave(
                VaultCard(
                    id = card?.id ?: UUID.randomUUID().toString(),
                    title = title.trim(),
                    bank = if (kind == "BANK") bank.trim() else "",
                    holder = if (kind == "BANK") holder.trim() else "",
                    number = if (kind == "BANK") number else "",
                    expiry = if (kind == "BANK") expiry else "",
                    notes = notes.trim(),
                    color = color,
                    favorite = card?.favorite ?: false,
                    createdAt = card?.createdAt ?: System.currentTimeMillis(),
                    kind = kind,
                    network = network,
                    cvv = if (kind == "BANK") cvv else "",
                    frontImageId = card?.frontImageId.orEmpty(),
                    backImageId = card?.backImageId.orEmpty()
                ),
                if (kind == "ID") front else null,
                if (kind == "ID") back else null
            )
        }
    }

    Dialog(
        onDismissRequest = closeEditor,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SecureDialogWindow()
        Surface(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolIcon(
                        icon = Icons.Rounded.Close,
                        label = "Close",
                        onClick = closeEditor
                    )
                    Text(
                        text = if (card == null) "Add card" else "Edit card",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    TextButton(
                        onClick = submit,
                        enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (busy) "Saving..." else "Save")
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("BANK" to "Bank Card", "ID" to "ID Card").forEachIndexed { index, (value, label) ->
                            SegmentedButton(
                                selected = kind == value,
                                onClick = {
                                    kind = value
                                    clearErrors()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index, 2)
                            ) {
                                Text(label)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(50)
                            clearErrors()
                        },
                        label = { Text("Card title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (kind == "BANK") {
                        OutlinedTextField(
                            value = bank,
                            onValueChange = {
                                bank = it.take(40)
                                clearErrors()
                            },
                            label = { Text("Bank name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Card type",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant
                            )
                            val networks = remember(card?.network) {
                                val base = listOf("RuPay", "Visa", "Mastercard", "Amex", "Other")
                                val existing = card?.network?.takeIf { it.isNotBlank() && it !in base }
                                if (existing != null) base + existing else base
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                networks.forEach { value ->
                                    FilterChip(
                                        selected = network == value,
                                        onClick = {
                                            network = value
                                            clearErrors()
                                        },
                                        label = { Text(value) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = holder,
                            onValueChange = {
                                holder = it.take(60)
                                clearErrors()
                            },
                            label = { Text("Holder name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = number,
                            onValueChange = {
                                number = it.filter(Char::isDigit).take(19)
                                clearErrors()
                            },
                            label = { Text("Card number (optional)") },
                            singleLine = true,
                            visualTransformation = CardNumberVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyLarge.tabular(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = expiryField,
                                onValueChange = { incoming ->
                                    val (formatted, nextField) = formatExpiryInput(expiry, incoming)
                                    expiry = formatted
                                    expiryField = nextField
                                    clearErrors()
                                },
                                label = { Text("Valid upto MM/YY") },
                                placeholder = { Text("MM/YY") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyLarge.tabular(),
                                modifier = Modifier.weight(1.25f)
                            )

                            OutlinedTextField(
                                value = cvv,
                                onValueChange = {
                                    cvv = it.filter(Char::isDigit).take(4)
                                    clearErrors()
                                },
                                label = { Text("CVV (back)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                textStyle = MaterialTheme.typography.bodyLarge.tabular(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ImageUpload(
                                label = "Front",
                                uri = front,
                                imageId = card?.frontImageId.orEmpty(),
                                repository = repository,
                                modifier = Modifier.weight(1f)
                            ) {
                                clearErrors()
                                onLaunchPicker()
                                frontPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                            }
                            ImageUpload(
                                label = "Back",
                                uri = back,
                                imageId = card?.backImageId.orEmpty(),
                                repository = repository,
                                modifier = Modifier.weight(1f)
                            ) {
                                clearErrors()
                                onLaunchPicker()
                                backPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            notes = it.take(1000)
                            clearErrors()
                        },
                        label = { Text("Notes (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Card color",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CardPalettes.forEachIndexed { index, palette ->
                                val selected = index == color
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            color = index
                                            clearErrors()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(palette))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) colors.primary else colors.outlineVariant,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected color",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val activeError = error ?: saveError
                    activeError?.let { message ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = submit,
                        enabled = !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (busy) "Saving..." else "Save card")
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        PrivacyPolicyButton()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetails(
    card: VaultCard,
    repository: VaultRepository,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var reveal by rememberSaveable(card.id) { mutableStateOf(false) }
    var flipped by rememberSaveable(card.id) { mutableStateOf(false) }
    var revealCvv by rememberSaveable(card.id) { mutableStateOf(false) }
    var zoomSide by rememberSaveable(card.id) { mutableStateOf<String?>(null) }

    val cardHeight = (208 * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)).dp

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        SecureDialogWindow()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ToolIcon(
                    icon = Icons.Rounded.Close,
                    label = "Close card details",
                    onClick = onClose
                )
            }

            FlippableCard(
                card = card,
                repository = repository,
                back = flipped,
                revealCvv = revealCvv,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
            ) {
                flipped = !flipped
                revealCvv = false
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainerHigh,
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = if (flipped) "Back" else "Front",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                    ToolIcon(
                        icon = Icons.Rounded.Flip,
                        label = "Flip card",
                        selected = flipped
                    ) {
                        flipped = !flipped
                        revealCvv = false
                    }
                }
                if (card.kind == "ID") {
                    val activeSide = if (flipped) "Back" else "Front"
                    val activeImageId = if (flipped) card.backImageId else card.frontImageId
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        ToolIcon(
                            icon = Icons.Rounded.Fullscreen,
                            label = "View $activeSide full screen"
                        ) {
                            zoomSide = activeSide
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        CopyImageButton(
                            id = activeImageId,
                            repository = repository,
                            side = activeSide
                        )
                    }
                }
                if (flipped && card.kind == "BANK") {
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        ToolIcon(
                            icon = if (revealCvv) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            label = "Show or hide CVV",
                            selected = revealCvv
                        ) {
                            revealCvv = !revealCvv
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ToolIcon(Icons.Rounded.Edit, "Edit card", onClick = onEdit)
                ToolIcon(
                    icon = if (card.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    label = "Favorite card",
                    selected = card.favorite,
                    onClick = onFavorite
                )
                Spacer(Modifier.weight(1f))
                ToolIcon(Icons.Rounded.DeleteOutline, "Delete card", onClick = onDelete)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (card.kind == "BANK") {
                        CopyField("Bank name", card.bank)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        CopyField("Card type", card.network)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Card number",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        card.number.isEmpty() -> "Not added"
                                        reveal -> card.number.chunked(4).joinToString(" ")
                                        else -> "•••• •••• •••• ${card.number.takeLast(4)}"
                                    },
                                    style = MaterialTheme.typography.bodyLarge.tabular(),
                                    color = if (card.number.isEmpty()) {
                                        colors.onSurfaceVariant.copy(alpha = 0.7f)
                                    } else {
                                        colors.onSurface
                                    }
                                )
                            }
                            if (card.number.isNotEmpty()) {
                                ToolIcon(
                                    icon = if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    label = "Show or hide number",
                                    selected = reveal
                                ) {
                                    reveal = !reveal
                                }
                                CopyButton("Card number", card.number, sensitive = true)
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        CopyField("Card holder name", card.holder)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        CopyField("Valid upto", card.expiry)

                        if (flipped) {
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                            val maskedCvv = if (card.cvv.isEmpty()) "" else "•".repeat(card.cvv.length.coerceIn(3, 4))
                            CopyField(
                                label = "CVV",
                                value = card.cvv,
                                sensitive = true,
                                display = if (revealCvv) card.cvv else maskedCvv
                            )
                        }
                    } else {
                        CopyField("Card title", card.title)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { zoomSide = "Front" },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("View front")
                            }
                            FilledTonalButton(
                                onClick = { zoomSide = "Back" },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("View back")
                            }
                        }
                    }

                    if (card.notes.isNotBlank()) {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        CopyField("Notes", card.notes, sensitive = true)
                    }
                }
            }
        }
    }

    zoomSide?.let { side ->
        val imageId = if (side == "Back") card.backImageId else card.frontImageId
        if (imageId.isNotEmpty()) {
            IdImageViewerDialog(
                imageId = imageId,
                title = card.title,
                side = side,
                repository = repository,
                onDismiss = { zoomSide = null }
            )
        }
    }
}

@Composable
fun IdImageViewerDialog(
    imageId: String,
    title: String,
    side: String,
    repository: VaultRepository,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var file by remember(imageId) { mutableStateOf<File?>(null) }
    var bitmap by remember(imageId) { mutableStateOf<Bitmap?>(null) }
    var error by remember(imageId) { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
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

    LaunchedEffect(imageId) {
        error = null
        bitmap = null
        var decodedFile: File? = null
        try {
            val doc = repository.dao.document(imageId) ?: error("Image unavailable")
            decodedFile = repository.decryptedFile(doc)
            file = decodedFile
            val rendered = repository.render(decodedFile, doc.mime, page = 0, width = 1600)
            bitmap = rendered.first
        } catch (e: Exception) {
            error = e.message ?: "Cannot display image."
        } finally {
            if (!isActive) decodedFile?.delete()
        }
    }

    DisposableEffect(file) {
        val current = file
        onDispose { current?.delete() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SecureDialogWindow()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolIcon(
                        icon = Icons.Rounded.Close,
                        label = "Close image viewer",
                        onClick = onDismiss
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$side side",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    ToolIcon(
                        icon = Icons.Rounded.CenterFocusStrong,
                        label = "Reset image zoom",
                        enabled = zoom > 1f || pan != Offset.Zero
                    ) {
                        zoom = 1f
                        pan = Offset.Zero
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { containerSize = it }
                        .pointerInput(imageId) {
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
                        .pointerInput(imageId) {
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
                            contentDescription = "$side of $title",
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
                        error != null -> Text(
                            text = error ?: "Image unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                            modifier = Modifier.padding(24.dp)
                        )
                        else -> CircularProgressIndicator(color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageUpload(
    label: String,
    uri: Uri?,
    imageId: String,
    repository: VaultRepository,
    modifier: Modifier,
    onChoose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = onChoose,
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
        ) {
            when {
                uri != null -> AsyncImage(
                    model = uri,
                    contentDescription = "$label image selected",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                imageId.isNotEmpty() -> CardImage(
                    id = imageId,
                    repository = repository,
                    label = "$label image",
                    modifier = Modifier.fillMaxSize()
                )
                else -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Upload $label image",
                        tint = colors.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap to upload",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface
        )
    }
}

@Composable
fun ImportDialog(
    fileName: String? = null,
    onClose: () -> Unit,
    onImport: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var category by rememberSaveable { mutableStateOf("Personal") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = colors.surface,
        title = { Text("Import document") },
        text = {
            SecureDialogWindow()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!fileName.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = "Choose a category",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )
                CategoryOptions(selected = category) { category = it }
                PrivacyPolicyButton()
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(category) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CategoryOptions(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf("Personal", "Identity", "Certificates", "Other").forEach { cat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected == cat,
                    onClick = { onSelect(cat) }
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = cat,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun DocumentEditor(
    doc: VaultDocument,
    onClose: () -> Unit,
    busy: Boolean,
    saveError: String? = null,
    onClearSaveError: () -> Unit = {},
    onSave: (VaultDocument) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var title by rememberSaveable(doc.id) { mutableStateOf(doc.title) }
    var category by rememberSaveable(doc.id) { mutableStateOf(doc.category) }
    val formatLabel = when (doc.mime) {
        "application/pdf" -> "PDF"
        "image/png" -> "PNG"
        "image/webp" -> "WebP"
        "image/jpeg" -> "JPEG"
        else -> doc.mime
    }

    val closeDialog = {
        onClearSaveError()
        onClose()
    }

    AlertDialog(
        onDismissRequest = closeDialog,
        containerColor = colors.surface,
        title = { Text("Edit document") },
        text = {
            SecureDialogWindow()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(100)
                        if (saveError != null) onClearSaveError()
                    },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryOptions(selected = category) {
                    category = it
                    if (saveError != null) onClearSaveError()
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = doc.originalName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$formatLabel · ${readableSize(doc.size)}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                saveError?.let { message ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(doc.copy(title = title.trim(), category = category)) },
                enabled = title.isNotBlank() && !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (busy) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = closeDialog,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteDialog(
    title: String,
    onClose: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = colors.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = colors.error
            )
        },
        title = { Text("Delete $title?") },
        text = {
            SecureDialogWindow()
            Text(
                text = "This removes it from your vault. Original files outside My Purse are unchanged.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.error,
                    contentColor = colors.onError
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
