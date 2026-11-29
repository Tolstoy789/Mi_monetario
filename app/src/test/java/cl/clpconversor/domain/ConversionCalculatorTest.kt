package cl.clpconversor.domain

import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.usecase.ConversionCalculator
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversionCalculatorTest {

    private fun quote(i: Instrument, v: Double) =
        Quote(i, v, null, LocalDate.of(2026, 11, 22), Instant.EPOCH, "test")

    private val quotes = mapOf(
        Instrument.UF to quote(Instrument.UF, 41384.81),
        Instrument.USD to quote(Instrument.USD, 1008.79),
    )

    @Test fun `de CLP a todas las unidades`() {
        val r = ConversionCalculator.convert(1_000_000.0, null, quotes)!!
        assertEquals(1_000_000.0, r.amountClp, 0.0)
        val byUnit = r.equivalences.associate { it.instrument to it.amount }
        assertEquals(24.1635, byUnit.getValue(Instrument.UF), 0.0001)
        assertEquals(991.29, byUnit.getValue(Instrument.USD), 0.01)
        assertEquals(false, byUnit.containsKey(null))      // CLP es el origen
        assertEquals(false, byUnit.containsKey(Instrument.EUR)) // sin valor conocido
    }

    @Test fun `de UF a CLP y al resto`() {
        val r = ConversionCalculator.convert(2.5, Instrument.UF, quotes)!!
        assertEquals(103462.025, r.amountClp, 0.001)
        assertEquals(null, r.equivalences.first().instrument) // CLP primero
        assertEquals(102.56, r.equivalences.first { it.instrument == Instrument.USD }.amount, 0.01)
    }

    @Test fun `sin valor de origen no convierte`() {
        assertNull(ConversionCalculator.convert(1.0, Instrument.BTC, quotes))
    }

    @Test fun `entre dos unidades distintas de CLP`() {
        val usd = ConversionCalculator.convertBetween(1.0, Instrument.UF, Instrument.USD, quotes)!!
        assertEquals(41.0242, usd, 0.0001)
        assertEquals(1008.79, ConversionCalculator.convertBetween(1.0, Instrument.USD, null, quotes)!!, 0.0)
        assertNull(ConversionCalculator.convertBetween(1.0, Instrument.USD, Instrument.BTC, quotes))
    }
}
