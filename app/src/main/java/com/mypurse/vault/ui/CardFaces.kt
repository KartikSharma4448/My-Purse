package com.mypurse.vault.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mypurse.vault.data.VaultCard
import com.mypurse.vault.data.VaultDocument
import com.mypurse.vault.data.VaultRepository
import com.mypurse.vault.data.readableSize

@Composable
fun BankCard(
    card: VaultCard,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val palette = CardPalettes[card.color.coerceIn(0, CardPalettes.lastIndex)]
    val shape = RoundedCornerShape(24.dp)
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
    val compact = fontScale > 1.35f

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(palette))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Card ${card.title}, ${card.bank}" }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val sheen = Path().apply {
                moveTo(size.width * 0.14f, 0f)
                cubicTo(
                    size.width * 0.56f, size.height * 0.42f,
                    size.width * 0.68f, size.height * 0.68f,
                    size.width * 0.76f, size.height
                )
                lineTo(size.width, size.height)
                lineTo(size.width, 0f)
                close()
            }
            drawPath(sheen, Color.White.copy(alpha = 0.11f))
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(size.width * 0.14f, 0f),
                end = Offset(size.width, size.height * 0.78f),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.92f, size.height * 0.12f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.bank.ifBlank { card.title },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (compact) 17.sp else 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (card.title.isNotBlank() && !card.title.equals(card.bank, ignoreCase = true)) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (card.favorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite card",
                            tint = Color(0xFFFFE082),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    NetworkBadge(network = card.network)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EmvChip()
                ContactlessGlyph()
            }

            Text(
                text = if (card.number.isBlank()) {
                    "No number"
                } else {
                    "••••  ••••  ••••  ${card.number.takeLast(4)}"
                },
                style = MaterialTheme.typography.titleLarge.tabular().copy(
                    fontSize = if (compact) 16.sp else 18.sp,
                    letterSpacing = 1.sp
                ),
                color = if (card.number.isBlank()) Color.White.copy(alpha = 0.72f) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CARD HOLDER",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                    Text(
                        text = card.holder.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "EXPIRES",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                    Text(
                        text = card.expiry.ifEmpty { "--/--" },
                        style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun BankCardBack(
    card: VaultCard,
    revealCvv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val palette = CardPalettes[card.color.coerceIn(0, CardPalettes.lastIndex)]
    val shape = RoundedCornerShape(24.dp)
    val cvvDisplay = when {
        card.cvv.isEmpty() -> "---"
        revealCvv -> card.cvv
        else -> "•".repeat(card.cvv.length.coerceIn(3, 4))
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(palette))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Back of ${card.title}" },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(Color(0xFF171B28))
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.88f))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = card.holder.ifBlank { "Authorized signature" },
                        style = MaterialTheme.typography.labelMedium.copy(fontStyle = FontStyle.Italic),
                        color = Color(0xFF343B52),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "CVV",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                            color = Color.White.copy(alpha = 0.75f)
                        )
                        Text(
                            text = cvvDisplay,
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = card.bank.ifBlank { card.title },
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            NetworkBadge(network = card.network)
        }
    }
}

@Composable
private fun EmvChip() {
    Box(
        modifier = Modifier
            .size(38.dp, 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFFF1A8), Color(0xFFE7BD52), Color(0xFFD09C34))
                )
            )
            .border(0.75.dp, Color(0xFF9F751F).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val lineColor = Color(0xFF9F751F).copy(alpha = 0.72f)
            val stroke = 1.dp.toPx()
            drawLine(lineColor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), stroke)
            drawLine(lineColor, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), stroke)
            drawLine(lineColor, Offset(0f, size.height * 0.5f), Offset(size.width * 0.34f, size.height * 0.5f), stroke)
            drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), stroke)
        }
    }
}

@Composable
private fun ContactlessGlyph() {
    Canvas(modifier = Modifier.size(18.dp)) {
        val color = Color.White.copy(alpha = 0.8f)
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        listOf(0.45f, 0.7f, 0.95f).forEach { factor ->
            val radius = size.minDimension * factor * 0.55f
            drawArc(
                color = color,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(size.width * 0.15f - radius, size.height * 0.5f - radius),
                size = Size(radius * 2f, radius * 2f),
                style = stroke
            )
        }
    }
}

