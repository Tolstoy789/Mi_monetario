package cl.clpconversor.domain.usecase

import kotlin.math.roundToLong

data class HonorariosResult(val bruto: Long, val retencion: Long, val liquido: Long, val rate: Double)
data class IvaResult(val neto: Long, val iva: Long, val total: Long, val rate: Double)

/**
 * Cálculos tributarios chilenos, en pesos enteros (como en el SII).
 *
 * Retención de boletas de honorarios según el calendario de la Ley 21.133:
 * 2024 13,75 %, 2025 14,5 %, 2026 15,25 %, 2027 16 %, 2028 en adelante 17 %.
 * Fuente 2026: SII, https://www.sii.cl/noticias/2025/261225noti01smn.htm
 */
object TaxCalculator {

    const val IVA_RATE = 0.19

    private val RETENTION_BY_YEAR = mapOf(
        2023 to 0.13,
        2024 to 0.1375,
        2025 to 0.145,
        2026 to 0.1525,
        2027 to 0.16,
    )

    fun retentionRate(year: Int): Double = when {
        year >= 2028 -> 0.17
        else -> RETENTION_BY_YEAR[year] ?: 0.13
    }

    /** Desde el bruto: el SII retiene el porcentaje redondeado al peso. */
    fun honorariosFromBruto(bruto: Long, rate: Double): HonorariosResult {
        val retencion = (bruto * rate).roundToLong()
        return HonorariosResult(bruto, retencion, bruto - retencion, rate)
    }

    /** Desde el líquido que se quiere recibir: bruto = líquido / (1 - tasa). */
    fun honorariosFromLiquido(liquido: Long, rate: Double): HonorariosResult {
        val bruto = (liquido / (1 - rate)).roundToLong()
        return HonorariosResult(bruto, bruto - liquido, liquido, rate)
    }

    fun ivaFromNeto(neto: Long): IvaResult {
        val iva = (neto * IVA_RATE).roundToLong()
        return IvaResult(neto, iva, neto + iva, IVA_RATE)
    }

    fun ivaFromTotal(total: Long): IvaResult {
        val neto = (total / (1 + IVA_RATE)).roundToLong()
        return IvaResult(neto, total - neto, total, IVA_RATE)
    }
}
