package cl.clpconversor.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

/** Control segmentado tipo píldora: `[ Boleta Honorarios | Calculadora IVA ]`. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    filledSelection: Boolean = true,
) {
    val c = ClpTheme.colors
    val outer = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(outer)
            .background(if (filledSelection) c.surface else c.background)
            .border(1.dp, c.border, outer)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                when {
                    !selected -> c.surface.copy(alpha = 0f)
                    filledSelection -> c.accent
                    else -> c.border
                },
                label = "segmentBg",
            )
            val fg = when {
                !selected -> c.textSecondary
                filledSelection -> c.onAccent
                else -> c.textPrimary
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .selectable(selected = selected, onClick = { onSelect(index) }, role = Role.Tab),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
            }
        }
    }
}

/** Píldora seleccionable (chips de acceso rápido). */
@Composable
fun QuickChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = ClpTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(36.dp)
            .clip(shape)
            .background(if (selected) c.accent.copy(alpha = 0.16f) else c.surface)
            .border(1.dp, if (selected) c.accent else c.border, shape)
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> c.textSecondary.copy(alpha = 0.5f)
                selected -> c.accentText
                else -> c.textPrimary
            },
        )
    }
}

/**
 * Teclado numérico integrado, pensado para una mano.
 * Cada tecla da una vibración corta de teclado. Mantener ⌫ borra todo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumericKeypad(
    onDigit: (Char) -> Unit,
    onComma: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    quickAdds: List<Pair<String, Double>>,
    onQuickAdd: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = ClpTheme.colors
    val view = LocalView.current
    fun tap(action: () -> Unit) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        action()
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickAdds.forEach { (label, amount) ->
                PillKey(label, c.accentText, Modifier.weight(1f)) { tap { onQuickAdd(amount) } }
            }
            PillKey("Limpiar", c.textSecondary, Modifier.weight(1f)) { tap(onClear) }
        }
        val rows = listOf("123", "456", "789")
        rows.forEach { row ->
            Row {
                row.forEach { ch -> Key(ch.toString(), Modifier.weight(1f)) { tap { onDigit(ch) } } }
            }
        }
        Row {
            Key(",", Modifier.weight(1f)) { tap(onComma) }
            Key("0", Modifier.weight(1f)) { tap { onDigit('0') } }
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        onClick = { tap(onBackspace) },
                        onLongClick = { tap(onClear) },
                        onClickLabel = "Borrar",
                        onLongClickLabel = "Borrar todo",
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Borrar", tint = c.textPrimary, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = ClpTheme.colors
    Box(
        modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AmountStyles.Key, color = c.textPrimary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PillKey(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = ClpTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .height(38.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
