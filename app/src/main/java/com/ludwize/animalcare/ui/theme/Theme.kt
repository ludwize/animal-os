package com.ludwize.animalcare.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ludwize.animalcare.data.ThemeMode

object K {
    val Accent = Color(0xFFF2A93B)   // warm amber
    val Green = Color(0xFF4CC38A)
    val Red = Color(0xFFFF5F57)
    val Blue = Color(0xFF5AA9FF)
    val Purple = Color(0xFFB48CFF)
}

private val Dark = darkColorScheme(
    primary = K.Accent,
    onPrimary = Color(0xFF2B1A00),
    primaryContainer = Color(0xFF4A3410),
    onPrimaryContainer = Color(0xFFFFDDAA),
    secondary = Color(0xFFC9C2B8),
    secondaryContainer = Color(0xFF2E2A25),
    onSecondaryContainer = Color(0xFFEDE6DC),
    tertiary = K.Green,
    background = Color(0xFF0E0D0C),
    onBackground = Color(0xFFF3EFEA),
    surface = Color(0xFF0E0D0C),
    onSurface = Color(0xFFF3EFEA),
    surfaceVariant = Color(0xFF221F1C),
    onSurfaceVariant = Color(0xFFA9A198),
    surfaceContainerLowest = Color(0xFF0A0908),
    surfaceContainerLow = Color(0xFF151311),
    surfaceContainer = Color(0xFF1B1917),
    surfaceContainerHigh = Color(0xFF242120),
    surfaceContainerHighest = Color(0xFF2E2A28),
    outline = Color(0xFF6A635B),
    outlineVariant = Color(0xFF2C2825),
    error = K.Red,
)

private val Light = lightColorScheme(
    primary = Color(0xFFB36B00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1B5),
    onPrimaryContainer = Color(0xFF2B1A00),
    secondaryContainer = Color(0xFFEFE7DC),
    tertiary = Color(0xFF1E8A5A),
    background = Color(0xFFF8F5F1),
    surface = Color(0xFFF8F5F1),
    surfaceContainerLow = Color(0xFFF3EEE8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0EBE4),
    surfaceContainerHighest = Color(0xFFE8E1D9),
    outlineVariant = Color(0xFFE3DCD3),
)

private val Type = Typography().let { t ->
    t.copy(
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
}
