package cl.clpconversor.domain.assistant

import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.repository.QuotesRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

sealed interface AssistantOutcome {
    data class Answered(val answer: AssistantAnswer) : AssistantOutcome

    /** No se entendió. [modelReady] indica si ya se intentó con Gemma. */
    data class NotUnderstood(val modelReady: Boolean) : AssistantOutcome

    /** Se entendió pero falta el valor de [instrument] (sin descargar o sin dato para esa fecha). */
    data class MissingValue(val query: ConversionQuery, val instrument: Instrument) : AssistantOutcome

    data class ModelError(val message: String) : AssistantOutcome
}

/**
 * Responde una pregunta en lenguaje natural:
 * 1) intenta con el intérprete determinista (instantáneo);
 * 2) si no entiende y la IA local está lista, Gemma traduce la pregunta a un JSON;
 * 3) el cálculo lo hace siempre [AnswerCalculator] con los valores guardados.
 */
class AskAssistantUseCase @Inject constructor(
    private val quotes: QuotesRepository,
    private val model: LocalModelRepository,
) {
    suspend operator fun invoke(text: String, today: LocalDate, onUsingModel: () -> Unit = {}): AssistantOutcome {
        var source = QuerySource.RULES
        var query = QueryParser.parse(text, today)
        if (query == null) {
            val ready = model.status.first() is LocalModelStatus.Ready
            if (!ready) return AssistantOutcome.NotUnderstood(modelReady = false)
            onUsingModel()
            val raw = try {
                model.generate(ModelPrompt.system(today), text.take(MAX_INPUT_CHARS))
            } catch (e: Exception) {
                return AssistantOutcome.ModelError(e.message ?: e.javaClass.simpleName)
            }
            query = ModelPrompt.parseResponse(raw, today) ?: return AssistantOutcome.NotUnderstood(modelReady = true)
            source = QuerySource.LOCAL_MODEL
        }
        return answer(query, source)
    }

    /** Calcula con los valores de hoy o, si la pregunta trae fecha, con los de ese día. */
    suspend fun answer(query: ConversionQuery, source: QuerySource): AssistantOutcome {
        val needed = AnswerCalculator.needed(query)
        val rates = mutableMapOf<Instrument, Double>()
        var valuesDate: LocalDate? = null
        if (query.date == null) {
            val current = quotes.observeQuotes().first().associateBy { it.instrument }
            for (instrument in needed) {
                val quote = current[instrument] ?: return AssistantOutcome.MissingValue(query, instrument)
                rates[instrument] = quote.valueClp
                valuesDate = maxOf(valuesDate ?: quote.officialDate, quote.officialDate)
            }
        } else {
            for (instrument in needed) {
                val point = quotes.valueOn(instrument, query.date) ?: return AssistantOutcome.MissingValue(query, instrument)
                rates[instrument] = point.valueClp
            }
            valuesDate = query.date
        }
        val answer = AnswerCalculator.compute(query, rates, source, valuesDate)
            ?: return AssistantOutcome.MissingValue(query, needed.first())
        return AssistantOutcome.Answered(answer)
    }

    private companion object {
        const val MAX_INPUT_CHARS = 300
    }
}
