package cl.clpconversor.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import cl.clpconversor.R

/** Plus Jakarta Sans (SIL Open Font License 1.1), incluida en res/font. */
val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
)

/**
 * Regla crítica: todos los estilos usan números tabulares ("tnum"),
 * así los dígitos no saltan al escribir o al actualizarse los valores.
 */
private const val TABULAR = "tnum"

private fun style(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit,
    letterSpacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
    fontFeatureSettings = TABULAR,
)

val ClpTypography = Typography(
    displayLarge = style(48.sp, FontWeight.ExtraBold, 56.sp, (-0.5).sp),
    displayMedium = style(40.sp, FontWeight.ExtraBold, 48.sp, (-0.5).sp),
    displaySmall = style(36.sp, FontWeight.Bold, 44.sp, (-0.4).sp),
    headlineLarge = style(30.sp, FontWeight.Bold, 38.sp, (-0.3).sp),
    headlineMedium = style(26.sp, FontWeight.Bold, 32.sp, (-0.2).sp),
    headlineSmall = style(22.sp, FontWeight.Bold, 28.sp, (-0.1).sp),
    titleLarge = style(20.sp, FontWeight.Bold, 26.sp),
    titleMedium = style(16.sp, FontWeight.Bold, 22.sp),
    titleSmall = style(14.sp, FontWeight.SemiBold, 20.sp),
    bodyLarge = style(16.sp, FontWeight.Normal, 24.sp),
    bodyMedium = style(14.sp, FontWeight.Normal, 20.sp),
    bodySmall = style(12.sp, FontWeight.Normal, 16.sp),
    labelLarge = style(14.sp, FontWeight.SemiBold, 20.sp),
    labelMedium = style(12.sp, FontWeight.SemiBold, 16.sp),
    labelSmall = style(11.sp, FontWeight.SemiBold, 14.sp, 0.5.sp),
)

/** Estilos para montos, fuera de la escala de Material. */
object AmountStyles {
    /** Campo principal del conversor: 36 sp, negrita. */
    val Hero = style(36.sp, FontWeight.Bold, 44.sp, (-0.5).sp)
    val HeroCompact = style(28.sp, FontWeight.Bold, 36.sp, (-0.4).sp)
    val HeroSmall = style(22.sp, FontWeight.Bold, 28.sp, (-0.2).sp)
    /** Valor en tarjetas del dashboard. */
    val Card = style(19.sp, FontWeight.Bold, 24.sp, (-0.1).sp)
    /** Total destacado del recibo. */
    val Receipt = style(26.sp, FontWeight.ExtraBold, 32.sp, (-0.3).sp)
    /** Valor grande del detalle. */
    val Detail = style(34.sp, FontWeight.ExtraBold, 40.sp, (-0.5).sp)
    /** Teclas del teclado numérico. */
    val Key = style(24.sp, FontWeight.SemiBold, 28.sp)
    /** Eyebrow en mayúsculas ("TIENES", "DESGLOSE"). */
    val Eyebrow = style(12.sp, FontWeight.SemiBold, 16.sp, 0.8.sp)

    /** Reduce el tamaño del monto principal cuando el número es largo. */
    fun heroFor(text: String): TextStyle = when {
        text.length > 15 -> HeroSmall
        text.length > 11 -> HeroCompact
        else -> Hero
    }
}
