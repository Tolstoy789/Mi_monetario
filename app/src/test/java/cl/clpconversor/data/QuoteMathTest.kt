package cl.clpconversor.data

import cl.clpconversor.data.mapper.QuoteMath
import cl.clpconversor.data.remote.dto.CoinPriceDto
import cl.clpconversor.data.remote.dto.ExchangeRatesDto
import cl.clpconversor.data.remote.dto.IndicatorSeriesDto
import cl.clpconversor.data.remote.dto.MetalPriceDto
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Usa extractos reales de las APIs (22-11-2026). */
class QuoteMathTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
    private val today = LocalDate.of(2026, 11, 22)

    private val mindicadorUf = """
        {"version":"1.7.0","autor":"mindicador.cl","codigo":"uf","nombre":"Unidad de fomento (UF)",
         "unidad_medida":"Pesos","serie":[
          {"fecha":"2026-11-23T03:00:00.000Z","valor":41391.70},
          {"fecha":"2026-11-22T03:00:00.000Z","valor":41384.81},
          {"fecha":"2026-11-21T03:00:00.000Z","valor":41377.93},
          {"fecha":"2026-11-20T03:00:00.000Z","valor":41371.05}]}
    """.trimIndent()

    private val findicDolar = """
        {"version":"1.3.0","autor":"findic.cl","codigo":"dolar","nombre":"Dólar observado",
         "unidad_medida":"Pesos","serie":[{"fecha":"2026-11-20","valor":1008.79},{"fecha":"2026-11-19","valor":1002.07}]}
    """.trimIndent()

    @Test fun `serie de mindicador ignora fechas futuras y calcula variacion`() {
        val points = QuoteMath.seriesPoints(json.decodeFromString<IndicatorSeriesDto>(mindicadorUf), today)
        assertEquals(LocalDate.of(2026, 11, 22), points.first().date)
        assertEquals(41384.81, points.first().value, 0.0)
        val change = QuoteMath.changePct(points[0].value, points[1].value)!!
        assertEquals(0.01663, change, 0.0001)
    }

    @Test fun `serie de findic con fecha corta`() {
        val points = QuoteMath.seriesPoints(json.decodeFromString<IndicatorSeriesDto>(findicDolar), today)
        assertEquals(LocalDate.of(2026, 11, 20), points.first().date)
        assertEquals(0.6707, QuoteMath.changePct(points[0].value, points[1].value)!!, 0.0001)
    }

    @Test fun `cruce de divisas con open er-api`() {
        val dto = json.decodeFromString<ExchangeRatesDto>(
            """{"result":"success","base_code":"USD","time_last_update_unix":1795305752,
               "rates":{"USD":1,"ARS":1575.9572,"BRL":5.937879,"CLP":1014.084257,"PEN":3.441274}}""",
        )
        assertEquals(170.78, QuoteMath.clpPerUnit(dto.rates, "BRL")!!, 0.01)
        assertEquals(294.68, QuoteMath.clpPerUnit(dto.rates, "PEN")!!, 0.01)
        assertEquals(0.6435, QuoteMath.clpPerUnit(dto.rates, "ARS")!!, 0.0001)
        assertNull(QuoteMath.clpPerUnit(dto.rates, "XAU"))
    }

    @Test fun `oro por onza y por gramo`() {
        val gold = json.decodeFromString<MetalPriceDto>(
            """{"currency":"USD","currencySymbol":"$","exchangeRate":1.0,"name":"Gold","price":3539.0,
               "symbol":"XAU","updatedAt":"2026-11-22T19:51:40Z","updatedAtReadable":"a few seconds ago"}""",
        )
        assertEquals(113.78, QuoteMath.ouncesToGrams(gold.price), 0.01)
    }

    @Test fun `cripto de coingecko`() {
        val coins = json.decodeFromString<Map<String, CoinPriceDto>>(
            """{"bitcoin":{"clp":61710798,"clp_24h_change":0.2881582787791452},
               "tether":{"clp":1016.34,"clp_24h_change":-0.19944126755719274}}""",
        )
        assertEquals(61_710_798.0, coins.getValue("bitcoin").clp, 0.0)
        assertEquals(-0.1994, coins.getValue("tether").clp24hChange!!, 0.0001)
    }

    @Test fun `variacion sin valor previo`() {
        assertNull(QuoteMath.changePct(10.0, null))
        assertNull(QuoteMath.changePct(10.0, 0.0))
    }

    @Test fun `UF publicada por adelantado`() {
        val future = QuoteMath.futurePoints(json.decodeFromString<IndicatorSeriesDto>(mindicadorUf), today)
        assertEquals(1, future.size)
        assertEquals(LocalDate.of(2026, 11, 23), future.single().date)
        assertEquals(41391.70, future.single().value, 0.0)
    }

    @Test fun `indicadores en porcentaje admiten cero y negativos`() {
        val ipc = """
            {"codigo":"ipc","unidad_medida":"Porcentaje","serie":[
              {"fecha":"2026-09-01T03:00:00.000Z","valor":0.0},
              {"fecha":"2026-10-01T03:00:00.000Z","valor":0.4},
              {"fecha":"2026-08-01T04:00:00.000Z","valor":-0.2}]}
        """.trimIndent()
        val dto = json.decodeFromString<IndicatorSeriesDto>(ipc)
        val points = QuoteMath.ratePoints(dto, today)
        assertEquals(listOf(0.4, 0.0, -0.2), points.map { it.value })
        assertEquals(LocalDate.of(2026, 10, 1), points.first().date)
        // La serie de precios, en cambio, descarta ceros y negativos.
        assertEquals(1, QuoteMath.seriesPoints(dto, today).size)
    }
}
