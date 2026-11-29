package cl.clpconversor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.clpconversor.ui.theme.ClpTheme

/** Tarjeta de la marca: superficie + borde sutil de 1 dp. */
fun Modifier.clpCard(shape: Shape = RoundedCornerShape(24.dp)): Modifier = composed {
    val c = ClpTheme.colors
    this
        .clip(shape)
        .background(c.surface, shape)
        .border(1.dp, c.border, shape)
}

/** Brillo que recorre un placeholder mientras cargan los datos. */
fun Modifier.shimmer(): Modifier = composed {
    val c = ClpTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerProgress",
    )
    drawBehind {
        val width = size.width
        val x = -width + progress * 2 * width
        drawRect(
            Brush.linearGradient(
                colors = listOf(c.surface, c.surfaceElevated, c.surface),
                start = Offset(x, 0f),
                end = Offset(x + width, size.height),
            ),
        )
    }
}

/** Bloque gris animado (skeleton loader). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, height: Dp = 16.dp, shape: Shape = RoundedCornerShape(8.dp)) {
    Box(
        modifier
            .height(height)
            .clip(shape)
            .border(1.dp, ClpTheme.colors.border, shape)
            .shimmer(),
    )
}

/** Línea punteada del recibo digital. */
@Composable
fun DashedDivider(modifier: Modifier = Modifier) {
    val color = ClpTheme.colors.border
    Canvas(modifier.fillMaxWidth().height(2.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
    }
}

/** Fondo de píldora (insignias pequeñas). */
fun Modifier.clpPill(color: androidx.compose.ui.graphics.Color): Modifier =
    this.clip(RoundedCornerShape(50)).background(color)
