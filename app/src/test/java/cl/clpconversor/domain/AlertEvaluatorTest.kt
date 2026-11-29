package cl.clpconversor.domain

import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.usecase.AlertEvaluator
import cl.clpconversor.domain.usecase.AlertFiring
import cl.clpconversor.domain.usecase.AlertTexts
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    private val day1 = LocalDate.of(2026, 11, 26)
    private val day2 = LocalDate.of(2026, 11, 27)

    private fun quote(value: Double, change: Double? = null, date: LocalDate = day1, instrument: Instrument = Instrument.USD) =
        Quote(instrument, value, change, date, Instant.EPOCH, "prueba")

    /** Evalúa una alerta con un valor y devuelve la alerta actualizada y si avisó. */
    private fun step(alert: PriceAlert, quote: Quote): Pair<PriceAlert, Boolean> {
        val result = AlertEvaluator.evaluate(listOf(alert), mapOf(quote.instrument to quote))
        return result.updated.single() to result.firings.isNotEmpty()
    }

    @Test fun `sube de avisa una vez y se rearma al bajar`() {
        var alert = PriceAlert("a", "USD", AlertCondition.ABOVE, 1_000.0)
        var fired: Boolean

        step(alert, quote(990.0)).let { (a, f) -> alert = a; fired = f }
        assertFalse(fired)

        step(alert, quote(1_005.0)).let { (a, f) -> alert = a; fired = f }
        assertTrue(fired)
        assertFalse(alert.armed)

        step(alert, quote(1_010.0)).let { (a, f) -> alert = a; fired = f }
        assertFalse(fired) // sigue arriba: no repite

        step(alert, quote(995.0)).let { (a, f) -> alert = a; fired = f }
        assertFalse(fired)
        assertTrue(alert.armed)

        step(alert, quote(1_001.0)).let { (_, f) -> fired = f }
        assertTrue(fired)
    }

    @Test fun `baja de usa el umbral inclusive`() {
        val alert = PriceAlert("b", "USD", AlertCondition.BELOW, 950.0)
        assertTrue(step(alert, quote(950.0)).second)
        assertFalse(step(alert, quote(950.01)).second)
    }

    @Test fun `variacion diaria avisa una vez por fecha`() {
        var alert = PriceAlert("c", "USD", AlertCondition.DAILY_CHANGE, 1.0)
        val (afterFirst, firstFired) = step(alert, quote(960.0, change = 1.2, date = day1))
        assertTrue(firstFired)
        assertEquals(day1.toString(), afterFirst.lastFiredDate)
        alert = afterFirst

        assertFalse(step(alert, quote(961.0, change = 1.3, date = day1)).second)
        assertTrue(step(alert, quote(940.0, change = -1.5, date = day2)).second)
        assertFalse(step(alert, quote(941.0, change = 0.4, date = day2)).second)
    }

    @Test fun `alerta pausada no avisa y queda armada`() {
        val alert = PriceAlert("d", "USD", AlertCondition.ABOVE, 1_000.0, enabled = false)
        val (updated, fired) = step(alert, quote(1_050.0))
        assertFalse(fired)
        assertTrue(updated.armed)
        assertTrue(step(updated.copy(enabled = true), quote(1_050.0)).second)
    }

    @Test fun `instrumento desconocido se ignora`() {
        val alert = PriceAlert("e", "XYZ", AlertCondition.ABOVE, 1.0)
        val result = AlertEvaluator.evaluate(listOf(alert), mapOf(Instrument.USD to quote(1_000.0)))
        assertEquals(alert, result.updated.single())
        assertTrue(result.firings.isEmpty())
    }

    @Test fun `textos de la alerta`() {
        val above = PriceAlert("f", "USD", AlertCondition.ABOVE, 1_000.0)
        assertEquals("Sube de $ 1.000,00", AlertTexts.rule(above))
        assertEquals("Varía más de 2,5 % en el día", AlertTexts.rule(above.copy(condition = AlertCondition.DAILY_CHANGE, threshold = 2.5)))

        val below = AlertFiring(above.copy(condition = AlertCondition.BELOW, threshold = 950.0), Instrument.USD, 948.32, -0.41)
        assertEquals("Dólar observado bajó de $ 950,00", AlertTexts.title(below))
        assertEquals("Ahora está en $ 948,32 (-0,41 % hoy).", AlertTexts.body(below))

        val daily = AlertFiring(above.copy(condition = AlertCondition.DAILY_CHANGE, threshold = 1.0), Instrument.USD, 960.0, 1.25)
        assertEquals("Dólar observado subió 1,3 % hoy", AlertTexts.title(daily))
    }

    @Test fun `umbral sugerido redondeado`() {
        assertEquals(960.0, AlertTexts.suggestedThreshold(Instrument.USD, 948.32, AlertCondition.ABOVE), 1e-9)
        assertEquals(940.0, AlertTexts.suggestedThreshold(Instrument.USD, 948.32, AlertCondition.BELOW), 1e-9)
        assertEquals(39_700.0, AlertTexts.suggestedThreshold(Instrument.UF, 39_643.59, AlertCondition.ABOVE), 1e-9)
        assertEquals(5.0, AlertTexts.suggestedThreshold(Instrument.BTC, 85_000_000.0, AlertCondition.DAILY_CHANGE), 1e-9)
    }
}
