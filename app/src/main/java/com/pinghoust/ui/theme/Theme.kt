package com.pinghoust.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/*
 * Палитры Material 3 по схеме tonal spot: каждое семейство (primary,
 * secondary, tertiary, neutral, neutralVariant) имеет свои тона, а роли
 * (surface, surfaceContainer*, on*) берутся из соответствующих ступеней.
 * Так у каждого слоя интерфейса свой оттенок, а не один общий цвет.
 */

private class Palette(
    val primary: Long, val onPrimary: Long, val primaryContainer: Long, val onPrimaryContainer: Long,
    val secondary: Long, val onSecondary: Long, val secondaryContainer: Long, val onSecondaryContainer: Long,
    val tertiary: Long, val onTertiary: Long, val tertiaryContainer: Long, val onTertiaryContainer: Long,
    val surface: Long, val onSurface: Long, val surfaceVariant: Long, val onSurfaceVariant: Long,
    val outline: Long, val outlineVariant: Long,
    val containerLowest: Long, val containerLow: Long, val container: Long,
    val containerHigh: Long, val containerHighest: Long,
    val inverseSurface: Long, val inverseOnSurface: Long,
    val error: Long, val onError: Long,
)

/** Превращает палитру в ColorScheme; dark=true выбирает тёмную схему. */
private fun Palette.toScheme(dark: Boolean): ColorScheme = if (!dark) {
    lightColorScheme(
        primary = Color(primary), onPrimary = Color(onPrimary),
        primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
        secondary = Color(secondary), onSecondary = Color(onSecondary),
        secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
        tertiary = Color(tertiary), onTertiary = Color(onTertiary),
        tertiaryContainer = Color(tertiaryContainer), onTertiaryContainer = Color(onTertiaryContainer),
        background = Color(surface), onBackground = Color(onSurface),
        surface = Color(surface), onSurface = Color(onSurface),
        surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
        surfaceTint = Color(primary),
        surfaceContainerLowest = Color(containerLowest),
        surfaceContainerLow = Color(containerLow),
        surfaceContainer = Color(container),
        surfaceContainerHigh = Color(containerHigh),
        surfaceContainerHighest = Color(containerHighest),
        outline = Color(outline), outlineVariant = Color(outlineVariant),
        inverseSurface = Color(inverseSurface), inverseOnSurface = Color(inverseOnSurface),
        error = Color(error), onError = Color(onError),
    )
} else {
    darkColorScheme(
        primary = Color(primary), onPrimary = Color(onPrimary),
        primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
        secondary = Color(secondary), onSecondary = Color(onSecondary),
        secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
        tertiary = Color(tertiary), onTertiary = Color(onTertiary),
        tertiaryContainer = Color(tertiaryContainer), onTertiaryContainer = Color(onTertiaryContainer),
        background = Color(surface), onBackground = Color(onSurface),
        surface = Color(surface), onSurface = Color(onSurface),
        surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
        surfaceTint = Color(primary),
        surfaceContainerLowest = Color(containerLowest),
        surfaceContainerLow = Color(containerLow),
        surfaceContainer = Color(container),
        surfaceContainerHigh = Color(containerHigh),
        surfaceContainerHighest = Color(containerHighest),
        outline = Color(outline), outlineVariant = Color(outlineVariant),
        inverseSurface = Color(inverseSurface), inverseOnSurface = Color(inverseOnSurface),
        error = Color(error), onError = Color(onError),
    )
}

/* Светлые палитры - тона 40/90/10, тёмные - 80/20/30, поверхности - нейтральная шкала. */

private val BlueLight = Palette(
    0xFF1B6EF3, 0xFFFFFFFF, 0xFFD6E3FF, 0xFF001B3E,
    0xFF3C6EA5, 0xFFFFFFFF, 0xFFD3E4FF, 0xFF001C38,
    0xFF6B5AA6, 0xFFFFFFFF, 0xFFE9DDFF, 0xFF23005C,
    0xFFF8F9FF, 0xFF191C20, 0xFFE0E2EC, 0xFF44474E,
    0xFF74777F, 0xFFC4C6D0,
    0xFFFFFFFF, 0xFFF2F3FA, 0xFFECEDF4, 0xFFE6E8EE, 0xFFE0E2E8,
    0xFF2E3135, 0xFFEFF0F7,
    0xFFBA1A1A, 0xFFFFFFFF,
)

