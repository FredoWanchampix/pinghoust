package com.pinghoust.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Палитры на случай недоступности Dynamic Color (Material 3, набор тонов). */
private val BlueLight = lightColorScheme(
    primary = Color(0xFF1B6EF3),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF3C6EA5),
    secondaryContainer = Color(0xFFD3E4FF),
    onSecondaryContainer = Color(0xFF001C38),
    tertiary = Color(0xFF6B5AA6),
    tertiaryContainer = Color(0xFFE9DDFF),
    onTertiaryContainer = Color(0xFF23005C),
)

private val BlueDark = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003062),
    primaryContainer = Color(0xFF00468A),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFA9C7EE),
    secondaryContainer = Color(0xFF25496F),
    onSecondaryContainer = Color(0xFFD3E4FF),
    tertiary = Color(0xFFC7B8F5),
    tertiaryContainer = Color(0xFF4B3D84),
    onTertiaryContainer = Color(0xFFE9DDFF),
)

private val GreenLight = lightColorScheme(
    primary = Color(0xFF1F8A4C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB6F2C6),
    onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF4F6352),
    secondaryContainer = Color(0xFFD2E8D3),
    onSecondaryContainer = Color(0xFF0C1F12),
    tertiary = Color(0xFF3B6470),
)

private val GreenDark = darkColorScheme(
    primary = Color(0xFF9BD6AB),
    onPrimary = Color(0xFF003919),
    primaryContainer = Color(0xFF005227),
    onPrimaryContainer = Color(0xFFB6F2C6),
    secondary = Color(0xFFB6CCB7),
    secondaryContainer = Color(0xFF374B3A),
    onSecondaryContainer = Color(0xFFD2E8D3),
    tertiary = Color(0xFFA3CCD9),
)

private val PurpleLight = lightColorScheme(
    primary = Color(0xFF6B4FA8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
)

private val PurpleDark = darkColorScheme(
    primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
)

/** Вариант цветовой схемы из настроек. */
enum class ThemeVariant { DYNAMIC, BLUE, GREEN, PURPLE }

/** Режим светлой/тёмной темы. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PinGhostTheme(
    variant: ThemeVariant = ThemeVariant.DYNAMIC,
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val scheme: ColorScheme = when {
        variant == ThemeVariant.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        variant == ThemeVariant.BLUE -> if (dark) BlueDark else BlueLight
        variant == ThemeVariant.GREEN -> if (dark) GreenDark else GreenLight
        variant == ThemeVariant.PURPLE -> if (dark) PurpleDark else PurpleLight
        else -> if (dark) BlueDark else BlueLight
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

/** Короткий доступ к текущей теме (для экранов, которым нужны цвета напрямую). */
@Composable
fun currentColors(): ColorScheme = MaterialTheme.colorScheme
