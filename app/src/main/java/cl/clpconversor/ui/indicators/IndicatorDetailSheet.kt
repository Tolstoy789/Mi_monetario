package cl.clpconversor.ui.indicators

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.ui.components.AlertEditorDialog
import cl.clpconversor.ui.components.ChangeBadge
import cl.clpconversor.ui.components.CurrencyAvatar
import cl.clpconversor.ui.components.InteractiveLineChart
import cl.clpconversor.ui.components.SegmentedControl
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.components.rememberNotificationPermissionRequest
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorDetailSheet(
    quote: Quote,
    detail: DetailUiState,
    quotes: Map<Instrument, Quote>,
    onRange: (ChartRange) -> Unit,
    onConvert: () -> Unit,
    onCreateAlert: (AlertCondition, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = ClpTheme.colors
    val instrument = quote.instrument
    val points = detail.points
    var showAlertEditor by rememberSaveable { mutableStateOf(false) }
    val requestPermission = rememberNotificationPermissionRequest()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CurrencyAvatar(instrument)
                Column {
                    Text(instrument.displayName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(
                        "${quote.source} · oficial al ${ChileDates.formatDate(quote.officialDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ClpFormat.formatClp(quote.valueClp, instrument.decimals), style = AmountStyles.Detail, color = c.textPrimary)
                ChangeBadge(quote.changePct, suffix = "hoy")
            }

            SegmentedControl(
                options = ChartRange.entries.map { it.label },
                selectedIndex = detail.range.ordinal,
                onSelect = { onRange(ChartRange.entries[it]) },
                filledSelection = false,
            )

            if (points.size < 2) {
                Box(Modifier.fillMaxWidth().height(170.dp).clpCard(RoundedCornerShape(16.dp)).padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "El historial se arma con los valores que la app guarda cada día. Vuelve en unos días para ver la tendencia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                    )
                }
            } else {
                InteractiveLineChart(
                    points = points,
                    decimals = instrument.decimals,
                    description = "Tendencia de ${instrument.displayName} en ${detail.range.title}. Toca o arrastra para ver cada valor.",
                )
                Row {
                    Text(ChileDates.formatShortDate(points.first().date), style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Text(ChileDates.formatShortDate(points.last().date), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
                val max = points.maxBy { it.valueClp }
                val min = points.minBy { it.valueClp }
                val change = (points.last().valueClp - points.first().valueClp) / points.first().valueClp * 100
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("Máximo", ClpFormat.formatClp(max.valueClp, instrument.decimals), ChileDates.formatShortDate(max.date), Modifier.weight(1f))
                    StatBox("Mínimo", ClpFormat.formatClp(min.valueClp, instrument.decimals), ChileDates.formatShortDate(min.date), Modifier.weight(1f))
                    StatBox(
                        detail.range.title,
                        (if (change >= 0) "" else "−") + ClpFormat.formatPercent(kotlin.math.abs(change)).let { if (change > 0) it else it.removePrefix("+") },
                        "desde ${ClpFormat.formatNumber(points.first().valueClp, instrument.decimals)}",
                        Modifier.weight(1f),
                        valueColor = if (change >= 0) c.positive else c.negative,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.background)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = "Crear alerta de precio") { showAlertEditor = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = "Crear alerta", tint = c.textPrimary)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accent)
                        .clickable(role = Role.Button, onClick = onConvert),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(convertLabel(instrument), style = MaterialTheme.typography.titleMedium, color = c.onAccent)
                }
            }
        }
    }

    if (showAlertEditor) {
        AlertEditorDialog(
            fixedInstrument = instrument,
            quotes = quotes,
            onSave = { _, condition, threshold ->
                onCreateAlert(condition, threshold)
                showAlertEditor = false
                requestPermission()
            },
            onDismiss = { showAlertEditor = false },
        )
    }
}

private fun convertLabel(instrument: Instrument) = when (instrument) {
    Instrument.USD -> "Convertir dólares"
    Instrument.EUR -> "Convertir euros"
    Instrument.UF -> "Convertir UF"
    Instrument.UTM -> "Convertir UTM"
    else -> "Convertir ${instrument.code}"
}

@Composable
private fun StatBox(label: String, value: String, caption: String, modifier: Modifier, valueColor: androidx.compose.ui.graphics.Color? = null) {
    val c = ClpTheme.colors
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(c.background).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor ?: c.textPrimary, maxLines = 1)
        Text(caption, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
    }
}
