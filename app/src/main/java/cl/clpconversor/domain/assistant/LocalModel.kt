package cl.clpconversor.domain.assistant

import kotlinx.coroutines.flow.Flow

/** Estado del modelo de IA local (Gemma 4) en este teléfono. */
sealed interface LocalModelStatus {
    /** No está descargado. [sizeBytes]: lo que pesa la descarga. */
    data class NotDownloaded(val sizeBytes: Long) : LocalModelStatus

    /** Descargando o esperando red. [progress] de 0 a 1, null si aún no se sabe el tamaño. */
    data class Downloading(
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long?,
        val waitingForNetwork: Boolean,
    ) : LocalModelStatus

    /** Descargado y listo para usar. */
    data class Ready(val sizeBytes: Long) : LocalModelStatus

    /** La última descarga falló. */
    data class Failed(val message: String) : LocalModelStatus
}

/**
 * IA local. La app sólo depende de esta interfaz: hoy la implementa LiteRT-LM con Gemma 4 E2B,
 * mañana podría hacerlo AICore (Gemini Nano 4) sin tocar la UI ni los casos de uso.
 */
interface LocalModelRepository {
    val status: Flow<LocalModelStatus>

    /** Encola la descarga (sólo con Wi-Fi). Devuelve un mensaje de error si no se puede empezar. */
    fun startDownload(): String?

    fun cancelDownload()

    /** Borra el modelo del teléfono y libera la memoria. */
    suspend fun delete()

    /**
     * Ejecuta el modelo con unas instrucciones de sistema y el texto del usuario.
     * La primera llamada carga el modelo en memoria (varios segundos).
     * Lanza una excepción si el modelo no está descargado o falla.
     */
    suspend fun generate(systemPrompt: String, userText: String): String
}
