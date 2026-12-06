package com.ibroadcast.firetv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Official iBroadcast monochrome dark palette (charcoal #101010 / #1A1A1A, silver-white, muted grey)
val BgDark = Color(0xFF101010)
val SurfaceDark = Color(0xFF1A1A1A)
val SurfaceElevated = Color(0xFF282828)
val SurfaceHighlight = Color(0xFF363636)
val BrandPrimary = Color(0xFF525252)
val BrandAccent = Color(0xFFE0E0E0)
val BrandSilver = Color(0xFFD6D6D6)
val AccentRed = Color(0xFFCF6679)
val TextPrimary = Color(0xFFF2F2F2)
val TextSecondary = Color(0xFF9E9E9E)

private val FireTvColorScheme = darkColorScheme(
    primary = BrandPrimary,
    secondary = BrandAccent,
    background = BgDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceElevated,
    onPrimary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
)

@Composable
fun IBroadcastTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FireTvColorScheme,
        content = content,
    )
}
