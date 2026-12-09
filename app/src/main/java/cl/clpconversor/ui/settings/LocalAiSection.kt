package cl.clpconversor.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.assistant.LocalModelRepository
import cl.clpconversor.domain.assistant.LocalModelStatus
import cl.clpconversor.ui.components.rememberNotificationPermissionRequest
import cl.clpconversor.ui.theme.ClpTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LocalAiViewModel @Inject constructor(
    private val model: LocalModelRepository,
) : ViewModel() {
    val status: StateFlow<LocalModelStatus?> =
        model.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun download() {
        _error.value = model.startDownload()
    }

    fun cancel() = model.cancelDownload()

    fun delete() {
        viewModelScope.launch { model.delete() }
    }
}

private fun gb(bytes: Long): String = ClpFormat.formatNumber(bytes / 1_000_000_000.0, 1) + " GB"

/** Contenido de la sección "IA local" de Ajustes. */
@Composable
fun LocalAiSettings(viewModel: LocalAiViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val c = ClpTheme.colors
    val requestNotifications = rememberNotificationPermissionRequest()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Gemma 4 (Google, licencia Apache 2.0) corre dentro de tu teléfono: entiende preguntas como " +
                "\"tengo 500 lucas, ¿cuántos euros son?\" sin enviar nada a internet. " +
                "Los cálculos los hace siempre la app, no la IA.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
        when (val s = status) {
            null -> Unit
            is LocalModelStatus.NotDownloaded -> {
                Text("Descarga de ${gb(s.sizeBytes)}, sólo con Wi-Fi.", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                ActionPill("Descargar IA local") {
                    viewModel.download()
                    requestNotifications()
                }
            }
            is LocalModelStatus.Downloading -> {
                val label = when {
                    s.waitingForNetwork && s.downloadedBytes == 0L -> "Esperando Wi-Fi…"
                    s.waitingForNetwork -> "En pausa, esperando Wi-Fi (${gb(s.downloadedBytes)} descargados)"
                    s.progress == null -> "Conectando…"
                    else -> "Descargando ${(s.progress * 100).toInt()} % · ${gb(s.downloadedBytes)} de ${gb(s.totalBytes ?: 0)}"
                }
                Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                if (s.progress != null) {
                    LinearProgressIndicator(
                        progress = { s.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = c.accent,
                        trackColor = c.surfaceElevated,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.surfaceElevated)
                }
                ActionPill("Cancelar", onClick = viewModel::cancel)
            }
            is LocalModelStatus.Ready -> {
                Text(
                    "Lista · ocupa ${gb(s.sizeBytes)}. Úsala desde el botón ✦ del Conversor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textPrimary,
                )
                ActionPill("Borrar del teléfono", onClick = viewModel::delete)
            }
            is LocalModelStatus.Failed -> {
                Text("La descarga falló: ${s.message}", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                ActionPill("Reintentar", onClick = viewModel::download)
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.negative) }
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    val c = ClpTheme.colors
    Row {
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
}
