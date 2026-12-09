package cl.clpconversor.ui.converter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.LastConversion
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.domain.usecase.ConversionCalculator
import cl.clpconversor.domain.usecase.Equivalence
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConverterUiState(
    /** Texto crudo del teclado: coma decimal, sin puntos ("1000000,5"). */
    val input: String = DEFAULT_INPUT,
    /** Origen y destino; null = pesos chilenos. */
    val from: Instrument? = null,
    val to: Instrument? = Instrument.UF,
    val quotes: Map<Instrument, Quote> = emptyMap(),
    val result: Double? = null,
    /** Chips de acceso rápido (Ajustes → Monedas favoritas). */
    val favorites: List<Instrument> = Instrument.DEFAULT_FAVORITES,
    /** true = el monto está "seleccionado": la próxima tecla lo reemplaza en vez de agregarse al final. */
    val replacing: Boolean = true,
) {
    val amount: Double get() = input.replace(',', '.').toDoubleOrNull() ?: 0.0
    val inputDisplay: String get() = ClpFormat.groupInput(input)

    /** Decimales del resultado: los de la unidad, o 0 para pesos (2 si el monto es chico). */
    val resultDecimals: Int
        get() = to?.unitDecimals ?: if ((result ?: 0.0) < 1000.0) 2 else 0

    val resultDisplay: String?
        get() = result?.let { ClpFormat.formatNumber(it, resultDecimals) }

    /** "1 UF = $ 41.384,81" para la unidad que no es peso. */
    val rateLabel: String?
        get() {
            val unit = to ?: from ?: return null
            val q = quotes[unit] ?: return null
            return "1 ${unit.code} = ${ClpFormat.formatClp(q.valueClp, unit.decimals)}"
        }

    /** El monto de entrada en todas las unidades con valor conocido ("Ver en todas"). */
    val equivalences: List<Equivalence>
        get() = ConversionCalculator.convert(amount, from, quotes)?.equivalences.orEmpty()

    /** Texto para compartir: "1.000.000 CLP = UF 24,1636 · 1 UF = $ 41.384,81 (23-11-2026)". */
    val shareText: String?
        get() {
            val resultText = resultDisplay ?: return null
            val fromText = if (from == null) "$ $inputDisplay" else "${from.code} $inputDisplay"
            val toText = if (to == null) "$ $resultText" else "${to.code} $resultText"
            val unit = to ?: from
            val date = unit?.let { quotes[it]?.officialDate }?.let { " (${ChileDates.formatDate(it)})" }.orEmpty()
            return buildString {
                append("$fromText = $toText")
                rateLabel?.let { append("\n").append(it).append(date) }
                append("\nCalculado con CLP Conversor")
            }
        }

    companion object {
        const val DEFAULT_INPUT = "1000000"
    }
}

