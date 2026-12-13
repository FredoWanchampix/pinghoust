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

private fun seeded(
    primary: Long, onPrimary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    secondary: Long, onSecondary: Long, secondaryContainer: Long, onSecondaryContainer: Long,
    tertiary: Long, onTertiary: Long, tertiaryContainer: Long, onTertiaryContainer: Long,
    surface: Long, onSurface: Long, surfaceVariant: Long, onSurfaceVariant: Long,
    outline: Long, outlineVariant: Long,
    // нейтральная шкала от светлого к тёмному (surfaceContainerLowest..Highest)
    containerLowest: Long, containerLow: Long, container: Long, containerHigh: Long, containerHighest: Long,
    inverseSurface: Long, inverseOnSurface: Long,
    error: Long, onError: Long,
): ColorScheme = lightColorScheme(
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

/** Синяя тема (seed 0xFF1B6EF3), светлая. */
private val BlueLight = seeded(
    primary = 0xFF1B6EF3, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFD6E3FF, onPrimaryContainer = 0xFF001B3E,
    secondary = 0xFF3C6EA5, onSecondary = 0xFFFFFFFF, secondaryContainer = 0xFFD3E4FF, onSecondaryContainer = 0xFF001C38,
    tertiary = 0xFF6B5AA6, onTertiary = 0xFFFFFFFF, tertiaryContainer = 0xFFE9DDFF, onTertiaryContainer = 0xFF23005C,
    surface = 0xFFF8F9FF, onSurface = 0xFF191C20, surfaceVariant = 0xFFE0E2EC, onSurfaceVariant = 0xFF44474E,
    outline = 0xFF74777F, outlineVariant = 0xFFC4C6D0,
    containerLowest = 0xFFFFFFFF, containerLow = 0xFFF2F3FA, container = 0xFFECEDF4, containerHigh = 0xFFE6E8EE, containerHighest = 0xFFE0E2E8,
    inverseSurface = 0xFF2E3135, inverseOnSurface = 0xFFEFF0F7,
    error = 0xFFBA1A1A, onError = 0xFFFFFFFF,
)

/** Синяя тема, тёмная. */
private val BlueDark = seeded(
    primary = 0xFFA9C7FF, onPrimary = 0xFF003062, primaryContainer = 0xFF00468A, onPrimaryContainer = 0xFFD6E3FF,
    secondary = 0xFFA9C7EE, onSecondary = 0xFF0D3457, secondaryContainer = 0xFF25496F, onSecondaryContainer = 0xFFD3E4FF,
    tertiary = 0xFFC7B8F5, onTertiary = 0xFF3B2A6E, tertiaryContainer = 0xFF4B3D84, onTertiaryContainer = 0xFFE9DDFF,
    surface = 0xFF111318, onSurface = 0xFFE2E2E9, surfaceVariant = 0xFF44474E, onSurfaceVariant = 0xFFC4C6D0,
    outline = 0xFF8E9099, outlineVariant = 0xFF44474E,
    containerLowest = 0xFF0C0E13, containerLow = 0xFF191C20, container = 0xFF1D2024, containerHigh = 0xFF282A2F, containerHighest = 0xFF32353A,
    inverseSurface = 0xFFE2E2E9, inverseOnSurface = 0xFF191C20,
    error = 0xFFFFB4AB, onError = 0xFF690005,
)

/** Зелёная тема (seed 0xFF1F8A4C), светлая. */
private val GreenLight = seeded(
    primary = 0xFF1F8A4C, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFB6F2C6, onPrimaryContainer = 0xFF00210E,
    secondary = 0xFF4F6352, onSecondary = 0xFFFFFFFF, secondaryContainer = 0xFFD2E8D3, onSecondaryContainer = 0xFF0C1F12,
    tertiary = 0xFF3B6470, onTertiary = 0xFFFFFFFF, tertiaryContainer = 0xFFBFE9F8, onTertiaryContainer = 0xFF001F27,
    surface = 0xFFF7FBF2, onSurface = 0xFF181D18, surfaceVariant = 0xFFDDE5DA, onSurfaceVariant = 0xFF414941,
    outline = 0xFF717970, outlineVariant = 0xFFC0C9BE,
    containerLowest = 0xFFFFFFFF, containerLow = 0xFFF1F5EC, container = 0xFFEBEFE7, containerHigh = 0xFFE5EAE1, containerHighest = 0xFFDFE4DB,
    inverseSurface = 0xFF2D322D, inverseOnSurface = 0xFFEEF2E9,
    error = 0xFFBA1A1A, onError = 0xFFFFFFFF,
)

/** Зелёная тема, тёмная. */
private val GreenDark = seeded(
    primary = 0xFF9BD6AB, onPrimary = 0xFF003919, primaryContainer = 0xFF005227, onPrimaryContainer = 0xFFB6F2C6,
    secondary = 0xFFB6CCB7, onSecondary = 0xFF223526, secondaryContainer = 0xFF374B3A, onSecondaryContainer = 0xFFD2E8D3,
    tertiary = 0xFFA3CCD9, onTertiary = 0xFF033541, tertiaryContainer = 0xFF224C58, onTertiaryContainer = 0xFFBFE9F8,
    surface = 0xFF101510, onSurface = 0xFFDFE4DB, surfaceVariant = 0xFF414941, onSurfaceVariant = 0xFFC0C9BE,
    outline = 0xFF8B9389, outlineVariant = 0xFF414941,
    containerLowest = 0xFF0B0F0B, containerLow = 0xFF181D18, container = 0xFF1C211C, containerHigh = 0xFF262B26, containerHighest = 0xFF313631,
    inverseSurface = 0xFFDFE4DB, inverseOnSurface = 0xFF181D18,
    error = 0xFFFFB4AB, onError = 0xFF690005,
)

/** Фиолетовая тема (seed 0xFF6B4FA8), светлая. */
private val PurpleLight = seeded(
    primary = 0xFF6B4FA8, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFEADDFF, onPrimaryContainer = 0xFF21005D,
    secondary = 0xFF625B71, onSecondary = 0xFFFFFFFF, secondaryContainer = 0xFFE8DEF8, onSecondaryContainer = 0xFF1D192B,
    tertiary = 0xFF7D5260, onTertiary = 0xFFFFFFFF, tertiaryContainer = 0xFFFFD8E4, onTertiaryContainer = 0xFF31111D,
    surface = 0xFFFEF7FF, onSurface = 0xFF1D1B20, surfaceVariant = 0xFFE7E0EC, onSurfaceVariant = 0xFF49454F,
    outline = 0xFF79747E, outlineVariant = 0xFFCAC4D0,
    containerLowest = 0xFFFFFFFF, containerLow = 0xFFF7F2FA, container = 0xFFF1ECF4, containerHigh = 0xFFECE6EE, containerHighest = 0xFFE6E0E9,
    inverseSurface = 0xFF322F35, inverseOnSurface = 0xFFF5EFF7,
    error = 0xFFBA1A1A, onError = 0xFFFFFFFF,
)

/** Фиолетовая тема, тёмная. */
private val PurpleDark = seeded(
    primary = 0xFFCFBCFF, onPrimary = 0xFF381E72, primaryContainer = 0xFF4F378B, onPrimaryContainer = 0xFFEADDFF,
    secondary = 0xFFCCC2DC, onSecondary = 0xFF332D41, secondaryContainer = 0xFF4A4458, onSecondaryContainer = 0xFFE8DEF8,
    tertiary = 0xFFEFB8C8, onTertiary = 0xFF4A2532, tertiaryContainer = 0xFF633B48, onTertiaryContainer = 0xFFFFD8E4,
    surface = 0xFF141218, onSurface = 0xFFE6E0E9, surfaceVariant = 0xFF49454F, onSurfaceVariant = 0xFFCAC4D0,
    outline = 0xFF938F99, outlineVariant = 0xFF49454F,
    containerLowest = 0xFF0F0D13, containerLow = 0xFF1D1B20, container = 0xFF211F26, containerHigh = 0xFF2B2930, containerHighest = 0xFF36343B,
    inverseSurface = 0xFFE6E0E9, inverseOnSurface = 0xFF1D1B20,
    error = 0xFFFFB4AB, onError = 0xFF690005,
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
