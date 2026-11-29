package cl.clpconversor.domain.usecase

import cl.clpconversor.domain.model.UpcomingValue
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.pow

/**
 * Cálculos con la UF.
 * La UF cambia todos los días entre el 10 de un mes y el 9 del siguiente, siguiendo el IPC
 * del mes anterior al del inicio del periodo: UF(d) = UF(día 9) × (1 + IPC)^(t / D),
 * con t = días desde el 9 y D = días del mes del periodo.
 */
object UfCalculator {

    /** Monto en pesos de una fecha llevado a pesos de otra según la variación de la UF. */
    fun adjust(amount: Double, ufThen: Double, ufNow: Double): Double = amount * ufNow / ufThen

    /** Día 9 con que empieza el periodo de la UF que contiene [date] (exclusivo). */
    fun periodBase(date: LocalDate): LocalDate =
        if (date.dayOfMonth >= 10) date.withDayOfMonth(9) else date.minusMonths(1).withDayOfMonth(9)

    /** Mes del IPC que reajusta el periodo que comienza tras [base9]. */
    fun ipcMonthFor(base9: LocalDate): YearMonth = YearMonth.from(base9).minusMonths(1)

    /** UF de [date] a partir de la UF del día 9 y el IPC del mes que corresponde (en %). */
    fun project(uf9: Double, ipcPct: Double, base9: LocalDate, date: LocalDate): Double {
        val t = ChronoUnit.DAYS.between(base9, date).toDouble()
        val d = ChronoUnit.DAYS.between(base9, base9.plusMonths(1)).toDouble()
        val value = uf9 * (1.0 + ipcPct / 100.0).pow(t / d)
        return BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Estima las UF que la fuente todavía no entrega, desde el día siguiente a [lastKnown]
     * hasta donde alcance el IPC publicado. [knownUf] debe incluir el día 9 del periodo.
     */
    fun estimateAfter(
        lastKnown: LocalDate,
        knownUf: Map<LocalDate, Double>,
        ipcByMonth: Map<YearMonth, Double>,
        maxDays: Int = 45,
    ): List<UpcomingValue> {
        val values = knownUf.toMutableMap()
        val result = mutableListOf<UpcomingValue>()
        var date = lastKnown.plusDays(1)
        repeat(maxDays) {
            val base9 = periodBase(date)
            val uf9 = values[base9] ?: return result
            val ipc = ipcByMonth[ipcMonthFor(base9)] ?: return result
            val value = project(uf9, ipc, base9, date)
            values[date] = value
            result += UpcomingValue(date, value, isEstimated = true)
            date = date.plusDays(1)
        }
        return result
    }
}