@HiltViewModel
class ConverterViewModel @Inject constructor(
    repository: QuotesRepository,
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Al abrir la app desde cero (no al volver de segundo plano) se recupera la última conversión. */
    private val isFreshStart = !savedState.contains(KEY_INPUT)

    /** Si el usuario (o un acceso directo) ya cambió algo, no se pisa con la conversión guardada. */
    @Volatile
    private var touched = false

    private val input = savedState.getStateFlow(KEY_INPUT, ConverterUiState.DEFAULT_INPUT)
    private val replacing = savedState.getStateFlow(KEY_REPLACE, true)
    private val from = savedState.getStateFlow<String?>(KEY_FROM, null)
    private val to = savedState.getStateFlow<String?>(KEY_TO, Instrument.UF.name)

    val uiState: StateFlow<ConverterUiState> = combine(
        combine(input, replacing) { text, replace -> text to replace },
        from, to, repository.observeQuotes(), settings.favorites,
    ) { (text, replace), fromName, toName, quoteList, favorites ->
        val quotes = quoteList.associateBy { it.instrument }
        val fromI = fromName.toInstrument()
        val toI = toName.toInstrument()
        val amount = text.replace(',', '.').toDoubleOrNull() ?: 0.0
        ConverterUiState(
            input = text,
            from = fromI,
            to = toI,
            quotes = quotes,
            result = ConversionCalculator.convertBetween(amount, fromI, toI, quotes),
            favorites = favorites,
            replacing = replace,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConverterUiState())

    init {
        viewModelScope.launch {
            if (isFreshStart) {
                settings.lastConversion()?.takeIf { !touched }?.let { last ->
                    savedState[KEY_FROM] = last.from?.name
                    savedState[KEY_TO] = last.to?.name
                    savedState[KEY_INPUT] = last.input.ifEmpty { "0" }
                }
            }
            // Guarda la conversión medio segundo después del último cambio.
            combine(input, from, to) { text, f, t -> LastConversion(text, f.toInstrument(), t.toInstrument()) }
                .drop(1)
                .collectLatest { value ->
                    delay(SAVE_DELAY_MS)
                    settings.saveLastConversion(value)
                }
        }
    }

    private fun String?.toInstrument(): Instrument? = this?.let { runCatching { Instrument.valueOf(it) }.getOrNull() }

    private val maxDecimals: Int get() = from.value.toInstrument()?.unitDecimals ?: 2

    private fun setInput(raw: String, replaceNext: Boolean = false) {
        touched = true
        savedState[KEY_INPUT] = raw
        savedState[KEY_REPLACE] = replaceNext
    }

    /** Tocar el monto lo selecciona: lo siguiente que se escriba lo reemplaza. */
    fun onSelectAmount() {
        savedState[KEY_REPLACE] = true
    }

    fun onDigit(d: Char) {
        if (replacing.value) {
            setInput(d.toString())
            return
        }
        val raw = input.value
        val intPart = raw.substringBefore(',')
        when {
            ',' in raw && raw.substringAfter(',').length >= maxDecimals -> return
            ',' !in raw && intPart.length >= MAX_INT_DIGITS -> return
            raw == "0" -> setInput(d.toString())
            else -> setInput(raw + d)
        }
    }

    fun onComma() {
        if (replacing.value) {
            if (maxDecimals > 0) setInput("0,")
            return
        }
        val raw = input.value
        if (',' in raw || maxDecimals == 0) return
        setInput(if (raw.isEmpty()) "0," else "$raw,")
    }

    fun onBackspace() {
        if (replacing.value) {
            setInput("0")
            return
        }
        val raw = input.value
        setInput(if (raw.length <= 1) "0" else raw.dropLast(1))
    }

    fun onClear() = setInput("0")

    fun onQuickAdd(amount: Double) {
        val current = input.value.replace(',', '.').toDoubleOrNull() ?: 0.0
        setInput(ClpFormat.toRawInput(current + amount, maxDecimals))
    }

    /** Invierte origen y destino, y deja como monto el resultado actual. */
    fun onSwap() {
        touched = true
        val state = uiState.value
        val newFrom = state.to
        val newTo = state.from
        state.result?.let { setInput(ClpFormat.toRawInput(it, newFrom?.unitDecimals ?: 0), replaceNext = true) }
        savedState[KEY_FROM] = newFrom?.name
        savedState[KEY_TO] = newTo?.name
    }

    fun setFrom(instrument: Instrument?) {
        touched = true
        if (instrument == from.value.toInstrument()) return
        if (instrument == to.value.toInstrument()) savedState[KEY_TO] = from.value
        savedState[KEY_FROM] = instrument?.name
        // Ajusta decimales permitidos a la nueva unidad.
        val dec = instrument?.unitDecimals ?: 2
        val raw = input.value
        if (',' in raw && raw.substringAfter(',').length > dec) {
            setInput(raw.substringBefore(',') + if (dec > 0) "," + raw.substringAfter(',').take(dec) else "")
        }
    }

    fun setTo(instrument: Instrument?) {
        touched = true
        if (instrument == to.value.toInstrument()) return
        if (instrument == from.value.toInstrument()) savedState[KEY_FROM] = to.value
        savedState[KEY_TO] = instrument?.name
    }

    /** Desde el asistente: "3 UF en dólares" deja 3 UF → USD en el conversor. */
    fun applyQuery(amount: Double, from: Instrument?, to: Instrument?) {
        touched = true
        savedState[KEY_FROM] = from?.name
        savedState[KEY_TO] = to?.name
        setInput(ClpFormat.toRawInput(amount, from?.unitDecimals ?: 2), replaceNext = true)
    }

    /** Desde el detalle de un indicador: "Convertir dólares" = 1 USD → CLP. */
    fun startFrom(instrument: Instrument) {
        touched = true
        savedState[KEY_FROM] = instrument.name
        savedState[KEY_TO] = null
        setInput("1", replaceNext = true)
    }

    private companion object {
        const val KEY_INPUT = "input"
        const val KEY_FROM = "from"
        const val KEY_TO = "to"
        const val KEY_REPLACE = "replace"
        const val MAX_INT_DIGITS = 13
        const val SAVE_DELAY_MS = 500L
    }
}
