package cl.clpconversor.domain.assistant

import cl.clpconversor.domain.model.Instrument
import java.time.LocalDate

/**
 * Lo que el asistente entendió de una pregunta: "3 UF en dólares" = ConversionQuery(3.0, UF, USD).
 * [from] / [to] null significan pesos chilenos. [date] null = valor de hoy.
 * Esta clase sólo describe la pregunta: el cálculo lo hace siempre el código (ver [AnswerCalculator]).
 */
data class ConversionQuery(
    val amount: Double,
    val from: Instrument?,
    val to: Instrument?,
    val date: LocalDate? = null,
)

/** Quién interpretó la pregunta. */
enum class QuerySource(val label: String) {
    RULES("Entendido al instante"),
    LOCAL_MODEL("Entendido por Gemma 4 en tu teléfono"),
}
