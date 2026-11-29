package cl.clpconversor.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.InstrumentCategory
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.WidgetSelection
import cl.clpconversor.ui.components.ChangeBadge
import cl.clpconversor.ui.components.CurrencyAvatar
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.theme.ClpConversorTheme
import cl.clpconversor.ui.theme.ClpTheme
import cl.clpconversor.ui.theme.isDarkTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Elegir qué muestra un widget (hasta 6 valores, en orden). Se abre al agregar el widget en
 * Android 11 o anterior, con el botón de ajustes del widget o al mantenerlo presionado.
 */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    private val viewModel: WidgetConfigViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = viewModel.appWidgetId
        // Al agregar el widget, salir sin guardar lo cancela (así lo pide Android).
        setResult(RESULT_CANCELED, resultIntent(appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val dark = isDarkTheme(state.themeMode)
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            ClpConversorTheme(themeMode = state.themeMode) {
                WidgetConfigScreen(
                    state = state,
                    onToggle = viewModel::toggle,
                    onReset = viewModel::reset,
                    onSave = {
                        viewModel.save {
                            setResult(RESULT_OK, resultIntent(appWidgetId))
                            finish()
                        }
                    },
                    onClose = { finish() },
                )
            }
        }
    }

    private fun resultIntent(appWidgetId: Int): Intent =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}

@Composable
private fun WidgetConfigScreen(
    state: WidgetConfigUiState,
    onToggle: (Instrument) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val c = ClpTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .systemBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = c.textPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text("Configurar widget", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                Text(
                    "${state.selected.size} de ${WidgetSelection.MAX} elegidos",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            TextButton(onClick = onReset, enabled = state.isLoaded) {
                Text("Restablecer", color = c.accentText)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "preview") {
                WidgetPreview(state.selected, state.quotes)
            }
            item(key = "hint") {
                Text(
                    "Toca para agregar o quitar. Se muestran en el orden en que los marcas; " +
                        "si no caben todos, agranda el widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            InstrumentCategory.entries.forEach { category ->
                item(key = "header-${category.name}") {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(Instrument.entries.filter { it.category == category }, key = { it.name }) { instrument ->
                    val position = state.selected.indexOf(instrument)
                    InstrumentOption(
                        instrument = instrument,
                        quote = state.quotes[instrument],
                        position = position,
                        enabled = state.isLoaded && (position >= 0 || state.canAddMore),
                        onClick = { onToggle(instrument) },
                    )
                }
            }
        }

        HorizontalDivider(color = c.border)
        Button(
            onClick = onSave,
            enabled = state.isLoaded && state.selected.isNotEmpty() && !state.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = c.accent,
                contentColor = c.onAccent,
                disabledContainerColor = c.surfaceElevated,
                disabledContentColor = c.textSecondary,
            ),
        ) {
            Text(
                when {
                    state.isSaving -> "Guardando…"
                    state.selected.isEmpty() -> "Elige al menos uno"
                    else -> "Guardar"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Cómo quedará el widget, con los valores guardados en el teléfono. */
@Composable
private fun WidgetPreview(selected: List<Instrument>, quotes: Map<Instrument, Quote>) {
    val c = ClpTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clpCard(RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CLP hoy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c.accentText)
            Spacer(Modifier.weight(1f))
            Text("Vista previa", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
        }
        if (selected.isEmpty()) {
            Text("Elige al menos un valor.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }
        selected.forEach { instrument ->
            val quote = quotes[instrument]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    instrument.widgetLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    quote?.let { ClpFormat.formatClp(it.valueClp, instrument.decimals) } ?: "—",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary,
                )
                Spacer(Modifier.width(8.dp))
                ChangeBadge(quote?.changePct)
            }
        }
    }
}

@Composable
private fun InstrumentOption(
    instrument: Instrument,
    quote: Quote?,
    position: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = ClpTheme.colors
    val selected = position >= 0
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) c.accent.copy(alpha = 0.10f) else Color.Transparent)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CurrencyAvatar(instrument, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                instrument.widgetLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary,
            )
            Text(
                quote?.let { ClpFormat.formatClp(it.valueClp, instrument.decimals) + " · " + instrument.displayName }
                    ?: instrument.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        // Número de orden en el widget, o un círculo vacío si no está elegido.
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(c.accent) else Modifier.border(1.5.dp, c.border, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text(
                    "${position + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.onAccent,
                )
            }
        }
    }
}
