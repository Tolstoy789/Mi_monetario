package cl.clpconversor.ui.common

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.RefreshResult
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.workers.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QuotesUiState(
    val quotes: Map<Instrument, Quote> = emptyMap(),
    val lastSync: Instant? = null,
    val isRefreshing: Boolean = false,
    /** La última actualización no trajo ningún dato (sin internet o todas las fuentes caídas). */
    val isOffline: Boolean = false,
    /** Fuentes que fallaron en la última actualización parcial. */
    val failedSources: List<String> = emptyList(),
) {
    /** Primera carga: sin caché y descargando (se muestran skeletons). */
    val isFirstLoad: Boolean get() = quotes.isEmpty() && isRefreshing
}

/**
 * Estado compartido por toda la app (vive mientras la Activity exista):
 * valores en caché, sincronización y la pantalla pedida desde fuera (widget, alerta, acceso directo).
 */
@HiltViewModel
class QuotesViewModel @Inject constructor(
    repository: QuotesRepository,
    private val coordinator: SyncCoordinator,
) : ViewModel() {

    private val refreshing = MutableStateFlow(false)
    private val lastResult = MutableStateFlow<RefreshResult?>(null)

    val uiState: StateFlow<QuotesUiState> = combine(
        repository.observeQuotes(),
        repository.observeLastSync(),
        refreshing,
        lastResult,
    ) { quotes, lastSync, isRefreshing, result ->
        QuotesUiState(
            quotes = quotes.associateBy { it.instrument },
            lastSync = lastSync,
            isRefreshing = isRefreshing,
            isOffline = result != null && !result.isSuccess,
            failedSources = result?.failedSources.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuotesUiState())

    private val _pendingLaunch = MutableStateFlow<LaunchRequest?>(null)
    /** Pantalla que hay que abrir; la consume la pantalla de destino. */
    val pendingLaunch: StateFlow<LaunchRequest?> = _pendingLaunch

    fun handleLaunch(request: LaunchRequest) { _pendingLaunch.value = request }
    fun consumeLaunch() { _pendingLaunch.value = null }

    /** "Convertir dólares" desde el detalle de un indicador. */
    fun requestConversionFrom(instrument: Instrument) = handleLaunch(LaunchRequest.Convert(instrument))

    /** Pull-to-refresh y botón de recargar. */
    fun refresh() = launchRefresh(onlyIfStale = false)

    /** Al abrir o volver a la app: sólo si los datos tienen más de 15 minutos. */
    fun refreshIfStale() = launchRefresh(onlyIfStale = true)

    private fun launchRefresh(onlyIfStale: Boolean) {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            try {
                val result = coordinator.refresh(onlyIfStale) ?: return@launch
                lastResult.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("QuotesViewModel", "Error al actualizar", e)
                lastResult.value = RefreshResult(updatedCount = 0, failedSources = listOf("Base de datos"))
            } finally {
                refreshing.value = false
            }
        }
    }
}
