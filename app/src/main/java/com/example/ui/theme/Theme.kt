package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val XylosColorScheme = darkColorScheme(
    primary = XylosPrimary,
    secondary = XylosSecondary,
    tertiary = XylosAccent,
    background = XylosBackground,
    surface = XylosSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = XylosSurfaceVariant,
    onSurfaceVariant = TextSecondary
)

@Composable
fun XylosTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = XylosColorScheme,
        typography = Typography,
        content = content
    )
}
