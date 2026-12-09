package cl.clpconversor.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.domain.assistant.AskAssistantUseCase
import cl.clpconversor.domain.assistant.AssistantAnswer
import cl.clpconversor.domain.assistant.AssistantOutcome
import cl.clpconversor.domain.assistant.LocalModelRepository
import cl.clpconversor.domain.assistant.LocalModelStatus
import cl.clpconversor.domain.model.Instrument
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    val question: String = "",
    /** Texto de espera ("Pensando con Gemma…"); null = sin trabajo en curso. */
    val busy: String? = null,
    val answer: AssistantAnswer? = null,
    val message: String? = null,
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val ask: AskAssistantUseCase,
    model: LocalModelRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    val modelStatus: StateFlow<LocalModelStatus?> =
        model.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var job: Job? = null

    fun onQuestionChange(text: String) = _state.update { it.copy(question = text.take(300)) }

    fun askExample(text: String) {
        onQuestionChange(text)
        submit()
    }

    fun submit() {
        val text = _state.value.question.trim()
        if (text.isEmpty()) return
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(busy = "Calculando…", answer = null, message = null) }
            val today = LocalDate.now(ChileDates.ZONE)
            val outcome = ask(text, today) {
                _state.update { it.copy(busy = "Gemma está interpretando tu pregunta…") }
            }
            _state.update { current ->
                when (outcome) {
                    is AssistantOutcome.Answered -> current.copy(busy = null, answer = outcome.answer)
                    is AssistantOutcome.NotUnderstood -> current.copy(
                        busy = null,
                        message = if (outcome.modelReady) {
                            "No pude entender la pregunta. Prueba con algo como \"3 UF en dólares\"."
                        } else {
                            "No entendí la pregunta. Prueba con \"3 UF en dólares\" o \"500 lucas en euros\". " +
                                "Para preguntas más libres, activa la IA local en Ajustes."
                        },
                    )
                    is AssistantOutcome.MissingValue -> current.copy(
                        busy = null,
                        message = missingText(outcome.instrument, outcome.query.date),
                    )
                    is AssistantOutcome.ModelError -> current.copy(
                        busy = null,
                        message = "La IA local tuvo un problema: ${outcome.message}",
                    )
                }
            }
        }
    }

    private fun missingText(instrument: Instrument, date: LocalDate?): String =
        if (date == null) {
            "Todavía no tengo el valor de ${instrument.displayName}. Actualiza los valores e intenta de nuevo."
        } else {
            "No encontré el valor de ${instrument.displayName} para el ${ChileDates.formatDate(date)}. " +
                "Sólo hay historial de indicadores oficiales (UF, UTM, dólar, euro…)."
        }
}
