package com.mypurse.vault.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Purple = Color(0xFF5B42F3)
val Ink = Color(0xFF1A2138)
val Pale = Color(0xFFF6F7FC)

val CardPalettes: List<List<Color>> = listOf(
    listOf(Color(0xFF0496C7), Color(0xFF077A96), Color(0xFF0D9488)),
    listOf(Color(0xFF7C5CFC), Color(0xFF5235D9), Color(0xFF3B82F6)),
    listOf(Color(0xFFE05A7A), Color(0xFFD9468F), Color(0xFF8B5CF6)),
    listOf(Color(0xFF273046), Color(0xFF181E2E), Color(0xFF3B4563)),
    listOf(Color(0xFF059669), Color(0xFF047857), Color(0xFF0F766E))
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B42F3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE8FF),
    onPrimaryContainer = Color(0xFF1E1168),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF0A433D),
    background = Color(0xFFF6F7FC),
    onBackground = Color(0xFF1A2138),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A2138),
    surfaceVariant = Color(0xFFEEF0FA),
    onSurfaceVariant = Color(0xFF535C78),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFE),
    surfaceContainer = Color(0xFFEEF0FA),
    surfaceContainerHigh = Color(0xFFE5E8F5),
    surfaceContainerHighest = Color(0xFFDCE0F0),
    outline = Color(0xFF7B84A0),
    outlineVariant = Color(0xFFD5DAEC),
    error = Color(0xFFD92D20),
    onError = Color.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A1C15)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8E7CFF),
    onPrimary = Color(0xFF160B52),
    primaryContainer = Color(0xFF33248F),
    onPrimaryContainer = Color(0xFFECE8FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF043731),
    secondaryContainer = Color(0xFF0B4F47),
    onSecondaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF0F1320),
    onBackground = Color(0xFFF1F4FF),
    surface = Color(0xFF171C2E),
    onSurface = Color(0xFFF1F4FF),
    surfaceVariant = Color(0xFF1F263D),
    onSurfaceVariant = Color(0xFFA7B0CC),
    surfaceContainerLowest = Color(0xFF0C101B),
    surfaceContainerLow = Color(0xFF141929),
    surfaceContainer = Color(0xFF1F263D),
    surfaceContainerHigh = Color(0xFF262E48),
    surfaceContainerHighest = Color(0xFF2F3856),
    outline = Color(0xFF7A83A1),
    outlineVariant = Color(0xFF2F3856),
    error = Color(0xFFF97066),
    onError = Color(0xFF4A0A06),
    errorContainer = Color(0xFF6B1813),
    onErrorContainer = Color(0xFFFEE4E2)
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

private val PurseTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun PurseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PurseTypography,
        content = content
    )
}
