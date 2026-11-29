package cl.clpconversor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Tokens base de la marca "Neo-Banca Minimalista". */
object Palette {
    // Oscuro
    val Midnight = Color(0xFF0B0F19)
    val MidnightNav = Color(0xFF0E1422)
    val Surface = Color(0xFF141B2D)
    val SurfaceHigh = Color(0xFF1A2338)
    val Border = Color(0xFF232D42)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)

    // Acentos
    val Emerald = Color(0xFF10B981)
    val EmeraldText = Color(0xFF6EE7B7)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldInk = Color(0xFF052E22)
    val Cobalt = Color(0xFF3B82F6)
    val CobaltText = Color(0xFF93C5FD)
    val Coral = Color(0xFFEF4444)
    val CoralText = Color(0xFFF87171)
    val Amber = Color(0xFFF59E0B)
    val AmberText = Color(0xFFFCD34D)
    val Gold = Color(0xFFFACC15)
    val Copper = Color(0xFFEA580C)

    // Claro
    val Paper = Color(0xFFF5F7FA)
    val White = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFE2E8F0)
    val LightSurfaceHigh = Color(0xFFF1F5F9)
    val Ink = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF475569)
    val Emerald700 = Color(0xFF047857)
    val Emerald600 = Color(0xFF059669)
    val Cobalt600 = Color(0xFF2563EB)
    val Red600 = Color(0xFFDC2626)
    val Amber700 = Color(0xFFB45309)
}

/** Colores semánticos de la app (más de los que trae Material 3). */
@Immutable
data class ClpColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val navBar: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** Verde esmeralda: acciones principales. */
    val accent: Color,
    val onAccent: Color,
    /** Verde legible como texto sobre el fondo. */
    val accentText: Color,
    /** Azul cobalto: indicadores oficiales (UF, UTM). */
    val institutional: Color,
    val institutionalText: Color,
    val positive: Color,
    val negative: Color,
    val neutral: Color,
    val warning: Color,
    val warningText: Color,
)

val DarkClpColors = ClpColors(
    isDark = true,
    background = Palette.Midnight,
    surface = Palette.Surface,
    surfaceElevated = Palette.SurfaceHigh,
    border = Palette.Border,
    navBar = Palette.MidnightNav,
    textPrimary = Palette.TextPrimary,
    textSecondary = Palette.TextSecondary,
    accent = Palette.Emerald,
    onAccent = Palette.EmeraldInk,
    accentText = Palette.EmeraldText,
    institutional = Palette.Cobalt,
    institutionalText = Palette.CobaltText,
    positive = Palette.EmeraldBright,
    negative = Palette.CoralText,
    neutral = Palette.TextSecondary,
    warning = Palette.Amber,
    warningText = Palette.AmberText,
)

val LightClpColors = ClpColors(
    isDark = false,
    background = Palette.Paper,
    surface = Palette.White,
    surfaceElevated = Palette.LightSurfaceHigh,
    border = Palette.LightBorder,
    navBar = Palette.White,
    textPrimary = Palette.Ink,
    textSecondary = Palette.InkSecondary,
    accent = Palette.Emerald600,
    onAccent = Palette.White,
    accentText = Palette.Emerald700,
    institutional = Palette.Cobalt600,
    institutionalText = Palette.Cobalt600,
    positive = Palette.Emerald700,
    negative = Palette.Red600,
    neutral = Palette.InkSecondary,
    warning = Palette.Amber,
    warningText = Palette.Amber700,
)

// Usados por el widget (Glance no lee CompositionLocals de Compose).
val GainLight = Palette.Emerald700
val GainDark = Palette.EmeraldBright
val LossLight = Palette.Red600
val LossDark = Palette.CoralText