@Composable
private fun NetworkBadge(network: String) {
    val normalized = network.trim()
    when {
        normalized.equals("Mastercard", ignoreCase = true) -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(30.dp, 20.dp)) {
                    Box(
                        modifier = Modifier
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEB001B))
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 11.dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF79E1B).copy(alpha = 0.92f))
                    )
                }
            }
        }
        normalized.equals("Visa", ignoreCase = true) -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "VISA",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        normalized.equals("RuPay", ignoreCase = true) -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "RuPay",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(6.dp, 3.dp).background(Color(0xFFFF9933), CircleShape))
                        Box(Modifier.size(6.dp, 3.dp).background(Color(0xFF138808), CircleShape))
                    }
                }
            }
        }
        normalized.equals("Amex", ignoreCase = true) || normalized.equals("American Express", ignoreCase = true) -> {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF006FCF).copy(alpha = 0.9f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
            ) {
                Text(
                    text = "AMEX",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        else -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
            ) {
                Text(
                    text = normalized.ifBlank { "Card" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CardImage(
    id: String,
    repository: VaultRepository,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val result by key(id) {
        produceState<Result<Bitmap>?>(null) {
            value = runCatching { repository.cardImage(id) }
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerLowest)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = result?.getOrNull()
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            result == null -> CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.5.dp,
                color = colors.primary
            )
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = "Image unavailable",
                    tint = colors.error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "Image unavailable",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FlippableCard(
    card: VaultCard,
    repository: VaultRepository,
    back: Boolean,
    revealCvv: Boolean,
    modifier: Modifier,
    onFlip: () -> Unit
) {
    val angle by animateFloatAsState(
        targetValue = if (back) 180f else 0f,
        animationSpec = tween(480),
        label = "Card flip"
    )
    val colors = MaterialTheme.colorScheme
    val palette = CardPalettes[card.color.coerceIn(0, CardPalettes.lastIndex)]
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier.graphicsLayer {
            rotationY = angle
            cameraDistance = 14 * density
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationY = if (angle > 90f) 180f else 0f }
        ) {
            if (card.kind == "ID") {
                val side = if (angle > 90f) "Back" else "Front"
                val imageId = if (angle > 90f) card.backImageId else card.frontImageId
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(Brush.linearGradient(palette))
                        .border(1.dp, colors.outlineVariant, shape)
                        .clickable(onClick = onFlip)
                        .semantics { contentDescription = "ID card ${card.title}, $side" }
                ) {
                    CardImage(
                        id = imageId,
                        repository = repository,
                        label = "$side of ${card.title}",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC111626),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = side,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (card.favorite) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xCC111626),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Favorite ID card",
                                tint = Color(0xFFFFE082),
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            } else if (angle <= 90f) {
                BankCard(card = card, modifier = Modifier.fillMaxSize(), onClick = onFlip)
            } else {
                BankCardBack(
                    card = card,
                    revealCvv = revealCvv,
                    modifier = Modifier.fillMaxSize(),
                    onClick = onFlip
                )
            }
        }
    }
}

@Composable
fun DocumentTile(
    doc: VaultDocument,
    repository: VaultRepository,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
    val minHeight = (188 * fontScale).dp
    val preview by produceState<Result<Bitmap>?>(null, doc.id, doc.hash) {
        value = runCatching { repository.thumbnail(doc) }
    }
    val bitmap = preview?.getOrNull()
    val palette = when (doc.category) {
        "Identity" -> CardPalettes[1]
        "Certificates" -> CardPalettes[2]
        "Other" -> CardPalettes[3]
        else -> CardPalettes[0]
    }
    val typeBadge = when (doc.mime) {
        "application/pdf" -> "PDF"
        "image/png" -> "PNG"
        "image/webp" -> "WEBP"
        "image/jpeg" -> "JPG"
        else -> "DOC"
    }
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(Brush.linearGradient(palette))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Document ${doc.title}" }
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Preview ${doc.title}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (doc.mime) {
                        "application/pdf" -> Icons.Rounded.PictureAsPdf
                        "image/png", "image/jpeg", "image/webp" -> Icons.Rounded.Image
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(56.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0x88101524),
                            0.32f to Color(0x18101524),
                            0.55f to Color(0x66101524),
                            1f to Color(0xEB0E1320)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xCC111626),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = typeBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
            if (doc.favorite) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC111626),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite document",
                        tint = Color(0xFFFFE082),
                        modifier = Modifier
                            .padding(5.dp)
                            .size(16.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = doc.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = readableSize(doc.size),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}
