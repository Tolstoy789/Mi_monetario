package cl.clpconversor.ui.common

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.data.settings.AlertsRepository
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import cl.clpconversor.domain.model.SyncInterval
import cl.clpconversor.domain.model.SyncSettings
import cl.clpconversor.domain.model.ThemeMode
import cl.clpconversor.widget.ClpWidget
import cl.clpconversor.workers.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val sync: SyncSettings = SyncSettings(),
    val favorites: List<Instrument> = Instrument.DEFAULT_FAVORITES,
    val alerts: List<PriceAlert> = emptyList(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val alerts: AlertsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> =
        settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)

    val uiState: StateFlow<SettingsUiState> = combine(
        settings.themeMode,
        settings.syncSettings,
        settings.favorites,
        alerts.alerts,
    ) { theme, sync, favorites, alertList ->
        SettingsUiState(theme, sync, favorites, alertList.sortedBy { it.createdAtMillis })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settings.setThemeMode(mode)
            // El widget sigue el tema de la app: se redibuja con los colores nuevos.
            try {
                ClpWidget().updateAll(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SettingsViewModel", "No se pudo redibujar el widget", e)
            }
        }
    }

    fun setSyncInterval(interval: SyncInterval) {
        viewModelScope.launch {
            settings.setSyncInterval(interval)
            reschedule()
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            settings.setWifiOnly(enabled)
            reschedule()
        }
    }

    fun toggleFavorite(instrument: Instrument) {
        viewModelScope.launch { settings.toggleFavorite(instrument) }
    }

    fun addAlert(instrument: Instrument, condition: AlertCondition, threshold: Double) {
        viewModelScope.launch { alerts.add(instrument, condition, threshold) }
    }

    fun setAlertEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { alerts.setEnabled(id, enabled) }
    }

    fun deleteAlert(id: String) {
        viewModelScope.launch { alerts.remove(id) }
    }

    private suspend fun reschedule() {
        SyncScheduler.schedulePeriodic(context, settings.syncSettings.first())
    }
}
