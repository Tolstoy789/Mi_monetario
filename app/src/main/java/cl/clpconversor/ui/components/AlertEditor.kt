package cl.clpconversor.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.usecase.AlertTexts
import cl.clpconversor.ui.theme.ClpTheme

/**
 * Diálogo para crear una alerta de precio.
 * [fixedInstrument] = la alerta es de ese instrumento (desde el detalle); null = se elige de la lista.
 */
@Composable
fun AlertEditorDialog(
    fixedInstrument: Instrument?,
    quotes: Map<Instrument, Quote>,
    onSave: (Instrument, AlertCondition, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = ClpTheme.colors
    val options = remember(quotes) { Instrument.entries.filter { it in quotes } }
    var instrumentName by rememberSaveable { mutableStateOf((fixedInstrument ?: options.firstOrNull() ?: Instrument.USD).name) }
    val instrument = Instrument.fromName(instrumentName) ?: Instrument.USD
    var conditionIndex by rememberSaveable { mutableStateOf(0) }
    val condition = AlertCondition.entries[conditionIndex]
    val current = quotes[instrument]?.valueClp

    fun suggested(): String {
        val value = AlertTexts.suggestedThreshold(instrument, current ?: 0.0, condition)
        val decimals = if (condition == AlertCondition.DAILY_CHANGE) 1 else instrument.decimals
        return ClpFormat.formatNumber(value, decimals)
    }

    var text by rememberSaveable(instrumentName, conditionIndex) { mutableStateOf(suggested()) }
    val threshold = ClpFormat.parse(text)?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Nueva alerta", color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (fixedInstrument == null) {
                    InstrumentDropdown(instrument, options) { instrumentName = it.name }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrencyAvatar(instrument, size = 32.dp)
                        Text(instrument.displayName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    }
                }
                current?.let {
                    Text(
                        "Ahora: ${ClpFormat.formatClp(it, instrument.decimals)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                SegmentedControl(
                    options = listOf("Sube de", "Baja de", "Varía %"),
                    selectedIndex = conditionIndex,
                    onSelect = { conditionIndex = it },
                    filledSelection = false,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() || it == ',' || it == '.' } },
                    singleLine = true,
                    label = { Text(if (condition == AlertCondition.DAILY_CHANGE) "Porcentaje" else "Valor en pesos") },
                    prefix = { if (condition != AlertCondition.DAILY_CHANGE) Text("$ ") },
                    suffix = { if (condition == AlertCondition.DAILY_CHANGE) Text(" %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = threshold == null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        cursorColor = c.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (condition == AlertCondition.DAILY_CHANGE) {
                        "Te avisamos una vez al día si sube o baja al menos ese porcentaje."
                    } else {
                        "Te avisamos una vez cuando cruce ese valor. Se revisa en cada actualización automática."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { threshold?.let { onSave(instrument, condition, it) } }, enabled = threshold != null) {
                Text("Guardar", color = if (threshold != null) c.accentText else c.textSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = c.textSecondary) }
        },
    )
}

@Composable
private fun InstrumentDropdown(selected: Instrument, options: List<Instrument>, onSelect: (Instrument) -> Unit) {
    val c = ClpTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = "Elegir instrumento") { expanded = true }
                .clpCard(RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CurrencyAvatar(selected, size = 32.dp)
            Text(selected.displayName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName) },
                    leadingIcon = { CurrencyAvatar(option, size = 24.dp) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
