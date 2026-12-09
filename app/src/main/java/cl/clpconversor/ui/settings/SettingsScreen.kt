package cl.clpconversor.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.app.NotificationManagerCompat
import cl.clpconversor.BuildConfig
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import cl.clpconversor.domain.model.SyncInterval
import cl.clpconversor.domain.model.ThemeMode
import cl.clpconversor.domain.usecase.AlertTexts
import cl.clpconversor.ui.common.QuotesUiState
import cl.clpconversor.ui.common.SettingsViewModel
import cl.clpconversor.ui.components.AlertEditorDialog
import cl.clpconversor.ui.components.CurrencyAvatar
import cl.clpconversor.ui.components.QuickChip
import cl.clpconversor.ui.components.SegmentedControl
import cl.clpconversor.ui.components.chipLabel
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.components.rememberNotificationPermissionRequest
import cl.clpconversor.ui.components.rememberNow
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme
import cl.clpconversor.widget.ClpWidgetReceiver

@Composable
fun SettingsScreen(
    quotesState: QuotesUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    var showEditor by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = c.textPrimary)
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
        }

        Section("Apariencia") {
            SegmentedControl(
                options = ThemeMode.entries.map { if (it == ThemeMode.SYSTEM) "Sistema" else it.label },
                selectedIndex = state.themeMode.ordinal,
                onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) },
                filledSelection = false,
            )
        }

        Section("Actualización automática") {
            Text("Cada cuánto se descargan los valores en segundo plano", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            SegmentedControl(
                options = SyncInterval.entries.map { it.label },
                selectedIndex = state.sync.interval.ordinal,
                onSelect = { viewModel.setSyncInterval(SyncInterval.entries[it]) },
                filledSelection = false,
            )
            SwitchRow(
                title = "Sólo con Wi-Fi",
                subtitle = "No usa tus datos móviles en segundo plano",
                checked = state.sync.wifiOnly,
                onCheckedChange = viewModel::setWifiOnly,
            )
            val now = rememberNow()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    quotesState.lastSync?.let { "Última actualización: " + ChileDates.relative(it, now) } ?: "Aún no se ha descargado nada",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                PillButton(if (quotesState.isRefreshing) "Actualizando…" else "Actualizar ahora", enabled = !quotesState.isRefreshing, onClick = onRefresh)
            }
        }

        Section("Monedas favoritas") {
            Text(
                "Aparecen como accesos rápidos en el Conversor (hasta 8).",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            FavoritesPicker(state.favorites, viewModel::toggleFavorite)
        }

        Section("Alertas de precio") {
            NotificationsStatus()
            if (state.alerts.isEmpty()) {
                Text(
                    "Todavía no tienes alertas. Crea una aquí o desde el detalle de cualquier indicador.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            } else {
                state.alerts.forEach { alert ->
                    AlertRow(
                        alert = alert,
                        onEnabledChange = { viewModel.setAlertEnabled(alert.id, it) },
                        onDelete = { viewModel.deleteAlert(alert.id) },
                    )
                }
            }
            PillButton("Nueva alerta", icon = true, enabled = quotesState.quotes.isNotEmpty()) { showEditor = true }
        }

        Section("Widget") {
            Text(
                "Cada widget muestra hasta 6 valores, en el orden que elijas, y sigue el tema de la app. " +
                    "Para cambiarlos toca el ícono de ajustes del widget o mantenlo presionado.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            val context = LocalContext.current
            val widgetManager = remember { context.getSystemService(AppWidgetManager::class.java) }
            if (widgetManager?.isRequestPinAppWidgetSupported == true) {
                PillButton("Agregar a la pantalla de inicio", icon = true) {
                    widgetManager.requestPinAppWidget(ComponentName(context, ClpWidgetReceiver::class.java), null, null)
                }
            }
        }

        Section("IA local") {
            LocalAiSettings()
        }

        Section("Respaldo") {
            Text(
                "Tus ajustes, alertas e historial se guardan en tu cuenta de Google con el respaldo automático de Android. " +
                    "Al cambiar de teléfono y restaurar, la app vuelve como la dejaste.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }

        Section("Acerca de") {
            InfoLine("Versión", BuildConfig.VERSION_NAME)
            InfoLine("Indicadores chilenos", "mindicador.cl · respaldo findic.cl")
            InfoLine("Divisas", "open.er-api.com")
            InfoLine("Oro y plata", "gold-api.com")
            InfoLine("Cripto", "coingecko.com")
            Text(
                "Tipografía Plus Jakarta Sans (SIL Open Font License 1.1). Valores referenciales, no constituyen asesoría financiera.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }
    }

    if (showEditor) {
        val requestPermission = rememberNotificationPermissionRequest()
        AlertEditorDialog(
            fixedInstrument = null,
            quotes = quotesState.quotes,
            onSave = { instrument, condition, threshold ->
                viewModel.addAlert(instrument, condition, threshold)
                showEditor = false
                requestPermission()
            },
            onDismiss = { showEditor = false },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val c = ClpTheme.colors
    Column(
        Modifier.fillMaxWidth().clpCard().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title.uppercase(), style = AmountStyles.Eyebrow, color = c.textSecondary)
        content()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = ClpTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = clpSwitchColors())
    }
}

@Composable
fun clpSwitchColors() = ClpTheme.colors.let { c ->
    SwitchDefaults.colors(
        checkedThumbColor = c.onAccent,
        checkedTrackColor = c.accent,
        checkedBorderColor = c.accent,
        uncheckedThumbColor = c.textSecondary,
        uncheckedTrackColor = c.background,
        uncheckedBorderColor = c.border,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesPicker(favorites: List<Instrument>, onToggle: (Instrument) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Instrument.entries.forEach { instrument ->
            val selected = instrument in favorites
            QuickChip(
                label = instrument.chipLabel,
                selected = selected,
                enabled = selected || favorites.size < 8,
                onClick = { onToggle(instrument) },
            )
        }
    }
}

@Composable
private fun AlertRow(alert: PriceAlert, onEnabledChange: (Boolean) -> Unit, onDelete: () -> Unit) {
    val c = ClpTheme.colors
    val instrument = alert.instrumentOrNull
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.background).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CurrencyAvatar(instrument, size = 32.dp)
        Column(Modifier.weight(1f)) {
            Text(instrument?.displayName ?: alert.instrument, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(AlertTexts.rule(alert), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Switch(checked = alert.enabled, onCheckedChange = onEnabledChange, colors = clpSwitchColors())
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Borrar alerta", tint = c.textSecondary)
        }
    }
}

/** Avisa si Android tiene bloqueadas las notificaciones de la app y ofrece arreglarlo. */
@Composable
private fun NotificationsStatus() {
    val c = ClpTheme.colors
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var asked by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(asked) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val request = rememberNotificationPermissionRequest { granted ->
        enabled = granted
        asked++
    }
    if (enabled) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.warning.copy(alpha = 0.14f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = c.warningText)
        Text(
            "Las notificaciones están desactivadas: las alertas no se verán.",
            style = MaterialTheme.typography.bodySmall,
            color = c.warningText,
            modifier = Modifier.weight(1f),
        )
        PillButton("Activar") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && asked == 0) {
                request()
            } else {
                // Si ya se negó, sólo se puede activar desde los ajustes de Android.
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val c = ClpTheme.colors
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
    }
}

@Composable
private fun PillButton(label: String, icon: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val c = ClpTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (enabled) c.accent.copy(alpha = 0.16f) else c.surfaceElevated)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon) Icon(Icons.Rounded.Add, contentDescription = null, tint = c.accentText, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (enabled) c.accentText else c.textSecondary)
        }
    }
}
