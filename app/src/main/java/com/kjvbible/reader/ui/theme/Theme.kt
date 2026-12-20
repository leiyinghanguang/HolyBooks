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
    primary = Color(0xFF772538),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF6E5DC),
    onPrimaryContainer = Color(0xFF421724),
    secondary = Color(0xFF77614B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1E4D3),
    onSecondaryContainer = Color(0xFF33271D),
    background = Color(0xFFF5EEDD),
    onBackground = Color(0xFF35241D),
    surface = Color(0xFFFFFAF0),
    onSurface = Color(0xFF35241D),
    surfaceVariant = Color(0xFFEDE0D3),
    onSurfaceVariant = Color(0xFF75614C),
    tertiary = Color(0xFF89591C),
    tertiaryContainer = Color(0xFFF9E8B9),
    onTertiaryContainer = Color(0xFF49300B),
    surfaceContainerLow = Color(0xFFFFFDF6),
    surfaceContainer = Color(0xFFF2E6CF),
    surfaceContainerHigh = Color(0xFFEEE0CA),
    surfaceContainerHighest = Color(0xFFE3CFBE),
    outlineVariant = Color(0xFFE8DAC1),
    outline = Color(0xFF977E6A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF3B5A8),
    onPrimary = Color(0xFF511522),
    primaryContainer = Color(0xFF4F2C2B),
    onPrimaryContainer = Color(0xFFFFD9DD),
    secondary = Color(0xFFE1C391),
    onSecondary = Color(0xFF3D2A12),
    secondaryContainer = Color(0xFF5A462A),
    onSecondaryContainer = Color(0xFFF8E5BC),
    background = Color(0xFF191512),
    onBackground = Color(0xFFF4E8D4),
    surface = Color(0xFF261E1A),
    onSurface = Color(0xFFF4E8D4),
    surfaceVariant = Color(0xFF392D25),
    onSurfaceVariant = Color(0xFFC8B8A4),
    tertiary = Color(0xFFE8C185),
    tertiaryContainer = Color(0xFF554024),
    onTertiaryContainer = Color(0xFFFFE7B0),
    surfaceContainerLow = Color(0xFF221A16),
    surfaceContainer = Color(0xFF302722),
    surfaceContainerHigh = Color(0xFF392D25),
    surfaceContainerHighest = Color(0xFF493A31),
    outlineVariant = Color(0xFF48392D),
    outline = Color(0xFFA88C6B),
)

private val LightTeal = LightColors.copy(
    primary = Color(0xFF155157), primaryContainer = Color(0xFFDCECE7),
    onPrimaryContainer = Color(0xFF0C393B), secondaryContainer = Color(0xFFDCE9E2),
    onSecondaryContainer = Color(0xFF133E3C), surfaceContainer = Color(0xFFE6ECE1),
)
private val DarkTeal = DarkColors.copy(
    primary = Color(0xFF9FD6CE), onPrimary = Color(0xFF002F32),
    primaryContainer = Color(0xFF243D3B), onPrimaryContainer = Color(0xFFDBF7ED),
    secondaryContainer = Color(0xFF214C48), onSecondaryContainer = Color(0xFFD0F1E8),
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
fun KjvTheme(darkTheme: Boolean = isSystemInDarkTheme(), teal: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = when {
            teal && darkTheme -> DarkTeal
            teal -> LightTeal
            darkTheme -> DarkColors
            else -> LightColors
        },
        typography = KjvTypography,
        content = content,
    )
}
