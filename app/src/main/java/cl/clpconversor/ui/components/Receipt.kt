package cl.clpconversor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

enum class ReceiptTone { NORMAL, NEGATIVE }

data class ReceiptLine(val label: String, val value: String, val tone: ReceiptTone = ReceiptTone.NORMAL)

/** Desglose tipo recibo digital con línea punteada y total destacado en verde. */
@Composable
fun ReceiptCard(
    badge: String,
    lines: List<ReceiptLine>,
    totalLabel: String,
    totalValue: String,
    ufEquivalent: String?,
    footnote: String,
    modifier: Modifier = Modifier,
) {
    val c = ClpTheme.colors
    Column(
        modifier.fillMaxWidth().clpCard().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DESGLOSE", style = AmountStyles.Eyebrow, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text(
                badge,
                style = MaterialTheme.typography.labelSmall,
                color = c.institutionalText,
                modifier = Modifier
                    .clpPill(c.institutional.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        lines.forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                Text(line.label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text(
                    line.value,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (line.tone == ReceiptTone.NEGATIVE) c.negative else c.textPrimary,
                )
            }
        }
        DashedDivider(Modifier.padding(vertical = 4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(totalLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
            Text(totalValue, style = AmountStyles.Receipt, color = c.positive)
        }
        if (ufEquivalent != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clpCard(RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Equivale a", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text(ufEquivalent, style = MaterialTheme.typography.titleSmall, color = c.institutionalText)
            }
        }
        Text(footnote, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
    }
}
