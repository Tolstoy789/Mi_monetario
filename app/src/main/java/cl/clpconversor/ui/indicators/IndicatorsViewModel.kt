package cl.clpconversor.ui.indicators

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.data.settings.AlertsRepository
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.EconomicIndicator
import cl.clpconversor.domain.model.EconomicRate
import cl.clpconversor.domain.model.HistoryPoint
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.repository.QuotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Rangos del gráfico del detalle. */
enum class ChartRange(val days: Int, val label: String, val title: String) {
    D7(7, "7 d", "7 días"),
    D30(30, "30 d", "30 días"),
    D90(90, "90 d", "90 días"),
    Y1(365, "1 año", "1 año"),
}

data class DetailUiState(
    val instrument: Instrument? = null,
    val range: ChartRange = ChartRange.D30,
    val points: List<HistoryPoint> = emptyList(),
)

data class RateCard(val rate: EconomicRate, val history: List<Double>)

@HiltViewModel
class IndicatorsViewModel @Inject constructor(
    private val repository: QuotesRepository,
    private val alerts: AlertsRepository,
) : ViewModel() {

    /** Últimos 7 días de cada instrumento, para los sparklines. */
    val sparklines: StateFlow<Map<Instrument, List<Double>>> =
        combine(
            Instrument.entries.map { instrument ->
                repository.observeHistory(instrument, 7).map { points -> instrument to points.map { it.valueClp } }
            },
        ) { pairs: Array<Pair<Instrument, List<Double>>> -> pairs.toMap() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** IPC, TPM, Imacec y desempleo con sus últimos 12 datos. */
    val rates: StateFlow<List<RateCard>> =
        combine(
            listOf(repository.observeRates()) + EconomicIndicator.entries.map { repository.observeRateHistory(it, 12) },
        ) { parts ->
            @Suppress("UNCHECKED_CAST")
            val current = parts[0] as List<EconomicRate>
            EconomicIndicator.entries.mapIndexedNotNull { index, indicator ->
                val rate = current.firstOrNull { it.indicator == indicator } ?: return@mapIndexedNotNull null
                @Suppress("UNCHECKED_CAST")
                val history = (parts[index + 1] as List<HistoryPoint>).map { it.valueClp }
                RateCard(rate, history)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val selected = MutableStateFlow<Instrument?>(null)
    private val range = MutableStateFlow(ChartRange.D30)

    @OptIn(ExperimentalCoroutinesApi::class)
    val detail: StateFlow<DetailUiState> = combine(selected, range) { i, r -> i to r }
        .flatMapLatest { (i, r) ->
            if (i == null) {
                flowOf(DetailUiState(range = r))
            } else {
                repository.observeHistory(i, r.days).map { DetailUiState(i, r, it) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState())

    fun open(instrument: Instrument) { selected.value = instrument }
    fun close() { selected.value = null }

    fun selectRange(value: ChartRange) {
        range.value = value
        // Los rangos largos necesitan el historial del año (se descarga una vez si falta).
        if (value.days > 30) viewModelScope.launch { runCatching { repository.ensureLongHistory() } }
    }

    fun addAlert(instrument: Instrument, condition: AlertCondition, threshold: Double) {
        viewModelScope.launch { alerts.add(instrument, condition, threshold) }
    }

    companion object {
        /** Grid principal, en este orden. */
        val FEATURED = listOf(Instrument.UF, Instrument.UTM, Instrument.USD, Instrument.EUR, Instrument.XAU_OZ, Instrument.COBRE_LB)
    }
}
