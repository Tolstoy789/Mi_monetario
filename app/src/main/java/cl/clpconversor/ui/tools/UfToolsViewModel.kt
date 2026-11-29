package cl.clpconversor.ui.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.HistoryPoint
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.UpcomingValue
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.domain.usecase.UfCalculator
import cl.clpconversor.ui.components.ReceiptLine
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

enum class ReajusteMode(val label: String) {
    /** Pesos de una fecha llevados a pesos de hoy. */
    ACTUALIZAR("Actualizar monto"),
    /** Cuántos pesos son N UF en una fecha (arriendos, dividendos). */
    UF_A_PESOS("UF a pesos"),
}

/** Resultado de buscar la UF de una fecha (puede tardar si hay que pedirla a internet). */
sealed interface UfLookup {
    data object Loading : UfLookup
    data class Found(val point: HistoryPoint) : UfLookup
    data object NotFound : UfLookup
}

data class ReajusteUiState(
    val mode: ReajusteMode = ReajusteMode.ACTUALIZAR,
    val amountText: String = "",
    val date: LocalDate = LocalDate.now(),
    val lookup: UfLookup = UfLookup.Loading,
    val ufToday: HistoryPoint? = null,
    /** Última fecha con UF conocida (publicada por adelantado), para limitar el calendario. */
    val maxDate: LocalDate = LocalDate.now(),
) {
    val amount: Double? get() = ClpFormat.parse(amountText)?.takeIf { it > 0 }

    /** Pesos con separador de miles mientras se escribe; UF con su coma decimal. */
    val amountDisplay: String
        get() = if (mode == ReajusteMode.ACTUALIZAR) {
            "$ " + ClpFormat.groupInput(amountText.ifEmpty { "0" })
        } else {
            amountText.ifEmpty { "0" } + " UF"
        }

    val lines: List<ReceiptLine>
        get() {
            val ufThen = (lookup as? UfLookup.Found)?.point ?: return emptyList()
            val value = amount ?: return emptyList()
            return when (mode) {
                ReajusteMode.ACTUALIZAR -> {
                    val now = ufToday ?: return emptyList()
                    val change = (now.valueClp / ufThen.valueClp - 1) * 100
                    listOf(
                        ReceiptLine("Monto del ${ChileDates.formatDate(date)}", ClpFormat.formatClp(value, 0)),
                        ReceiptLine("UF de esa fecha", ClpFormat.formatClp(ufThen.valueClp, 2)),
                        ReceiptLine("UF de hoy", ClpFormat.formatClp(now.valueClp, 2)),
                        ReceiptLine("Variación", ClpFormat.formatPercent(change)),
                    )
                }
                ReajusteMode.UF_A_PESOS -> listOf(
                    ReceiptLine("Cantidad", ClpFormat.formatUnit(value, "UF", 2)),
                    ReceiptLine("UF del ${ChileDates.formatDate(ufThen.date)}", ClpFormat.formatClp(ufThen.valueClp, 2)),
                )
            }
        }

    val totalLabel: String get() = if (mode == ReajusteMode.ACTUALIZAR) "Valor actualizado" else "Total en pesos"

    val totalValue: String
        get() {
            val ufThen = (lookup as? UfLookup.Found)?.point ?: return "—"
            val value = amount ?: return "—"
            return when (mode) {
                ReajusteMode.ACTUALIZAR -> ufToday?.let { ClpFormat.formatClp(UfCalculator.adjust(value, ufThen.valueClp, it.valueClp), 0) } ?: "—"
                ReajusteMode.UF_A_PESOS -> ClpFormat.formatClp(value * ufThen.valueClp, 0)
            }
        }

    /** En "Actualizar monto": a cuántas UF equivalía el monto en su fecha. */
    val ufEquivalent: String?
        get() {
            if (mode != ReajusteMode.ACTUALIZAR) return null
            val ufThen = (lookup as? UfLookup.Found)?.point ?: return null
            val value = amount ?: return null
            return ClpFormat.formatUnit(value / ufThen.valueClp, "UF", 4)
        }
}

