package com.omer.pdf.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Exact Omer PDF Brand Palette matching Desktop App
val OmerAccentDark = Color(0xFFF0525A)
val OmerAccentLight = Color(0xFFD93A42)
val OmerSuccess = Color(0xFF4CC38A)
val OmerWarning = Color(0xFFFFB74D)

private val DarkPalette = darkColorScheme(
    primary = OmerAccentDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3AF0525A),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFF4CC38A),
    onSecondary = Color(0xFF003822),
    background = Color(0xFF16181C),
    onBackground = Color(0xFFE8EAED),
    surface = Color(0xFF1F2227),
    onSurface = Color(0xFFE8EAED),
    surfaceVariant = Color(0xFF2A2E34),
    onSurfaceVariant = Color(0xFF9AA0A8),
    outline = Color(0xFF33373E),
    error = Color(0xFFFF6B6B),
)

private val LightPalette = lightColorScheme(
    primary = OmerAccentLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410006),
    secondary = Color(0xFF1F9D62),
    onSecondary = Color.White,
    background = Color(0xFFF3F4F6),
    onBackground = Color(0xFF1F2328),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F2328),
    surfaceVariant = Color(0xFFF0F2F5),
    onSurfaceVariant = Color(0xFF5F6670),
    outline = Color(0xFFDADDE2),
    error = Color(0xFFD93A42),
)

@Composable
fun OmerPdfTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        content = content
    )
}
