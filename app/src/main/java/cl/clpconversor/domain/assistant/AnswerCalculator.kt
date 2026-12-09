package cl.clpconversor.domain.assistant

import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.floor

/** Respuesta lista para mostrar. Todos los números salen de aquí, nunca del modelo. */
data class AssistantAnswer(
    val query: ConversionQuery,
    val result: Double,
    /** "UF 3" / "$ 500.000" */
    val amountText: String,
    /** "USD 129,31"; pesos como "$ 117.240" */
    val resultText: String,
    /** "1 UF = $ 39.643,59 · 1 USD = $ 919,95" */
    val rateText: String?,
    /** Fecha de los valores usados (null = los últimos descargados). */
    val valuesDate: LocalDate?,
    val source: QuerySource,
)

object AnswerCalculator {

    /**
     * Calcula la respuesta con los valores en CLP por unidad de cada instrumento ([rates]).
     * Devuelve null si falta el valor de alguna de las dos unidades.
     */
    fun compute(
        query: ConversionQuery,
        rates: Map<Instrument, Double>,
        source: QuerySource,
        valuesDate: LocalDate? = query.date,
    ): AssistantAnswer? {
        fun perUnit(instrument: Instrument?): Double? =
            if (instrument == null) 1.0 else rates[instrument]?.takeIf { it > 0 }
        val fromRate = perUnit(query.from) ?: return null
        val toRate = perUnit(query.to) ?: return null
        val result = query.amount * fromRate / toRate

        val rateText = listOfNotNull(query.from, query.to)
            .joinToString(" · ") { "1 ${it.code} = ${ClpFormat.formatClp(rates.getValue(it), it.decimals)}" }
            .ifEmpty { null }

        return AssistantAnswer(
            query = query,
            result = result,
            amountText = formatQuantity(query.amount, query.from, input = true),
            resultText = formatQuantity(result, query.to, input = false),
            rateText = rateText,
            valuesDate = valuesDate,
            source = source,
        )
    }

    /** Instrumentos cuyo valor hace falta para responder (sin contar CLP). */
    fun needed(query: ConversionQuery): List<Instrument> = listOfNotNull(query.from, query.to)

    /**
     * Cantidad con su unidad. El monto escrito por el usuario se muestra sin decimales si es entero;
     * el resultado usa los decimales de la unidad, igual que el conversor.
     */
    fun formatQuantity(value: Double, instrument: Instrument?, input: Boolean): String {
        val isWhole = abs(value - floor(value)) < 1e-9
        return if (instrument == null) {
            val decimals = if (input) (if (isWhole) 0 else 2) else (if (abs(value) < 1000.0) 2 else 0)
            ClpFormat.formatClp(value, decimals)
        } else {
            val decimals = if (input && isWhole) 0 else instrument.unitDecimals
            ClpFormat.formatUnit(value, instrument.code, decimals)
        }
    }

    /** "UF 3 → USD" para mostrar lo que se entendió. */
    fun interpretation(query: ConversionQuery): String =
        "${formatQuantity(query.amount, query.from, input = true)} → ${query.to?.code ?: "CLP"}"
}
