package cl.clpconversor.domain.assistant

import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDate

/**
 * Intérprete determinista de preguntas de conversión en español de Chile.
 *
 * Resuelve al instante, sin IA y sin gastar batería, los casos comunes:
 * "3 UF en dólares", "500 lucas en euros", "¿cuánto vale el dólar?", "2 palos a UF",
 * "10 gramos de oro", "UF el 1 de marzo". Es conservador: si la pregunta es ambigua devuelve
 * null y la responde el modelo local (si está descargado).
 */
object QueryParser {

    /** Una moneda mencionada; [instrument] null = pesos chilenos. */
    private data class Mention(val instrument: Instrument?, val start: Int, val end: Int)

    private val ALIASES: Map<String, Instrument?> = buildMap {
        fun put(instrument: Instrument?, vararg names: String) = names.forEach { put(it, instrument) }
        put(null, "clp", "peso chileno", "pesos chilenos", "peso", "pesos", "luca", "lucas", "palo", "palos")
        put(Instrument.UF, "uf", "ufs", "unidad de fomento", "unidades de fomento")
        put(Instrument.UTM, "utm", "utms", "unidad tributaria mensual", "unidades tributarias mensuales")
        put(Instrument.IVP, "ivp")
        put(Instrument.USD, "usd", "us$", "dolar", "dolares", "dolar observado", "dolares americanos", "dolar americano")
        put(Instrument.EUR, "eur", "euro", "euros")
        put(Instrument.ARS, "ars", "peso argentino", "pesos argentinos")
        put(Instrument.BRL, "brl", "real brasileno", "reales brasilenos", "reales")
        put(Instrument.PEN, "pen", "sol peruano", "soles peruanos", "soles")
        put(Instrument.BOB, "bob", "boliviano", "bolivianos")
        put(Instrument.MXN, "mxn", "peso mexicano", "pesos mexicanos")
        put(Instrument.COP, "cop", "peso colombiano", "pesos colombianos")
        put(Instrument.GBP, "gbp", "libra esterlina", "libras esterlinas")
        put(Instrument.CNY, "cny", "yuan", "yuanes", "renminbi")
        put(Instrument.JPY, "jpy", "yen", "yenes")
        put(Instrument.XAU_OZ, "onza de oro", "onzas de oro", "onza troy de oro", "onzas troy de oro", "oz de oro", "xau")
        put(Instrument.XAU_G, "gramo de oro", "gramos de oro", "gr de oro", "g de oro", "oro")
        put(Instrument.XAG_OZ, "onza de plata", "onzas de plata", "xag")
        put(Instrument.COBRE_LB, "cobre", "libra de cobre", "libras de cobre", "lb de cobre")
        put(Instrument.BTC, "btc", "bitcoin", "bitcoins")
        put(Instrument.USDT, "usdt", "tether")
    }

    private val ALIAS_REGEX: Regex = ALIASES.keys
        .sortedByDescending { it.length }
        .joinToString("|") { Regex.escape(it) }
        .let { Regex("(?<![a-z0-9$])($it)(?![a-z0-9])") }

    private val WORD_NUMBERS = mapOf(
        "un" to 1.0, "una" to 1.0, "uno" to 1.0, "medio" to 0.5, "media" to 0.5,
        "dos" to 2.0, "tres" to 3.0, "cuatro" to 4.0, "cinco" to 5.0, "seis" to 6.0,
        "siete" to 7.0, "ocho" to 8.0, "nueve" to 9.0, "diez" to 10.0, "cien" to 100.0,
    )

    /** Número con o sin separadores ("1.000.000", "3,5", "1.5") o en palabras ("un", "dos"). */
    private val AMOUNT_REGEX = Regex(
        "(?<![a-z0-9.,])(\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?(?![\\d.,])|\\d+(?:[.,]\\d+)?(?![\\d.,])|(?:" +
            WORD_NUMBERS.keys.sortedByDescending { it.length }.joinToString("|") +
            ")(?![a-z0-9]))(?:\\s*(mil millones|millones|millon|mil|lucas|luca|palos|palo|k)(?![a-z]))?",
    )

