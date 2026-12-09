package cl.clpconversor.domain

import cl.clpconversor.domain.assistant.ConversionQuery
import cl.clpconversor.domain.assistant.QueryParser
import cl.clpconversor.domain.model.Instrument
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueryParserTest {

    private val today = LocalDate.of(2026, 12, 9)
    private fun parse(text: String) = QueryParser.parse(text, today)

    @Test fun ufADolares() =
        assertEquals(ConversionQuery(3.0, Instrument.UF, Instrument.USD), parse("¿Cuánto son 3 UF en dólares?"))

    @Test fun preguntaAlReves() =
        assertEquals(ConversionQuery(3.0, Instrument.UF, Instrument.USD), parse("cuántos dólares son 3 UF"))

    @Test fun lucasAEuros() =
        assertEquals(ConversionQuery(500_000.0, null, Instrument.EUR), parse("500 lucas en euros"))

    @Test fun palosAUf() =
        assertEquals(ConversionQuery(2_000_000.0, null, Instrument.UF), parse("2 palos a UF"))

    @Test fun unaLuca() =
        assertEquals(ConversionQuery(1_000.0, null, Instrument.USD), parse("una luca en dolares"))

    @Test fun cuantoValeElDolar() =
        assertEquals(ConversionQuery(1.0, Instrument.USD, null), parse("¿A cuánto está el dólar?"))

    @Test fun gramosDeOro() =
        assertEquals(ConversionQuery(10.0, Instrument.XAU_G, null), parse("10 gramos de oro"))

    @Test fun montoSinUnidadEsPesos() =
        assertEquals(ConversionQuery(50_000.0, null, Instrument.USD), parse("50.000 en dólares"))

    @Test fun millonDePesos() =
        assertEquals(ConversionQuery(1_000_000.0, null, Instrument.UF), parse("un millón de pesos en UF"))

    @Test fun separadoresChilenos() =
        assertEquals(ConversionQuery(1_234_567.5, null, Instrument.USD), parse("1.234.567,5 pesos a dolares"))

    @Test fun decimalConComa() =
        assertEquals(ConversionQuery(3.5, Instrument.UF, null), parse("3,5 UF"))

    @Test fun pesoArgentinoNoEsChileno() =
        assertEquals(ConversionQuery(100.0, Instrument.EUR, Instrument.ARS), parse("100 euros en pesos argentinos"))

    @Test fun fechaEnTexto() =
        assertEquals(
            ConversionQuery(1.0, Instrument.UF, null, LocalDate.of(2026, 3, 1)),
            parse("UF del 1 de marzo"),
        )

    @Test fun fechaFuturaSinAnioEsDelAnioPasado() =
        assertEquals(LocalDate.of(2025, 12, 25), parse("dólar el 25 de diciembre")?.date)

    @Test fun fechaNumericaConMonto() =
        assertEquals(
            ConversionQuery(10.0, Instrument.UF, null, LocalDate.of(2026, 1, 15)),
            parse("10 UF el 15-01-2026"),
        )

    @Test fun hoyNoGuardaFecha() = assertNull(parse("UF el 9 de diciembre")?.date)

    @Test fun sinMonedaNoEntiende() = assertNull(parse("hola, ¿cómo estás?"))

    @Test fun tresMonedasEsAmbiguo() = assertNull(parse("3 UF en dólares y euros"))

    @Test fun soloPesosNoEntiende() = assertNull(parse("tengo 5000 pesos"))

    @Test fun plataEsDineroNoMetal() = assertNull(parse("cuánta plata es"))
}
