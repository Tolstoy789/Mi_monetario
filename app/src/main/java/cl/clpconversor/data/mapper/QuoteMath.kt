package cl.clpconversor.data.mapper

import cl.clpconversor.data.remote.dto.IndicatorSeriesDto
import java.time.LocalDate

/** Lógica pura (sin Android) para convertir respuestas de las APIs en valores CLP. */
object QuoteMath {

    const val GRAMS_PER_TROY_OUNCE = 31.1034768

    data class DatedValue(val date: LocalDate, val value: Double)

    /** Acepta "2026-11-22T03:00:00.000Z" (mindicador) y "2026-11-22" (findic). */
    fun parseIndicatorDate(fecha: String): LocalDate = LocalDate.parse(fecha.take(10))

    /**
     * Serie ordenada de la más reciente a la más antigua, sin fechas futuras ni repetidas.
     * (La UF se publica por adelantado; aquí sólo interesa hasta [today].)
     */
    fun seriesPoints(dto: IndicatorSeriesDto, today: LocalDate): List<DatedValue> =
        dto.serie
            .mapNotNull { p -> runCatching { DatedValue(parseIndicatorDate(p.fecha), p.valor) }.getOrNull() }
            .filter { !it.date.isAfter(today) && it.value > 0 }
            .sortedByDescending { it.date }
            .distinctBy { it.date }

    /** Valores de fechas posteriores a [today] (la UF del mes siguiente), de la más próxima a la más lejana. */
    fun futurePoints(dto: IndicatorSeriesDto, today: LocalDate): List<DatedValue> =
        dto.serie
            .mapNotNull { p -> runCatching { DatedValue(parseIndicatorDate(p.fecha), p.valor) }.getOrNull() }
            .filter { it.date.isAfter(today) && it.value > 0 }
            .sortedBy { it.date }
            .distinctBy { it.date }

    /**
     * Serie de un indicador en porcentaje (IPC, Imacec…): admite ceros y negativos.
     * Ordenada de la más reciente a la más antigua.
     */
    fun ratePoints(dto: IndicatorSeriesDto, today: LocalDate): List<DatedValue> =
        dto.serie
            .mapNotNull { p -> runCatching { DatedValue(parseIndicatorDate(p.fecha), p.valor) }.getOrNull() }
            .filter { !it.date.isAfter(today) && !it.value.isNaN() }
            .sortedByDescending { it.date }
            .distinctBy { it.date }

    /** Variación porcentual; null si no hay valor anterior válido. */
    fun changePct(current: Double, previous: Double?): Double? =
        previous?.takeIf { it != 0.0 }?.let { (current - it) / it * 100.0 }

    /**
     * CLP por 1 unidad de [code], a partir de tasas con base USD (open.er-api).
     * Ej.: rates[CLP]=1014, rates[BRL]=5.94 -> 1 BRL = 170,8 CLP.
     */
    fun clpPerUnit(ratesPerUsd: Map<String, Double>, code: String): Double? {
        val clp = ratesPerUsd["CLP"]?.takeIf { it > 0 } ?: return null
        val other = ratesPerUsd[code]?.takeIf { it > 0 } ?: return null
        return clp / other
    }

    fun ouncesToGrams(pricePerOunce: Double): Double = pricePerOunce / GRAMS_PER_TROY_OUNCE
}
