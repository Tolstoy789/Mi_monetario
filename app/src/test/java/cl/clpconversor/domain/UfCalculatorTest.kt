package cl.clpconversor.domain

import cl.clpconversor.domain.usecase.UfCalculator
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UfCalculatorTest {

    @Test fun `periodo de la UF va del 10 al 9`() {
        assertEquals(LocalDate.of(2026, 11, 9), UfCalculator.periodBase(LocalDate.of(2026, 12, 9)))
        assertEquals(LocalDate.of(2026, 11, 9), UfCalculator.periodBase(LocalDate.of(2026, 11, 10)))
        assertEquals(LocalDate.of(2026, 12, 9), UfCalculator.periodBase(LocalDate.of(2027, 1, 1)))
        // El periodo que parte el 9 de noviembre usa el IPC de octubre.
        assertEquals(YearMonth.of(2026, 10), UfCalculator.ipcMonthFor(LocalDate.of(2026, 11, 9)))
    }

    @Test fun `proyeccion compuesta diaria`() {
        val base9 = LocalDate.of(2026, 11, 9)
        assertEquals(39_643.59, UfCalculator.project(39_643.59, 0.4, base9, base9), 0.0)
        // Al cumplirse el mes, la UF subió exactamente el IPC.
        assertEquals(39_802.16, UfCalculator.project(39_643.59, 0.4, base9, LocalDate.of(2026, 12, 9)), 0.0)
        // Con IPC negativo la UF baja.
        assertTrue(UfCalculator.project(39_643.59, -0.2, base9, LocalDate.of(2026, 11, 25)) < 39_643.59)
    }

    @Test fun `estima hasta donde alcanza el IPC publicado`() {
        val known = mapOf(LocalDate.of(2026, 12, 9) to 40_000.0)
        val ipc = mapOf(YearMonth.of(2026, 11) to 0.3)
        val estimated = UfCalculator.estimateAfter(LocalDate.of(2026, 12, 9), known, ipc)
        assertEquals(31, estimated.size) // 10-12-2026 al 09-01-2027
        assertEquals(LocalDate.of(2026, 12, 10), estimated.first().date)
        assertEquals(LocalDate.of(2027, 1, 9), estimated.last().date)
        assertEquals(40_120.0, estimated.last().valueClp, 0.0)
        assertTrue(estimated.all { it.isEstimated })
    }

    @Test fun `reajuste por UF`() {
        assertEquals(1_100_000.0, UfCalculator.adjust(1_000_000.0, ufThen = 36_000.0, ufNow = 39_600.0), 1e-6)
    }
}
