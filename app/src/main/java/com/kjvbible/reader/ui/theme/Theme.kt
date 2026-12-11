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
    primary = Color(0xFF6B4A2F),
    onPrimary = Color(0xFFFFF8EE),
    primaryContainer = Color(0xFFF0DFC8),
    onPrimaryContainer = Color(0xFF2A1A0C),
    secondary = Color(0xFF7A5C46),
    onSecondary = Color(0xFFFFF8EE),
    secondaryContainer = Color(0xFFF3E2CE),
    onSecondaryContainer = Color(0xFF2A1A0C),
    background = Color(0xFFFBF6EC),
    onBackground = Color(0xFF241A12),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF241A12),
    surfaceVariant = Color(0xFFEFE4D3),
    onSurfaceVariant = Color(0xFF5C4B3C),
    outline = Color(0xFF9C8A78),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE0BE8C),
    onPrimary = Color(0xFF3A2613),
    primaryContainer = Color(0xFF57402A),
    onPrimaryContainer = Color(0xFFF5E3C8),
    secondary = Color(0xFFD3B79A),
    onSecondary = Color(0xFF3A2613),
    secondaryContainer = Color(0xFF4A3828),
    onSecondaryContainer = Color(0xFFF5E3C8),
    background = Color(0xFF16120E),
    onBackground = Color(0xFFEADFCF),
    surface = Color(0xFF1E1913),
    onSurface = Color(0xFFEADFCF),
    surfaceVariant = Color(0xFF3A3026),
    onSurfaceVariant = Color(0xFFC9B9A5),
    outline = Color(0xFF8A7A68),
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
