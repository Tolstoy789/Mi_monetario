package cl.clpconversor.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.ThemeMode
import cl.clpconversor.domain.model.WidgetSelection
import cl.clpconversor.domain.repository.QuotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WidgetConfigUiState(
    val selected: List<Instrument> = emptyList(),
    val quotes: Map<Instrument, Quote> = emptyMap(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    /** Ya se leyó lo que tenía guardado el widget. */
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
) {
    val canAddMore: Boolean get() = selected.size < WidgetSelection.MAX
}

/** Configuración de un widget. El id llega en los extras del intent (SavedStateHandle). */
@HiltViewModel
class WidgetConfigViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val savedState: SavedStateHandle,
    repository: QuotesRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val appWidgetId: Int =
        savedState.get<Int>(AppWidgetManager.EXTRA_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    // La selección en curso sobrevive a rotaciones y a que Android cierre la app.
    private val selection = savedState.getStateFlow<String?>(KEY_SELECTION, null)
    private val saving = MutableStateFlow(false)

    val uiState: StateFlow<WidgetConfigUiState> = combine(
        selection,
        repository.observeQuotes(),
        settings.themeMode,
        saving,
    ) { csv, quotes, theme, isSaving ->
        WidgetConfigUiState(
            selected = csv?.let(WidgetSelection::parse).orEmpty(),
            quotes = quotes.associateBy { it.instrument },
            themeMode = theme,
            isLoaded = csv != null,
            isSaving = isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WidgetConfigUiState())

    init {
        if (savedState.get<String>(KEY_SELECTION) == null && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            viewModelScope.launch {
                val current = try {
                    WidgetStore.load(context, appWidgetId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo leer el widget $appWidgetId", e)
                    Instrument.DEFAULT_WIDGET
                }
                savedState[KEY_SELECTION] = WidgetSelection.encode(current)
            }
        }
    }

    // Se lee la selección directamente (no uiState) para no perder toques rápidos seguidos.
    private fun currentSelection(): List<Instrument> = selection.value?.let(WidgetSelection::parse).orEmpty()

    fun toggle(instrument: Instrument) {
        savedState[KEY_SELECTION] = WidgetSelection.encode(WidgetSelection.toggle(currentSelection(), instrument))
    }

    fun reset() {
        savedState[KEY_SELECTION] = WidgetSelection.encode(Instrument.DEFAULT_WIDGET)
    }

    /** Guarda, redibuja el widget y avisa con [onSaved] (en el hilo principal). */
    fun save(onSaved: () -> Unit) {
        val chosen = currentSelection()
        if (chosen.isEmpty() || saving.value) return
        saving.value = true
        viewModelScope.launch {
            try {
                WidgetStore.save(context, appWidgetId, chosen)
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo guardar el widget $appWidgetId", e)
                onSaved() // el widget sigue con su selección anterior; no se deja al usuario atrapado
            } finally {
                saving.value = false
            }
        }
    }

    private companion object {
        const val KEY_SELECTION = "selection"
        const val TAG = "WidgetConfig"
    }
}