private val BlueDark = Palette(
    0xFFA9C7FF, 0xFF003062, 0xFF00468A, 0xFFD6E3FF,
    0xFFA9C7EE, 0xFF0D3457, 0xFF25496F, 0xFFD3E4FF,
    0xFFC7B8F5, 0xFF3B2A6E, 0xFF4B3D84, 0xFFE9DDFF,
    0xFF111318, 0xFFE2E2E9, 0xFF44474E, 0xFFC4C6D0,
    0xFF8E9099, 0xFF44474E,
    0xFF0C0E13, 0xFF191C20, 0xFF1D2024, 0xFF282A2F, 0xFF32353A,
    0xFFE2E2E9, 0xFF191C20,
    0xFFFFB4AB, 0xFF690005,
)

private val GreenLight = Palette(
    0xFF1F8A4C, 0xFFFFFFFF, 0xFFB6F2C6, 0xFF00210E,
    0xFF4F6352, 0xFFFFFFFF, 0xFFD2E8D3, 0xFF0C1F12,
    0xFF3B6470, 0xFFFFFFFF, 0xFFBFE9F8, 0xFF001F27,
    0xFFF7FBF2, 0xFF181D18, 0xFFDDE5DA, 0xFF414941,
    0xFF717970, 0xFFC0C9BE,
    0xFFFFFFFF, 0xFFF1F5EC, 0xFFEBEFE7, 0xFFE5EAE1, 0xFFDFE4DB,
    0xFF2D322D, 0xFFEEF2E9,
    0xFFBA1A1A, 0xFFFFFFFF,
)

private val GreenDark = Palette(
    0xFF9BD6AB, 0xFF003919, 0xFF005227, 0xFFB6F2C6,
    0xFFB6CCB7, 0xFF223526, 0xFF374B3A, 0xFFD2E8D3,
    0xFFA3CCD9, 0xFF033541, 0xFF224C58, 0xFFBFE9F8,
    0xFF101510, 0xFFDFE4DB, 0xFF414941, 0xFFC0C9BE,
    0xFF8B9389, 0xFF414941,
    0xFF0B0F0B, 0xFF181D18, 0xFF1C211C, 0xFF262B26, 0xFF313631,
    0xFFDFE4DB, 0xFF181D18,
    0xFFFFB4AB, 0xFF690005,
)

private val PurpleLight = Palette(
    0xFF6B4FA8, 0xFFFFFFFF, 0xFFEADDFF, 0xFF21005D,
    0xFF625B71, 0xFFFFFFFF, 0xFFE8DEF8, 0xFF1D192B,
    0xFF7D5260, 0xFFFFFFFF, 0xFFFFD8E4, 0xFF31111D,
    0xFFFEF7FF, 0xFF1D1B20, 0xFFE7E0EC, 0xFF49454F,
    0xFF79747E, 0xFFCAC4D0,
    0xFFFFFFFF, 0xFFF7F2FA, 0xFFF1ECF4, 0xFFECE6EE, 0xFFE6E0E9,
    0xFF322F35, 0xFFF5EFF7,
    0xFFBA1A1A, 0xFFFFFFFF,
)

private val PurpleDark = Palette(
    0xFFCFBCFF, 0xFF381E72, 0xFF4F378B, 0xFFEADDFF,
    0xFFCCC2DC, 0xFF332D41, 0xFF4A4458, 0xFFE8DEF8,
    0xFFEFB8C8, 0xFF4A2532, 0xFF633B48, 0xFFFFD8E4,
    0xFF141218, 0xFFE6E0E9, 0xFF49454F, 0xFFCAC4D0,
    0xFF938F99, 0xFF49454F,
    0xFF0F0D13, 0xFF1D1B20, 0xFF211F26, 0xFF2B2930, 0xFF36343B,
    0xFFE6E0E9, 0xFF1D1B20,
    0xFFFFB4AB, 0xFF690005,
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
    // Для каждой темы своя светлая и тёмная палитра: раньше в тёмном режиме
    // бралась светлая палитра, поэтому тёмная тема «ломалась».
    val scheme: ColorScheme = when {
        variant == ThemeVariant.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        variant == ThemeVariant.BLUE -> if (dark) BlueDark.toScheme(true) else BlueLight.toScheme(false)
        variant == ThemeVariant.GREEN -> if (dark) GreenDark.toScheme(true) else GreenLight.toScheme(false)
        variant == ThemeVariant.PURPLE -> if (dark) PurpleDark.toScheme(true) else PurpleLight.toScheme(false)
        else -> if (dark) BlueDark.toScheme(true) else BlueLight.toScheme(false)
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
