package cl.clpconversor.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.ui.theme.ClpTheme
import java.time.Instant
import kotlinx.coroutines.delay

/** Reloj que se actualiza cada 30 s para los textos "hace X min". */
@Composable
fun rememberNow(): Instant {
    val now by produceState(Instant.now()) {
        while (true) {
            delay(30_000)
            value = Instant.now()
        }
    }
    return now
}

/** Píldora "En vivo · hace 2 min" con punto verde que late. */
@Composable
fun LiveStatusPill(
    lastSync: Instant?,
    isRefreshing: Boolean,
    isOffline: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = ClpTheme.colors
    val now = rememberNow()
    val live = !isOffline && lastSync != null
    val tint = when {
        isOffline -> c.warning
        lastSync == null -> c.neutral
        else -> c.accent
    }
    val textColor = when {
        isOffline -> c.warningText
        lastSync == null -> c.textSecondary
        else -> c.accentText
    }
    val label = when {
        isRefreshing -> "Actualizando…"
        isOffline -> "Sin conexión"
        lastSync == null -> "Sin datos"
        else -> "En vivo · ${ChileDates.relative(lastSync, now)}"
    }

    val pulse = rememberInfiniteTransition(label = "livePulse")
    val ring by pulse.animateFloat(1f, 2.4f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing)), label = "ring")
    val ringAlpha by pulse.animateFloat(0.5f, 0f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing)), label = "ringAlpha")

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.3f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
            if (live) {
                Box(
                    Modifier
                        .size(8.dp)
                        .graphicsLayer { scaleX = ring; scaleY = ring; alpha = ringAlpha }
                        .background(tint, CircleShape),
                )
            }
            Box(Modifier.size(8.dp).background(tint, CircleShape))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = textColor, maxLines = 1)
    }
}

/** Botón circular de recarga; gira mientras actualiza. */
@Composable
fun RefreshButton(isRefreshing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ClpTheme.colors
    val spin = rememberInfiniteTransition(label = "refreshSpin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    IconButton(
        onClick = onClick,
        enabled = !isRefreshing,
        modifier = modifier.size(44.dp).border(1.dp, c.border, CircleShape),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = c.surface,
            contentColor = c.textPrimary,
            disabledContainerColor = c.surface,
            disabledContentColor = c.accent,
        ),
    ) {
        Icon(
            Icons.Rounded.Refresh,
            contentDescription = "Actualizar valores",
            modifier = Modifier.size(20.dp).rotate(if (isRefreshing) angle else 0f),
        )
    }
}

/** Aviso ámbar discreto cuando no hay conexión. */
@Composable
fun OfflineBanner(lastSync: Instant?, modifier: Modifier = Modifier) {
    val c = ClpTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val text = lastSync?.let { "Modo sin conexión · Mostrando valores del ${ChileDates.formatShortDateTime(it)}" }
        ?: "Modo sin conexión · Aún no hay valores guardados"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.warning.copy(alpha = 0.12f))
            .border(1.dp, c.warning.copy(alpha = 0.35f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = c.warningText, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.warningText)
    }
}

/** Insignia de variación diaria: verde si sube, roja si baja. */
@Composable
fun ChangeBadge(changePct: Double?, modifier: Modifier = Modifier, suffix: String = "") {
    val c = ClpTheme.colors
    val (text, color) = when {
        changePct == null -> "—" to c.neutral
        changePct > 0.005 -> ClpFormat.formatPercent(changePct) to c.positive
        changePct < -0.005 -> "−" + ClpFormat.formatPercent(-changePct) to c.negative
        else -> "0,00 %" to c.neutral
    }
    Text(
        text = if (suffix.isEmpty()) text else "$text $suffix",
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
