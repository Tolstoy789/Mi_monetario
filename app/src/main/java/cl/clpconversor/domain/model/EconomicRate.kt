package cl.clpconversor.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Indicadores económicos que se expresan en porcentaje (no se pueden convertir a pesos).
 * [code] es el código en mindicador.cl / findic.cl.
 */
enum class EconomicIndicator(
    val code: String,
    val displayName: String,
    val caption: String,
    val decimals: Int,
    /** true = el dato es de un mes (se muestra "octubre 2026"); false = de un día. */
    val isMonthly: Boolean,
) {
    IPC("ipc", "IPC", "Variación mensual", decimals = 1, isMonthly = true),
    TPM("tpm", "Tasa de política monetaria", "Fijada por el Banco Central", decimals = 2, isMonthly = false),
    IMACEC("imacec", "Imacec", "Variación anual", decimals = 1, isMonthly = true),
    DESEMPLEO("tasa_desempleo", "Desempleo", "Trimestre móvil", decimals = 1, isMonthly = true),
    ;

    /** Clave con la que se guarda su historial (no choca con los nombres de [Instrument]). */
    val historyKey: String get() = "RATE_$name"
}

data class EconomicRate(
    val indicator: EconomicIndicator,
    /** En porcentaje: 0.4 = 0,4 %. */
    val value: Double,
    val previous: Double?,
    val date: LocalDate,
    val updatedAt: Instant,
    val source: String,
)
