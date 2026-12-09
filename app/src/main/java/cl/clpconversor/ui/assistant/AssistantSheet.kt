package cl.clpconversor.ui.assistant

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.domain.assistant.AnswerCalculator
import cl.clpconversor.domain.assistant.AssistantAnswer
import cl.clpconversor.domain.assistant.ConversionQuery
import cl.clpconversor.domain.assistant.LocalModelStatus
import cl.clpconversor.ui.components.QuickChip
import cl.clpconversor.ui.components.clpCard
import cl.clpconversor.ui.theme.AmountStyles
import cl.clpconversor.ui.theme.ClpTheme

private val EXAMPLES = listOf(
    "3 UF en dólares",
    "500 lucas en euros",
    "¿A cuánto está el dólar?",
    "2 palos a UF",
    "10 gramos de oro",
    "UF del 1 de marzo",
)

/**
 * "Pregúntale al conversor": preguntas en lenguaje natural.
 * Los números de la respuesta salen siempre del código (AnswerCalculator), nunca del modelo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSheet(
    onDismiss: () -> Unit,
    onOpenInConverter: (ConversionQuery) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: AssistantViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        keyboard?.hide()
        viewModel.submit()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.accentText, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pregúntale al conversor", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            }
            ModelStatusLine(modelStatus, onOpenSettings)

            OutlinedTextField(
                value = state.question,
                onValueChange = viewModel::onQuestionChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Ej.: ¿cuánto son 3 UF en dólares?") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                trailingIcon = {
                    IconButton(onClick = submit, enabled = state.question.isNotBlank() && state.busy == null) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Preguntar", tint = c.accentText)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    cursorColor = c.accent,
                    focusedPlaceholderColor = c.textSecondary,
                    unfocusedPlaceholderColor = c.textSecondary,
                ),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EXAMPLES) { example ->
                    QuickChip(label = example, selected = false, onClick = {
                        keyboard?.hide()
                        viewModel.askExample(example)
                    })
                }
            }

            state.busy?.let { busy ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(busy, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
            state.answer?.let { answer ->
                AnswerCard(answer, onOpenInConverter = { onOpenInConverter(answer.query) })
            }
        }
    }
}

@Composable
private fun ModelStatusLine(status: LocalModelStatus?, onOpenSettings: () -> Unit) {
    val c = ClpTheme.colors
    val (text, showLink) = when (status) {
        is LocalModelStatus.Ready -> "IA local activa: Gemma 4 entiende preguntas libres, sin internet." to false
        is LocalModelStatus.Downloading -> "Descargando la IA local… Mientras tanto entiendo preguntas simples." to false
        null -> "" to false
        else -> "Entiendo preguntas simples al instante. Para preguntas libres, activa la IA local." to true
    }
    if (text.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        if (showLink) {
            Text(
                "Activar en Ajustes",
                style = MaterialTheme.typography.labelLarge,
                color = c.accentText,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenSettings),
            )
        }
    }
}

@Composable
private fun AnswerCard(answer: AssistantAnswer, onOpenInConverter: () -> Unit) {
    val c = ClpTheme.colors
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clpCard().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "ENTENDÍ: ${AnswerCalculator.interpretation(answer.query)}".uppercase(),
            style = AmountStyles.Eyebrow,
            color = c.textSecondary,
        )
        Text("${answer.amountText} =", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        Text(answer.resultText, style = AmountStyles.HeroCompact, color = c.textPrimary)
        answer.rateText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary) }
        Text(
            buildString {
                answer.valuesDate?.let { append("Valores del ${ChileDates.formatDate(it)} · ") }
                append(answer.source.label)
            },
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Abrir en el conversor", onOpenInConverter)
            Pill("Copiar") {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Resultado", "${answer.amountText} = ${answer.resultText}"))
            }
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    val c = ClpTheme.colors
    Box(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(c.accent.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.accentText)
    }
}
