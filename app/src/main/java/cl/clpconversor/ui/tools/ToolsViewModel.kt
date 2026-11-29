package cl.clpconversor.ui.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.domain.usecase.TaxCalculator
import cl.clpconversor.ui.components.ReceiptLine
import cl.clpconversor.ui.components.ReceiptTone
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ToolsUiState(
    val tool: Tool = Tool.HONORARIOS,
    /** Dígitos sin formato (pesos enteros). */
    val rawInput: String = "",
    val inputLabel: String = "",
    val switchOn: Boolean = true,
    val switchTitle: String = "",
    val switchHint: String = "",
    val badge: String = "",
    val lines: List<ReceiptLine> = emptyList(),
    val totalLabel: String = "",
    val totalValue: String = "$ 0",
    val ufEquivalent: String? = null,
    val footnote: String = "",
) {
    /** Lo que se ve en el campo grande: "$ 500.000". */
    val inputDisplay: String get() = "$ " + ClpFormat.groupInput(rawInput.ifEmpty { "0" })
}

/**
 * Pantalla "Herramientas Chile": boleta de honorarios (retención SII del año en curso)
 * y calculadora de IVA 19 %. Montos en pesos enteros, como en los documentos tributarios.
 */
@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    repository: QuotesRepository,
    private val clock: Clock,
) : ViewModel() {

    private val tool = savedState.getStateFlow(KEY_TOOL, Tool.HONORARIOS.name)
    private val honorariosInput = savedState.getStateFlow(KEY_HON_INPUT, "500000")
    private val ivaInput = savedState.getStateFlow(KEY_IVA_INPUT, "100000")
    /** Honorarios: true = el monto es el líquido que quieres recibir. */
    private val fromLiquido = savedState.getStateFlow(KEY_FROM_LIQUIDO, true)
    /** IVA: true = el monto ya incluye IVA. */
    private val includesIva = savedState.getStateFlow(KEY_INCLUDES_IVA, false)

    private val uf = repository.observeQuotes().map { list -> list.firstOrNull { it.instrument == Instrument.UF } }

    private val inputs = combine(tool, honorariosInput, ivaInput, fromLiquido, includesIva) { t, hon, iva, liq, incl ->
        Inputs(Tool.entries.firstOrNull { it.name == t } ?: Tool.HONORARIOS, hon, iva, liq, incl)
    }

    val uiState: StateFlow<ToolsUiState> = combine(inputs, uf) { input, ufQuote ->
        buildState(input, ufQuote)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), buildState(Inputs(), null))

    fun selectTool(tool: Tool) { savedState[KEY_TOOL] = tool.name }

    /** Recibe lo que escribe el teclado del sistema y deja sólo dígitos (máx. 12). */
    fun onInputChange(text: String) {
        val digits = text.filter { it.isDigit() }.trimStart('0').take(MAX_DIGITS)
        savedState[currentInputKey()] = digits
    }

    fun onSwitchChange(on: Boolean) {
        val key = if (currentTool() == Tool.IVA) KEY_INCLUDES_IVA else KEY_FROM_LIQUIDO
        savedState[key] = on
    }

    private fun currentTool(): Tool = Tool.entries.firstOrNull { it.name == tool.value } ?: Tool.HONORARIOS

    private fun currentInputKey() = if (currentTool() == Tool.IVA) KEY_IVA_INPUT else KEY_HON_INPUT

    private data class Inputs(
        val tool: Tool = Tool.HONORARIOS,
        val honorarios: String = "500000",
        val iva: String = "100000",
        val fromLiquido: Boolean = true,
        val includesIva: Boolean = false,
    )

    private fun buildState(input: Inputs, ufQuote: Quote?): ToolsUiState {
        val year = LocalDate.now(clock.withZone(ChileDates.ZONE)).year
        // El recibo sólo aplica a boleta e IVA; las demás herramientas tienen su propio ViewModel.
        val state = if (input.tool == Tool.IVA) ivaState(input, ufQuote) else honorariosState(input, year, ufQuote)
        return state.copy(tool = input.tool)
    }

    private fun honorariosState(input: Inputs, year: Int, ufQuote: Quote?): ToolsUiState {
        val amount = input.honorarios.toLongOrNull() ?: 0L
        val rate = TaxCalculator.retentionRate(year)
        val r = if (input.fromLiquido) TaxCalculator.honorariosFromLiquido(amount, rate)
        else TaxCalculator.honorariosFromBruto(amount, rate)
        return ToolsUiState(
            tool = Tool.HONORARIOS,
            rawInput = input.honorarios,
            inputLabel = if (input.fromLiquido) "Líquido que quieres recibir" else "Monto bruto de la boleta",
            switchOn = input.fromLiquido,
            switchTitle = "Calcular desde líquido",
            switchHint = if (input.fromLiquido) "Apágalo para partir del monto bruto" else "Enciéndelo para partir del líquido",
            badge = "Tasa SII $year",
            lines = listOf(
                ReceiptLine("Monto bruto", clp(r.bruto)),
                ReceiptLine("Retención SII vigente", ClpFormat.formatNumber(r.rate * 100, 2) + " %"),
                ReceiptLine("Monto retenido", "− " + clp(r.retencion), ReceiptTone.NEGATIVE),
            ),
            totalLabel = "Líquido a recibir",
            totalValue = clp(r.liquido),
            ufEquivalent = ufEquivalent(r.liquido, ufQuote),
            footnote = footnote(ufQuote, "Retención según Ley 21.133"),
        )
    }

    private fun ivaState(input: Inputs, ufQuote: Quote?): ToolsUiState {
        val amount = input.iva.toLongOrNull() ?: 0L
        val ivaPct = ClpFormat.formatNumber(TaxCalculator.IVA_RATE * 100, 0) + " %"
        val r = if (input.includesIva) TaxCalculator.ivaFromTotal(amount) else TaxCalculator.ivaFromNeto(amount)
        // El total destacado es siempre el monto que la persona no tenía.
        val lines: List<ReceiptLine>
        val totalLabel: String
        val total: Long
        if (input.includesIva) {
            lines = listOf(
                ReceiptLine("Total con IVA", clp(r.total)),
                ReceiptLine("Tasa IVA", ivaPct),
                ReceiptLine("IVA incluido", "− " + clp(r.iva), ReceiptTone.NEGATIVE),
            )
            totalLabel = "Monto neto"
            total = r.neto
        } else {
            lines = listOf(
                ReceiptLine("Monto neto", clp(r.neto)),
                ReceiptLine("Tasa IVA", ivaPct),
                ReceiptLine("IVA a sumar", "+ " + clp(r.iva)),
            )
            totalLabel = "Total con IVA"
            total = r.total
        }
        return ToolsUiState(
            tool = Tool.IVA,
            rawInput = input.iva,
            inputLabel = if (input.includesIva) "Monto con IVA incluido" else "Monto neto (sin IVA)",
            switchOn = input.includesIva,
            switchTitle = "El monto incluye IVA",
            switchHint = if (input.includesIva) "Se separa el IVA del total" else "Se suma el IVA al neto",
            badge = "IVA $ivaPct",
            lines = lines,
            totalLabel = totalLabel,
            totalValue = clp(total),
            ufEquivalent = ufEquivalent(total, ufQuote),
            footnote = footnote(ufQuote, "IVA según DL 825"),
        )
    }

    private fun clp(value: Long) = ClpFormat.formatClp(value.toDouble(), 0)

    private fun ufEquivalent(pesos: Long, ufQuote: Quote?): String? {
        if (ufQuote == null || ufQuote.valueClp <= 0.0) return null
        return ClpFormat.formatUnit(pesos / ufQuote.valueClp, "UF", Instrument.UF.unitDecimals)
    }

    private fun footnote(ufQuote: Quote?, legal: String): String {
        val ufPart = ufQuote?.let {
            "UF del ${ChileDates.formatDate(it.officialDate)}: ${ClpFormat.formatClp(it.valueClp, 2)}"
        } ?: "Sin valor UF guardado todavía"
        return "$ufPart · $legal"
    }

    private companion object {
        const val KEY_TOOL = "tool"
        const val KEY_HON_INPUT = "honorariosInput"
        const val KEY_IVA_INPUT = "ivaInput"
        const val KEY_FROM_LIQUIDO = "fromLiquido"
        const val KEY_INCLUDES_IVA = "includesIva"
        const val MAX_DIGITS = 12
    }
}
