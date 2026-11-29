package cl.clpconversor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import cl.clpconversor.domain.model.ThemeMode

val LocalClpColors = staticCompositionLocalOf { DarkClpColors }

/** Acceso corto a los colores semánticos: `ClpTheme.colors.accent`. */
object ClpTheme {
    val colors: ClpColors
        @Composable @ReadOnlyComposable
        get() = LocalClpColors.current
}

val ClpShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

/**
 * Tema de marca. Sin color dinámico a propósito: la identidad "Neo-Banca"
 * debe verse igual en todos los teléfonos.
 */
@Composable
fun ClpConversorTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val c = if (isDarkTheme(themeMode)) DarkClpColors else LightClpColors
    val scheme = if (c.isDark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.accent.copy(alpha = 0.18f), onPrimaryContainer = c.accentText,
            secondary = c.institutional, onSecondary = c.textPrimary,
            secondaryContainer = c.institutional.copy(alpha = 0.18f), onSecondaryContainer = c.institutionalText,
            tertiary = c.warning, onTertiary = c.onAccent,
            background = c.background, onBackground = c.textPrimary,
            surface = c.background, onSurface = c.textPrimary,
            surfaceVariant = c.surface, onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.background, surfaceContainerLow = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceElevated,
            surfaceContainerHighest = c.surfaceElevated,
            outline = c.border, outlineVariant = c.border,
            error = c.negative, onError = c.textPrimary,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.accent.copy(alpha = 0.14f), onPrimaryContainer = c.accentText,
            secondary = c.institutional, onSecondary = c.onAccent,
            secondaryContainer = c.institutional.copy(alpha = 0.12f), onSecondaryContainer = c.institutionalText,
            tertiary = c.warning, onTertiary = c.textPrimary,
            background = c.background, onBackground = c.textPrimary,
            surface = c.background, onSurface = c.textPrimary,
            surfaceVariant = c.surface, onSurfaceVariant = c.textSecondary,
            surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceElevated,
            surfaceContainerHighest = c.surfaceElevated,
            outline = c.border, outlineVariant = c.border,
            error = c.negative, onError = c.onAccent,
        )
    }
    CompositionLocalProvider(LocalClpColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = ClpTypography, shapes = ClpShapes, content = content)
    }
}