    private val MONTHS = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )
    private val NUMERIC_DATE = Regex("(?<!\\d)(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})(?!\\d)")
    private val TEXT_DATE = Regex(
        "(?<!\\d)(\\d{1,2})\\s+de\\s+(${MONTHS.joinToString("|")}|setiembre)(?:\\s+(?:de|del)\\s+(\\d{4}))?",
    )
    private val YESTERDAY = Regex("(?<![a-z])ayer(?![a-z])")

    /** Texto en minúsculas, sin tildes ni signos de pregunta, con espacios simples. */
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[¿?¡!;:]"), " ")
            // Puntos y comas que no separan dígitos ("¿cuánto es?." o "3 UF, en dólares").
            .replace(Regex("[.,](?!\\d)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun parse(text: String, today: LocalDate): ConversionQuery? {
        var norm = normalize(text)
        if (norm.isEmpty()) return null

        // 1) Fecha: se reconoce y se borra para que sus números no se tomen como monto.
        var date: LocalDate? = null
        fun blank(range: IntRange) {
            norm = norm.replaceRange(range, " ".repeat(range.last - range.first + 1))
        }
        NUMERIC_DATE.find(norm)?.let { m ->
            date = safeDate(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt()) ?: return null
            blank(m.range)
        } ?: TEXT_DATE.find(norm)?.let { m ->
            val month = MONTHS.indexOf(m.groupValues[2].replace("setiembre", "septiembre")) + 1
            val day = m.groupValues[1].toInt()
            val explicitYear = m.groupValues[3].toIntOrNull()
            var d = safeDate(explicitYear ?: today.year, month, day) ?: return null
            if (explicitYear == null && d.isAfter(today)) d = d.minusYears(1)
            date = d
            blank(m.range)
        } ?: YESTERDAY.find(norm)?.let { m ->
            date = today.minusDays(1)
            blank(m.range)
        }

        // 2) Monto (el primero que aparezca) y su multiplicador.
        val amountMatch = AMOUNT_REGEX.findAll(norm).firstOrNull()
        var amount: Double? = null
        var implicitClp: Mention? = null
        var amountEnd = -1
        if (amountMatch != null) {
            val raw = amountMatch.groupValues[1]
            val base = WORD_NUMBERS[raw] ?: ClpFormat.parse(raw) ?: return null
            val suffix = amountMatch.groupValues[2]
            amount = base * when (suffix) {
                "mil", "luca", "lucas", "k" -> 1_000.0
                "millon", "millones", "palo", "palos" -> 1_000_000.0
                "mil millones" -> 1_000_000_000.0
                else -> 1.0
            }
            amountEnd = amountMatch.range.last + 1
            if (suffix in setOf("luca", "lucas", "palo", "palos")) {
                implicitClp = Mention(null, amountMatch.range.first, amountEnd)
            }
        }

        // 3) Monedas mencionadas (sin contar la que ya va pegada al monto como "lucas").
        val mentions = ALIAS_REGEX.findAll(norm)
            .filter { m -> amountMatch == null || m.range.first >= amountEnd || m.range.last < amountMatch.range.first }
            .map { Mention(ALIASES.getValue(it.groupValues[1]), it.range.first, it.range.last + 1) }
            .toList()
        val all = (listOfNotNull(implicitClp) + mentions).sortedBy { it.start }
        val distinct = all.distinctBy { it.instrument }
        if (distinct.isEmpty() || distinct.size > 2) return null

        // La unidad del monto es la que va justo después del número ("3 UF", "500 dólares").
        val attached: Mention? = implicitClp ?: if (amountEnd >= 0) {
            all.firstOrNull { it.start >= amountEnd && norm.substring(amountEnd, it.start).isBlank() }
                ?: all.firstOrNull { it.start >= amountEnd && norm.substring(amountEnd, it.start).trim() == "de" }
        } else null

        val from: Instrument?
        val to: Instrument?
        if (distinct.size == 2) {
            val source = attached ?: distinct.first()
            from = source.instrument
            to = distinct.first { it.instrument != source.instrument }.instrument
        } else {
            val only = distinct.single().instrument
            when {
                amount == null -> {                   // "¿cuánto vale el dólar?"
                    if (only == null) return null
                    from = only; to = null
                }
                attached != null -> {                 // "3 UF" → a pesos
                    if (only == null) return null
                    from = only; to = null
                }
                else -> {                             // "50.000 en dólares" → de pesos
                    if (only == null) return null
                    from = null; to = only
                }
            }
        }
        if (from == to) return null
        val value = amount ?: 1.0
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return null
        return ConversionQuery(value, from, to, date?.takeIf { it != today })
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }
}
