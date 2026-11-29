package cl.clpconversor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.InstrumentCategory
import cl.clpconversor.ui.theme.ClpTheme
import cl.clpconversor.ui.theme.Palette
import cl.clpconversor.ui.theme.PlusJakartaSans
import kotlin.math.cos
import kotlin.math.sin

/** Símbolo corto que va dentro del círculo de cada instrumento. */
val Instrument.symbol: String
    get() = when (this) {
        Instrument.UF -> "UF"
        Instrument.UTM -> "UTM"
        Instrument.IVP -> "IVP"
        Instrument.USD -> "$"
        Instrument.EUR -> "€"
        Instrument.ARS -> "AR$"
        Instrument.BRL -> "R$"
        Instrument.PEN -> "S/"
        Instrument.BOB -> "Bs"
        Instrument.MXN -> "MX$"
        Instrument.COP -> "CO$"
        Instrument.GBP -> "£"
        Instrument.CNY -> "CN¥"
        Instrument.JPY -> "¥"
        Instrument.XAU_OZ, Instrument.XAU_G -> "Au"
        Instrument.XAG_OZ -> "Ag"
        Instrument.COBRE_LB -> "Cu"
        Instrument.BTC -> "₿"
        Instrument.USDT -> "₮"
    }

/** Texto de los chips de acceso rápido. */
val Instrument.chipLabel: String
    get() = when (this) {
        Instrument.XAU_OZ -> "Oro (oz)"
        Instrument.XAU_G -> "Oro (g)"
        Instrument.XAG_OZ -> "Plata (oz)"
        Instrument.COBRE_LB -> "Cobre (lb)"
        else -> code
    }

/** Nombre corto para chips y tarjetas. */
val Instrument.shortLabel: String
    get() = when (this) {
        Instrument.USD -> "Dólar observado"
        Instrument.XAU_OZ -> "Oro · onza"
        Instrument.XAU_G -> "Oro (g)"
        Instrument.XAG_OZ -> "Plata · onza"
        Instrument.COBRE_LB -> "Cobre · libra"
        else -> displayName
    }

@Composable
private fun tintFor(instrument: Instrument): Color {
    val c = ClpTheme.colors
    return when {
        instrument == Instrument.COBRE_LB -> Palette.Copper
        instrument == Instrument.XAU_OZ || instrument == Instrument.XAU_G -> Palette.Gold
        instrument == Instrument.XAG_OZ -> c.textSecondary
        instrument.category == InstrumentCategory.INDICADOR_CHILENO -> c.institutional
        instrument.category == InstrumentCategory.CRIPTO -> Palette.Amber
        else -> c.accent
    }
}

/** Ícono circular: bandera de Chile para CLP (null) o símbolo del instrumento. */
@Composable
fun CurrencyAvatar(instrument: Instrument?, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    if (instrument == null) {
        ChileFlag(modifier.size(size))
        return
    }
    val tint = tintFor(instrument)
    val c = ClpTheme.colors
    val textColor = if (c.isDark) lerpToWhite(tint) else tint
    Box(
        modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        val symbol = instrument.symbol
        Text(
            text = symbol,
            color = textColor,
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = when {
                symbol.length >= 3 -> (size.value * 0.26f).sp
                symbol.length == 2 -> (size.value * 0.32f).sp
                else -> (size.value * 0.42f).sp
            },
        )
    }
}

private fun lerpToWhite(color: Color, amount: Float = 0.45f) = Color(
    red = color.red + (1f - color.red) * amount,
    green = color.green + (1f - color.green) * amount,
    blue = color.blue + (1f - color.blue) * amount,
)

/** Bandera de Chile recortada en círculo. */
@Composable
fun ChileFlag(modifier: Modifier = Modifier) {
    Canvas(modifier.clip(CircleShape)) {
        val w = size.width
        val h = size.height
        drawRect(Color.White, size = Size(w, h / 2))
        drawRect(Color(0xFFD52B1E), topLeft = Offset(0f, h / 2), size = Size(w, h / 2))
        val square = w * 0.42f
        drawRect(Color(0xFF0039A6), size = Size(square, h / 2))
        // Estrella blanca de 5 puntas centrada en el cuadro azul.
        val cx = square / 2
        val cy = h / 4
        val outer = h * 0.13f
        val inner = outer * 0.4f
        val star = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val angle = Math.toRadians(-90.0 + i * 36.0)
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(star, Color.White)
    }
}
