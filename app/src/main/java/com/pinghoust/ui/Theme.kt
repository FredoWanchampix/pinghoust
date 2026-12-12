package com.pinghoust.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BluePrimary = Color(0xFF1B6EF3)
private val BlueDark = Color(0xFF9CC2FF)

private val LightColors = lightColorScheme(
    primary = BluePrimary,
    secondary = Color(0xFF3C6EA5),
    tertiary = Color(0xFF6B5AA6),
)

private val DarkColors = darkColorScheme(
    primary = BlueDark,
    secondary = Color(0xFFA9C7EE),
    tertiary = Color(0xFFC7B8F5),
)

@Composable
fun PinGhostTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
