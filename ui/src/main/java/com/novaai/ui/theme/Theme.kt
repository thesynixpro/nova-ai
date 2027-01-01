package com.novaai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ---- NOVA palette ---------------------------------------------------------
val NovaPurple = Color(0xFFB388FF)
val NovaBlue = Color(0xFF64B5F6)
val NovaCyan = Color(0xFF4DD0E1)
val NovaMagenta = Color(0xFFE040FB)
val NovaBg = Color(0xFF0B0B10)
val NovaBgSoft = Color(0xFF0E0E15)
val NovaSurface = Color(0xFF12121A)
val NovaSurfaceHigh = Color(0xFF1A1A26)
val NovaSurfaceGlass = Color(0x14181824)
val NovaText = Color(0xFFE6E6EF)
val NovaTextDim = Color(0xFF8E8EA3)
val NovaTextFaint = Color(0xFF5A5A6E)
val NovaBorder = Color(0xFF232330)
val NovaBorderBright = Color(0xFF33334A)
val NovaSuccess = Color(0xFF69F0AE)
val NovaError = Color(0xFFFF6E6E)
val NovaWarning = Color(0xFFFFD54F)
val NovaInfo = Color(0xFF82AAFF)
private val NovaDarkColors = darkColorScheme(
    primary = NovaPurple,
    onPrimary = Color(0xFF1A0B2E),
    secondary = NovaCyan,
    onSecondary = Color(0xFF00222B),
    tertiary = NovaBlue,
    background = NovaBg,
    onBackground = NovaText,
    surface = NovaSurface,
    onSurface = NovaText,
    surfaceVariant = NovaSurfaceHigh,
    onSurfaceVariant = NovaTextDim,
    outline = NovaBorder,
    error = NovaError,
    onError = Color(0xFF2E0000),
)

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaDarkColors,
        typography = NovaTypography,
        content = content,
    )
}
