package cl.clpconversor.domain.usecase

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Comisión por depósito de cotizaciones (% de la remuneración imponible).
 * Fuente: Superintendencia de Pensiones y AFP Habitat, consultadas el 27-11-2026.
 */
enum class Afp(val displayName: String, val commissionPct: Double) {
    CAPITAL("Capital", 1.44),
    CUPRUM("Cuprum", 1.44),
    HABITAT("Habitat", 1.27),
    MODELO("Modelo", 0.58),
    PLANVITAL("PlanVital", 1.16),
    PROVIDA("Provida", 1.45),
    UNO("Uno", 0.46),
}

enum class HealthPlan(val label: String) { FONASA("Fonasa"), ISAPRE("Isapre") }

/** Seguro de cesantía de cargo del trabajador: 0,6 % con contrato indefinido, 0 % a plazo fijo. */
enum class ContractType(val label: String, val unemploymentPct: Double) {
    INDEFINIDO("Indefinido", 0.6),
    PLAZO_FIJO("Plazo fijo", 0.0),
}

/**
 * Valores que cambian en el tiempo.
 * Topes 2026 (desde febrero): 90 UF para AFP y salud, 135,2 UF para el seguro de cesantía.
 */
data class SalaryParams(
    val ufClp: Double,
    val utmClp: Double,
    val topeImponibleUf: Double = 90.0,
    val topeCesantiaUf: Double = 135.2,
)

data class SalaryInput(
    /** Remuneración imponible mensual (sueldo base + gratificación + bonos imponibles). */
    val bruto: Long,
    val afp: Afp = Afp.UNO,
    val health: HealthPlan = HealthPlan.FONASA,
    /** Precio del plan en UF (sólo Isapre). */
    val isaprePlanUf: Double = 0.0,
    val contract: ContractType = ContractType.INDEFINIDO,
)

data class SalaryResult(
    val bruto: Long,
    /** Parte del sueldo sobre la que se cotiza (hasta el tope). */
    val imponible: Long,
    val afp: Long,
    val health: Long,
    val unemployment: Long,
    /** Base del impuesto único (sueldo menos cotizaciones obligatorias). */
    val taxableBase: Long,
    val tax: Long,
    val liquido: Long,
    val afpRatePct: Double,
    /** Tasa marginal del tramo de impuesto (0 si está exento). */
    val taxBracketPct: Double,
    val cappedByTope: Boolean,
)

/** Sueldo líquido de un trabajador dependiente en Chile (estimación mensual). */
object SalaryCalculator {

    const val MANDATORY_AFP_PCT = 10.0
    const val LEGAL_HEALTH_PCT = 7.0

    /** Impuesto único de segunda categoría, tabla mensual en UTM (vigente en 2026). */
    private data class Bracket(val fromUtm: Double, val factor: Double, val rebateUtm: Double)

    private val BRACKETS = listOf(
        Bracket(0.0, 0.0, 0.0),
        Bracket(13.5, 0.04, 0.54),
        Bracket(30.0, 0.08, 1.74),
        Bracket(50.0, 0.135, 4.49),
        Bracket(70.0, 0.23, 11.14),
        Bracket(90.0, 0.304, 17.80),
        Bracket(120.0, 0.35, 23.32),
        Bracket(310.0, 0.40, 38.82),
    )

    fun compute(input: SalaryInput, params: SalaryParams): SalaryResult {
        val bruto = max(0L, input.bruto)
        val tope = (params.topeImponibleUf * params.ufClp).roundToLong()
        val topeCesantia = (params.topeCesantiaUf * params.ufClp).roundToLong()
        val imponible = min(bruto, tope)

        val afpRatePct = MANDATORY_AFP_PCT + input.afp.commissionPct
        val afp = (imponible * afpRatePct / 100.0).roundToLong()
        val legalHealth = (imponible * LEGAL_HEALTH_PCT / 100.0).roundToLong()
        // Con Isapre se paga el plan, pero nunca menos que el 7 % legal.
        val health = when (input.health) {
            HealthPlan.FONASA -> legalHealth
            HealthPlan.ISAPRE -> max(legalHealth, (input.isaprePlanUf * params.ufClp).roundToLong())
        }
        val unemployment = (min(bruto, topeCesantia) * input.contract.unemploymentPct / 100.0).roundToLong()

        // Para el impuesto sólo se descuenta el 7 % legal de salud (el adicional de Isapre no rebaja).
        val taxableBase = max(0L, bruto - afp - legalHealth - unemployment)
        val bracket = bracketFor(taxableBase, params.utmClp)
        val tax = max(0L, (taxableBase * bracket.factor - bracket.rebateUtm * params.utmClp).roundToLong())

        return SalaryResult(
            bruto = bruto,
            imponible = imponible,
            afp = afp,
            health = health,
            unemployment = unemployment,
            taxableBase = taxableBase,
            tax = tax,
            liquido = bruto - afp - health - unemployment - tax,
            afpRatePct = afpRatePct,
            taxBracketPct = bracket.factor * 100.0,
            cappedByTope = bruto > tope,
        )
    }

    /**
     * Bruto necesario para recibir al menos [liquido]. El líquido crece con el bruto,
     * así que basta una búsqueda binaria.
     */
    fun brutoForLiquido(liquido: Long, input: SalaryInput, params: SalaryParams): SalaryResult {
        if (liquido <= 0) return compute(input.copy(bruto = 0), params)
        var low = liquido
        var high = liquido * 3
        while (compute(input.copy(bruto = high), params).liquido < liquido) high *= 2
        while (low < high) {
            val mid = low + (high - low) / 2
            if (compute(input.copy(bruto = mid), params).liquido >= liquido) high = mid else low = mid + 1
        }
        return compute(input.copy(bruto = low), params)
    }

    private fun bracketFor(base: Long, utm: Double): Bracket =
        BRACKETS.last { base > it.fromUtm * utm || it.fromUtm == 0.0 }
}
