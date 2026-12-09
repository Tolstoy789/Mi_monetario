package cl.clpconversor.domain.assistant

import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Instrucciones para Gemma y lectura de su respuesta.
 *
 * El modelo sólo traduce la pregunta a un JSON con monto, origen, destino y fecha.
 * Nunca calcula: el resultado lo obtiene [AnswerCalculator] con los valores guardados.
 */
object ModelPrompt {

    const val CLP = "CLP"

    private val CATALOG: String = buildString {
        appendLine("- CLP: peso chileno (también \"lucas\" = miles de pesos, \"palos\" = millones de pesos)")
        Instrument.entries.forEach { appendLine("- ${it.name}: ${it.displayName}") }
    }

    fun system(today: LocalDate): String = """
        Eres el intérprete de un conversor de monedas chileno. Hoy es $today.
        Tu única tarea es traducir la pregunta del usuario a un objeto JSON. NO calcules ni respondas el resultado.

        Formato exacto (sin texto adicional, sin markdown):
        {"monto": número, "desde": "CÓDIGO", "hacia": "CÓDIGO", "fecha": "AAAA-MM-DD" o null}

        Códigos permitidos:
        {{CATALOGO}}

        Reglas:
        - "monto" es la cantidad que el usuario tiene, ya multiplicada (500 lucas = 500000 CLP; 2 palos = 2000000 CLP).
        - Si pregunta cuánto vale una unidad ("¿a cuánto está el dólar?"), usa monto 1, desde esa unidad y hacia CLP.
        - Si no dice la moneda de destino, usa CLP. Si el monto no tiene unidad, es CLP.
        - "oro" sin más es XAU_G (gramo). "plata" en Chile suele significar dinero (CLP), salvo "onza de plata" (XAG_OZ).
        - "fecha" sólo si pregunta por un día pasado concreto; si no, null.
        - Si la pregunta no es una conversión o usa una moneda que no está en la lista, responde {"error": "no_soportado"}.

        Ejemplos:
        Usuario: cuánto son 3 UF en dólares
        {"monto": 3, "desde": "UF", "hacia": "USD", "fecha": null}
        Usuario: tengo 500 lucas, cuántos euros me dan
        {"monto": 500000, "desde": "CLP", "hacia": "EUR", "fecha": null}
        Usuario: cuánto valía la UTM el 1 de marzo de 2026
        {"monto": 1, "desde": "UTM", "hacia": "CLP", "fecha": "2026-03-01"}
        Usuario: me pagan 1.200 dólares, cuántas UF son
        {"monto": 1200, "desde": "USD", "hacia": "UF", "fecha": null}
    """.trimIndent().replace("{{CATALOGO}}", CATALOG.trimEnd())

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Lee el JSON que devolvió el modelo. Tolera texto alrededor y bloques ```json.
     * Devuelve null si falta algo o si los códigos no existen.
     */
    fun parseResponse(raw: String, today: LocalDate): ConversionQuery? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val obj: JsonObject = runCatching { json.parseToJsonElement(raw.substring(start, end + 1)).jsonObject }
            .getOrNull() ?: return null
        if (obj.containsKey("error")) return null

        val amount = (obj["monto"] as? JsonPrimitive)?.let { p ->
            p.doubleOrNull ?: p.contentOrNull?.let { ClpFormat.parse(it) }
        } ?: 1.0
        val from = parseCode((obj["desde"] as? JsonPrimitive)?.contentOrNull) ?: return null
        val to = parseCode((obj["hacia"] as? JsonPrimitive)?.contentOrNull ?: CLP) ?: return null
        val date = (obj["fecha"] as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
            ?.takeIf { !it.isAfter(today) && it != today }

        if (from.instrument == to.instrument) return null
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) return null
        return ConversionQuery(amount, from.instrument, to.instrument, date)
    }

    /** Envoltorio para distinguir "CLP" (instrument = null) de un código inválido (null). */
    private data class Code(val instrument: Instrument?)

    private fun parseCode(code: String?): Code? {
        val c = code?.trim()?.uppercase() ?: return null
        if (c == CLP || c == "PESO" || c == "PESOS") return Code(null)
        Instrument.fromName(c)?.let { return Code(it) }
        return Instrument.entries.firstOrNull { it.code.equals(c, ignoreCase = true) }?.let { Code(it) }
    }
}
