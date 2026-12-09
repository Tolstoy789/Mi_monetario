package cl.clpconversor.data.ai

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import cl.clpconversor.domain.assistant.LocalModelRepository
import cl.clpconversor.domain.assistant.LocalModelStatus
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Gemma 4 E2B con LiteRT-LM, dentro de la app.
 *
 * - El motor se carga la primera vez que se usa (GPU; si falla, CPU) y se libera tras
 *   [IDLE_RELEASE_MS] sin uso, para no dejar ~1 GB de memoria ocupada.
 * - Cada pregunta usa una conversación nueva: no se arrastra contexto entre preguntas.
 */
@Singleton
class LiteRtModelRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocalModelRepository {

    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var releaseJob: Job? = null

    /** Se incrementa al borrar el modelo para que el estado se recalcule. */
    private val fileVersion = MutableStateFlow(0)

    override val status: Flow<LocalModelStatus> =
        combine(workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadWorker.UNIQUE_NAME), fileVersion) { infos, _ ->
            val info = infos.firstOrNull()
            when {
                info?.state == WorkInfo.State.RUNNING || info?.state == WorkInfo.State.ENQUEUED || info?.state == WorkInfo.State.BLOCKED -> {
                    val done = info.progress.getLong(ModelDownloadWorker.KEY_DONE, 0L)
                    val total = info.progress.getLong(ModelDownloadWorker.KEY_TOTAL, 0L).takeIf { it > 0 }
                    LocalModelStatus.Downloading(
                        progress = total?.let { (done.toFloat() / it).coerceIn(0f, 1f) },
                        downloadedBytes = done,
                        totalBytes = total,
                        waitingForNetwork = info.state != WorkInfo.State.RUNNING,
                    )
                }
                ModelFiles.isReady(context) -> LocalModelStatus.Ready(ModelFiles.model(context).length())
                info?.state == WorkInfo.State.FAILED ->
                    LocalModelStatus.Failed(info.outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "La descarga falló")
                else -> LocalModelStatus.NotDownloaded(ModelFiles.EXPECTED_BYTES)
            }
        }.distinctUntilChanged()

    override fun startDownload(): String? {
        val dir = ModelFiles.dir(context)
        val partial = ModelFiles.partial(context).let { if (it.exists()) it.length() else 0L }
        if (dir.usableSpace + partial < ModelFiles.REQUIRED_FREE_BYTES) {
            val needGb = (ModelFiles.REQUIRED_FREE_BYTES - partial) / 1_000_000_000.0
            return "Necesitas al menos %.1f GB libres en el teléfono.".format(needGb).replace('.', ',')
        }
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(ModelDownloadWorker.UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
        return null
    }

    override fun cancelDownload() {
        workManager.cancelUniqueWork(ModelDownloadWorker.UNIQUE_NAME)
    }

    override suspend fun delete() {
        cancelDownload()
        mutex.withLock {
            releaseLocked()
            withContext(Dispatchers.IO) {
                ModelFiles.model(context).delete()
                ModelFiles.partial(context).delete()
                ModelFiles.cacheDir(context).deleteRecursively()
            }
        }
        workManager.pruneWork()
        fileVersion.value++
    }

    override suspend fun generate(systemPrompt: String, userText: String): String = withContext(Dispatchers.Default) {
        mutex.withLock {
            releaseJob?.cancel()
            val engine = engine ?: loadEngine().also { engine = it }
            try {
                val config = ConversationConfig(
                    systemInstruction = Contents.of(systemPrompt),
                    // Sin azar: la misma pregunta debe interpretarse siempre igual.
                    samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                )
                engine.createConversation(config).use { conversation ->
                    conversation.sendMessage(userText).toString()
                }
            } finally {
                scheduleRelease()
            }
        }
    }

    /** Intenta con GPU (mucho más rápido) y, si el teléfono no la soporta, con CPU. */
    private fun loadEngine(): Engine {
        check(ModelFiles.isReady(context)) { "La IA local no está descargada" }
        val path = ModelFiles.model(context).absolutePath
        val cache = ModelFiles.cacheDir(context).absolutePath
        val backends = listOf<() -> Backend>({ Backend.GPU() }, { Backend.CPU() })
        var lastError: Throwable? = null
        for (backend in backends) {
            val candidate = Engine(EngineConfig(modelPath = path, backend = backend(), maxNumTokens = MAX_TOKENS, cacheDir = cache))
            try {
                candidate.initialize()
                return candidate
            } catch (t: Throwable) {
                Log.w(TAG, "No se pudo iniciar LiteRT-LM con ${candidate.engineConfig.backend.name}", t)
                lastError = t
            }
        }
        throw IllegalStateException("No se pudo cargar Gemma: ${lastError?.message}", lastError)
    }

    private fun scheduleRelease() {
        releaseJob = scope.launch {
            delay(IDLE_RELEASE_MS)
            mutex.withLock { releaseLocked() }
        }
    }

    private fun releaseLocked() {
        releaseJob?.cancel()
        engine?.let { runCatching { it.close() } }
        engine = null
    }

    private companion object {
        const val TAG = "LiteRtModel"
        const val IDLE_RELEASE_MS = 2 * 60 * 1000L
        const val MAX_TOKENS = 2048
    }
}
