package com.kjvbible.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Serif face used for scripture text. */
val ScriptureFont = FontFamily.Serif

private val LightColors = lightColorScheme(
    primary = Color(0xFF24584D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBE4),
    onPrimaryContainer = Color(0xFF10372F),
    secondary = Color(0xFF6D765F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9E7D7),
    onSecondaryContainer = Color(0xFF252A20),
    background = Color(0xFFF5F2EA),
    onBackground = Color(0xFF1F2C29),
    surface = Color(0xFFFFFDF8),
    onSurface = Color(0xFF1F2C29),
    surfaceVariant = Color(0xFFEBE7DC),
    onSurfaceVariant = Color(0xFF53645E),
    tertiary = Color(0xFF85591F),
    tertiaryContainer = Color(0xFFF5E4BD),
    onTertiaryContainer = Color(0xFF402B0A),
    surfaceContainerLow = Color(0xFFFFFCF6),
    surfaceContainer = Color(0xFFF2EFE6),
    surfaceContainerHigh = Color(0xFFECEBE2),
    surfaceContainerHighest = Color(0xFFE8E7DE),
    outlineVariant = Color(0xFFD9DED8),
    outline = Color(0xFF71827B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9D4C1),
    onPrimary = Color(0xFF10372F),
    primaryContainer = Color(0xFF244039),
    onPrimaryContainer = Color(0xFFC1E7D2),
    secondary = Color(0xFFB7C5A8),
    onSecondary = Color(0xFF243025),
    secondaryContainer = Color(0xFF354338),
    onSecondaryContainer = Color(0xFFE2EDDA),
    background = Color(0xFF111917),
    onBackground = Color(0xFFEDF3ED),
    surface = Color(0xFF1A2421),
    onSurface = Color(0xFFEDF3ED),
    surfaceVariant = Color(0xFF26332F),
    onSurfaceVariant = Color(0xFFA6B5AD),
    tertiary = Color(0xFFE0AF6C),
    tertiaryContainer = Color(0xFF4B4028),
    onTertiaryContainer = Color(0xFFFFE7BD),
    surfaceContainerLow = Color(0xFF17211E),
    surfaceContainer = Color(0xFF202C28),
    surfaceContainerHigh = Color(0xFF26332F),
    surfaceContainerHighest = Color(0xFF2D3C37),
    outlineVariant = Color(0xFF374741),
    outline = Color(0xFF80978C),
)

private val KjvTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
    ),
)

@Composable
fun KjvTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = KjvTypography,
        content = content,
    )
}
