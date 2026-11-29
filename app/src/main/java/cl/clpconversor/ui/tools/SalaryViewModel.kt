package cl.clpconversor.ui.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.data.settings.SalaryProfile
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.domain.usecase.Afp
import cl.clpconversor.domain.usecase.ContractType
import cl.clpconversor.domain.usecase.HealthPlan
import cl.clpconversor.domain.usecase.SalaryCalculator
import cl.clpconversor.domain.usecase.SalaryInput
import cl.clpconversor.domain.usecase.SalaryParams
import cl.clpconversor.domain.usecase.SalaryResult
import cl.clpconversor.ui.components.ReceiptLine
import cl.clpconversor.ui.components.ReceiptTone
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SalaryUiState(
    val rawInput: String = DEFAULT_INPUT,
    /** true = el monto escrito es el líquido que quieres recibir. */
    val fromLiquido: Boolean = false,
    val profile: SalaryProfile = SalaryProfile(),
    val result: SalaryResult? = null,
    val ufClp: Double? = null,
    val utmClp: Double? = null,
) {
    val inputDisplay: String get() = "$ " + ClpFormat.groupInput(rawInput.ifEmpty { "0" })

    val lines: List<ReceiptLine>
        get() {
            val r = result ?: return emptyList()
            val p = profile
            return buildList {
                add(ReceiptLine("Sueldo bruto", clp(r.bruto)))
                if (r.cappedByTope) add(ReceiptLine("Imponible (tope 90 UF)", clp(r.imponible)))
                add(ReceiptLine("AFP ${p.afp.displayName} (${pct(r.afpRatePct)})", "− " + clp(r.afp), ReceiptTone.NEGATIVE))
                val healthLabel = if (p.health == HealthPlan.FONASA) "Salud Fonasa (7 %)" else "Salud Isapre"
                add(ReceiptLine(healthLabel, "− " + clp(r.health), ReceiptTone.NEGATIVE))
                if (r.unemployment > 0) add(ReceiptLine("Seguro de cesantía (0,6 %)", "− " + clp(r.unemployment), ReceiptTone.NEGATIVE))
                val taxLabel = if (r.tax == 0L) "Impuesto único (exento)" else "Impuesto único (tramo ${pct(r.taxBracketPct)})"
                add(ReceiptLine(taxLabel, "− " + clp(r.tax), ReceiptTone.NEGATIVE))
            }
        }

    val footnote: String
        get() {
            val uf = ufClp?.let { "UF ${ClpFormat.formatClp(it, 2)}" } ?: "UF sin datos"
            val utm = utmClp?.let { "UTM ${ClpFormat.formatClp(it, 0)}" } ?: "UTM sin datos"
            return "$uf · $utm · Topes 2026: 90 UF (AFP y salud) y 135,2 UF (cesantía). " +
                "Estimación para trabajadores dependientes; no incluye bonos no imponibles."
        }

    companion object {
        const val DEFAULT_INPUT = "1000000"
        private fun clp(v: Long) = ClpFormat.formatClp(v.toDouble(), 0)
        private fun pct(v: Double) = ClpFormat.formatNumber(v, if (v % 1.0 == 0.0) 0 else 2) + " %"
    }
}

/** Sueldo líquido: AFP, salud, seguro de cesantía e impuesto único con la UF y UTM del día. */
@HiltViewModel
class SalaryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val settings: SettingsRepository,
    repository: QuotesRepository,
) : ViewModel() {

    private val input = savedState.getStateFlow(KEY_INPUT, SalaryUiState.DEFAULT_INPUT)
    private val fromLiquido = savedState.getStateFlow(KEY_FROM_LIQUIDO, false)

    val uiState: StateFlow<SalaryUiState> = combine(
        input, fromLiquido, settings.salaryProfile, repository.observeQuotes(),
    ) { raw, liquidoMode, profile, quotes ->
        val uf = quotes.firstOrNull { it.instrument == Instrument.UF }?.valueClp
        val utm = quotes.firstOrNull { it.instrument == Instrument.UTM }?.valueClp
        val amount = raw.toLongOrNull() ?: 0L
        val result = if (uf != null && utm != null) {
            val params = SalaryParams(ufClp = uf, utmClp = utm)
            val salaryInput = SalaryInput(
                bruto = amount,
                afp = profile.afp,
                health = profile.health,
                isaprePlanUf = profile.isaprePlanUf,
                contract = profile.contract,
            )
            if (liquidoMode) SalaryCalculator.brutoForLiquido(amount, salaryInput, params) else SalaryCalculator.compute(salaryInput, params)
        } else {
            null
        }
        SalaryUiState(raw, liquidoMode, profile, result, uf, utm)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalaryUiState())

    fun onInputChange(text: String) {
        savedState[KEY_INPUT] = text.filter { it.isDigit() }.trimStart('0').take(MAX_DIGITS)
    }

    fun setFromLiquido(on: Boolean) { savedState[KEY_FROM_LIQUIDO] = on }

    fun setAfp(afp: Afp) = updateProfile { it.copy(afp = afp) }
    fun setHealth(plan: HealthPlan) = updateProfile { it.copy(health = plan) }
    fun setContract(contract: ContractType) = updateProfile { it.copy(contract = contract) }

    fun setIsaprePlan(text: String) {
        val value = ClpFormat.parse(text) ?: 0.0
        updateProfile { it.copy(isaprePlanUf = value.coerceIn(0.0, 100.0)) }
    }

    private fun updateProfile(change: (SalaryProfile) -> SalaryProfile) {
        viewModelScope.launch { settings.updateSalaryProfile(change) }
    }

    private companion object {
        const val KEY_INPUT = "salaryInput"
        const val KEY_FROM_LIQUIDO = "salaryFromLiquido"
        const val MAX_DIGITS = 10
    }
}