data class UpcomingUfUiState(
    val today: HistoryPoint? = null,
    val upcoming: List<UpcomingValue> = emptyList(),
)

/** Reajuste por UF y UF de los próximos días. */
@HiltViewModel
class UfToolsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: QuotesRepository,
) : ViewModel() {

    private val mode = savedState.getStateFlow(KEY_MODE, ReajusteMode.ACTUALIZAR.name)
    private val amountText = savedState.getStateFlow(KEY_AMOUNT, DEFAULT_PESOS)
    private val dateEpoch = savedState.getStateFlow(KEY_DATE, ChileDates.today().minusYears(1).toEpochDay())

    private val ufToday: Flow<HistoryPoint?> = repository.observeQuotes().map { quotes ->
        quotes.firstOrNull { it.instrument == Instrument.UF }?.let { HistoryPoint(it.officialDate, it.valueClp) }
    }

    private val upcoming = repository.observeUpcomingUf()

    /** Busca la UF de la fecha elegida; si cambia la fecha a medio camino, se descarta la búsqueda anterior. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val lookup: Flow<UfLookup> = dateEpoch.transformLatest { epoch ->
        emit(UfLookup.Loading)
        val point = repository.valueOn(Instrument.UF, LocalDate.ofEpochDay(epoch))
        emit(if (point != null) UfLookup.Found(point) else UfLookup.NotFound)
    }

    val reajuste: StateFlow<ReajusteUiState> = combine(mode, amountText, dateEpoch, lookup, combine(ufToday, upcoming) { t, u -> t to u }) {
            m, text, epoch, found, (today, next) ->
        ReajusteUiState(
            mode = ReajusteMode.entries.firstOrNull { it.name == m } ?: ReajusteMode.ACTUALIZAR,
            amountText = text,
            date = LocalDate.ofEpochDay(epoch),
            lookup = found,
            ufToday = today,
            maxDate = next.lastOrNull()?.date ?: today?.date ?: ChileDates.today(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReajusteUiState())

    val upcomingUf: StateFlow<UpcomingUfUiState> = combine(ufToday, upcoming) { today, next ->
        UpcomingUfUiState(today, next)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UpcomingUfUiState())

    fun setMode(value: ReajusteMode) {
        savedState[KEY_MODE] = value.name
        // Valores de ejemplo razonables para cada modo.
        if (value == ReajusteMode.UF_A_PESOS) {
            savedState[KEY_AMOUNT] = "10"
            savedState[KEY_DATE] = ChileDates.today().toEpochDay()
        } else {
            savedState[KEY_AMOUNT] = DEFAULT_PESOS
            savedState[KEY_DATE] = ChileDates.today().minusYears(1).toEpochDay()
        }
    }

    /** Recibe el texto del campo (con "$ " o " UF") y guarda sólo el número crudo. */
    fun setAmount(text: String) {
        val clean = text.removePrefix("$ ").removeSuffix(" UF").removeSuffix("UF").trim()
        savedState[KEY_AMOUNT] = if (mode.value == ReajusteMode.UF_A_PESOS.name) {
            // UF: dígitos y una sola coma decimal (el punto también cuenta como coma), hasta 4 decimales.
            val normalized = clean.replace('.', ',').filter { it.isDigit() || it == ',' }
            val intPart = normalized.substringBefore(',').trimStart('0').ifEmpty { if (',' in normalized) "0" else "" }
            if (',' in normalized) intPart.take(9) + "," + normalized.substringAfter(',').replace(",", "").take(4) else intPart.take(9)
        } else {
            clean.filter { it.isDigit() }.trimStart('0').take(13)
        }
    }

    fun setDate(date: LocalDate) { savedState[KEY_DATE] = date.toEpochDay() }

    private companion object {
        const val KEY_MODE = "reajusteMode"
        const val KEY_AMOUNT = "reajusteAmount"
        const val KEY_DATE = "reajusteDate"
        const val DEFAULT_PESOS = "1000000"
    }
}
