package cl.clpconversor.domain

import cl.clpconversor.domain.assistant.AnswerCalculator
import cl.clpconversor.domain.assistant.ConversionQuery
import cl.clpconversor.domain.assistant.QuerySource
import cl.clpconversor.domain.model.Instrument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnswerCalculatorTest {

    private val rates = mapOf(Instrument.UF to 39_643.59, Instrument.USD to 920.0)

    @Test fun ufADolares() {
        val answer = AnswerCalculator.compute(ConversionQuery(3.0, Instrument.UF, Instrument.USD), rates, QuerySource.RULES)!!
        assertEquals(129.27, answer.result, 0.01)
        assertEquals("UF 3", answer.amountText)
        assertEquals("USD 129,27", answer.resultText)
        assertEquals("1 UF = $ 39.643,59 · 1 USD = $ 920,00", answer.rateText)
    }

    @Test fun pesosSinDecimalesSiEsGrande() {
        val answer = AnswerCalculator.compute(ConversionQuery(3.0, Instrument.UF, null), rates, QuerySource.RULES)!!
        assertEquals("$ 118.931", answer.resultText)
    }

    @Test fun montoEnPesos() {
        val answer = AnswerCalculator.compute(ConversionQuery(500_000.0, null, Instrument.UF), rates, QuerySource.RULES)!!
        assertEquals("$ 500.000", answer.amountText)
        assertEquals("UF 12,6124", answer.resultText)
    }

    @Test fun faltaValor() =
        assertNull(AnswerCalculator.compute(ConversionQuery(1.0, Instrument.BTC, null), rates, QuerySource.RULES))

    @Test fun interpretacion() =
        assertEquals("UF 3 → USD", AnswerCalculator.interpretation(ConversionQuery(3.0, Instrument.UF, Instrument.USD)))
}
