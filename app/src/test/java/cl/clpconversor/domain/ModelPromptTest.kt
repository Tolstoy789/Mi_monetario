package cl.clpconversor.domain

import cl.clpconversor.domain.assistant.ConversionQuery
import cl.clpconversor.domain.assistant.ModelPrompt
import cl.clpconversor.domain.model.Instrument
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPromptTest {

    private val today = LocalDate.of(2026, 12, 9)

    @Test fun leeJsonSimple() = assertEquals(
        ConversionQuery(3.0, Instrument.UF, Instrument.USD),
        ModelPrompt.parseResponse("""{"monto": 3, "desde": "UF", "hacia": "USD", "fecha": null}""", today),
    )

    @Test fun toleraMarkdownYTexto() = assertEquals(
        ConversionQuery(500_000.0, null, Instrument.EUR),
        ModelPrompt.parseResponse("Claro:\n```json\n{\"monto\": 500000, \"desde\": \"CLP\", \"hacia\": \"EUR\"}\n```", today),
    )

    @Test fun aceptaCodigoVisible() = assertEquals(
        ConversionQuery(2.0, Instrument.XAU_G, null),
        ModelPrompt.parseResponse("""{"monto": "2", "desde": "XAU g", "hacia": "CLP", "fecha": null}""", today),
    )

    @Test fun leeFecha() = assertEquals(
        LocalDate.of(2026, 3, 1),
        ModelPrompt.parseResponse("""{"monto": 1, "desde": "UTM", "hacia": "CLP", "fecha": "2026-03-01"}""", today)?.date,
    )

    @Test fun descartaFechaFutura() = assertNull(
        ModelPrompt.parseResponse("""{"monto": 1, "desde": "UF", "hacia": "CLP", "fecha": "2027-01-01"}""", today)?.date,
    )

    @Test fun errorDelModelo() = assertNull(ModelPrompt.parseResponse("""{"error": "no_soportado"}""", today))
    @Test fun codigoInventado() = assertNull(ModelPrompt.parseResponse("""{"monto": 1, "desde": "DOGE", "hacia": "CLP"}""", today))
    @Test fun mismaMoneda() = assertNull(ModelPrompt.parseResponse("""{"monto": 1, "desde": "UF", "hacia": "UF"}""", today))
    @Test fun sinJson() = assertNull(ModelPrompt.parseResponse("No sé", today))

    @Test fun promptIncluyeCatalogoSinSangria() {
        val prompt = ModelPrompt.system(today)
        assertTrue(prompt.contains("- XAU_G: Oro (gramo)"))
        assertTrue(prompt.contains("Hoy es 2026-12-09"))
        assertFalse(prompt.contains("{{CATALOGO}}"))
        assertFalse(prompt.lines().any { it.startsWith("        ") })
    }
}
