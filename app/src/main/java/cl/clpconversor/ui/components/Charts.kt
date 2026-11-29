package cl.clpconversor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.HistoryPoint
import cl.clpconversor.ui.theme.ClpTheme
import kotlin.math.roundToInt

/** Convierte valores en puntos de pantalla dentro de [width] x [height]. */
private fun toOffsets(values: List<Double>, width: Float, height: Float, padY: Float): List<Offset> {
    val min = values.min()
    val max = values.max()
    val span = (max - min).takeIf { it > 0 } ?: 1.0
    val stepX = if (values.size > 1) width / (values.size - 1) else 0f
    return values.mapIndexed { i, v ->
        val y = if (max == min) height / 2 else padY + ((max - v) / span).toFloat() * (height - 2 * padY)
        Offset(i * stepX, y)
    }
}

/** Línea suavizada con curvas cúbicas entre puntos medios. */
private fun smoothPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val cur = points[i]
        val midX = (prev.x + cur.x) / 2
        cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
    }
}

/** Mini gráfico de 7 días para las tarjetas. */
@Composable
fun Sparkline(values: List<Double>, color: Color, modifier: Modifier = Modifier, height: Dp = 32.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (values.size < 2) {
            drawLine(color.copy(alpha = 0.4f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.dp.toPx())
            return@Canvas
        }
        val pts = toOffsets(values, size.width, size.height, 3.dp.toPx())
        drawPath(smoothPath(pts), color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Gráfico interactivo: arrastra o toca para ver el valor de cada día.
 * Grilla tenue, área degradada y punto final destacado.
 */
@Composable
fun InteractiveLineChart(
    points: List<HistoryPoint>,
    decimals: Int,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 170.dp,
) {
    val c = ClpTheme.colors
    val lineColor = if (points.size >= 2 && points.last().valueClp < points.first().valueClp) c.negative else c.accent
    var selected by remember(points) { mutableIntStateOf(-1) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    fun indexAt(x: Float): Int {
        if (points.size < 2 || boxSize.width == 0) return -1
        val step = boxSize.width.toFloat() / (points.size - 1)
        return (x / step).roundToInt().coerceIn(0, points.lastIndex)
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .onSizeChanged { boxSize = it }
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures(onPress = { selected = indexAt(it.x) })
            }
            .pointerInput(points) {
                detectHorizontalDragGestures(
                    onDragStart = { selected = indexAt(it.x) },
                    onHorizontalDrag = { change, _ -> selected = indexAt(change.position.x) },
                )
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val grid = c.border
            repeat(4) { i ->
                val y = size.height * i / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            if (points.size < 2) return@Canvas
            val pts = toOffsets(points.map { it.valueClp }, size.width, size.height, 10.dp.toPx())
            val line = smoothPath(pts)
            val area = Path().apply {
                addPath(line)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f))))
            drawPath(line, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(lineColor, radius = 4.5.dp.toPx(), center = pts.last())

            if (selected in pts.indices) {
                val p = pts[selected]
                drawLine(
                    c.textSecondary, Offset(p.x, 0f), Offset(p.x, size.height),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
                drawCircle(c.background, radius = 5.dp.toPx(), center = p)
                drawCircle(c.textPrimary, radius = 5.dp.toPx(), center = p, style = Stroke(2.dp.toPx()))
            }
        }

        if (selected in points.indices && points.size >= 2 && boxSize.width > 0) {
            val point = points[selected]
            val step = boxSize.width.toFloat() / (points.size - 1)
            val tooltipWidthPx = with(density) { 116.dp.toPx() }
            val x = (selected * step - tooltipWidthPx / 2).coerceIn(0f, boxSize.width - tooltipWidthPx)
            Column(
                Modifier
                    .offset { IntOffset(x.roundToInt(), 0) }
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.background)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(ChileDates.formatWeekdayShort(point.date), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Text(ClpFormat.formatClp(point.valueClp, decimals), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            }
        }
    }
}
