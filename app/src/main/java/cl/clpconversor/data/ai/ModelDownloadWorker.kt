package cl.clpconversor.data.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import cl.clpconversor.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Descarga Gemma 4 E2B (~2,6 GB) en primer plano, con notificación de progreso.
 * Se puede reanudar: si se corta, el siguiente intento continúa desde donde quedó (Range).
 */
@HiltWorker
class ModelDownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    baseClient: OkHttpClient,
) : CoroutineWorker(context, params) {

    private val client = baseClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        if (ModelFiles.isReady(context)) return@withContext Result.success()
        createChannel(context)
        runCatching { setForeground(foregroundInfo(0, null)) }

        val partial = ModelFiles.partial(context)
        try {
            var existing = if (partial.exists()) partial.length() else 0L
            val request = Request.Builder()
                .url(ModelFiles.DOWNLOAD_URL)
                .apply { if (existing > 0) header("Range", "bytes=$existing-") }
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 416) {
                    // Rango inválido: o ya estaba completo, o el archivo parcial no sirve.
                    if (existing < ModelFiles.MIN_VALID_BYTES) {
                        partial.delete()
                        return@withContext failOrRetry("Descarga reiniciada", retryable = true)
                    }
                } else {
                    if (!response.isSuccessful) {
                        return@withContext failOrRetry("El servidor respondió ${response.code}", retryable = response.code >= 500)
                    }
                    val append = response.code == 206 && existing > 0
                    if (!append) existing = 0L
                    val body = response.body ?: return@withContext failOrRetry("Respuesta vacía", retryable = true)
                    val total = body.contentLength().takeIf { it > 0 }?.let { it + existing }
                    var done = existing
                    var lastPercent = -1
                    FileOutputStream(partial, append).use { out ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                if (isStopped) return@withContext Result.failure()
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                done += read
                                val percent = ((done * 100) / (total ?: ModelFiles.EXPECTED_BYTES)).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to (total ?: ModelFiles.EXPECTED_BYTES)))
                                    runCatching { setForeground(foregroundInfo(percent, total)) }
                                }
                            }
                        }
                    }
                }
            }
            if (partial.length() < ModelFiles.MIN_VALID_BYTES) {
                partial.delete()
                return@withContext failOrRetry("El archivo descargado está incompleto", retryable = true)
            }
            val target = ModelFiles.model(context)
            target.delete()
            if (!partial.renameTo(target)) return@withContext failOrRetry("No se pudo guardar el modelo", retryable = false)
            Result.success()
        } catch (e: IOException) {
            failOrRetry(e.message ?: "Error de red", retryable = true)
        }
    }

    private fun failOrRetry(message: String, retryable: Boolean): Result =
        if (retryable && runAttemptCount < MAX_ATTEMPTS) Result.retry()
        else Result.failure(workDataOf(KEY_ERROR to message))

    private fun foregroundInfo(percent: Int, total: Long?): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clp)
            .setContentTitle("Descargando IA local (Gemma 4)")
            .setContentText(if (total == null) "Preparando…" else "$percent % de ${total / 1_000_000} MB")
            .setProgress(100, percent, total == null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Descarga de IA local", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Progreso de la descarga del modelo Gemma 4"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    companion object {
        const val UNIQUE_NAME = "download_local_model"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ERROR = "error"
        private const val CHANNEL_ID = "model_download"
        private const val NOTIFICATION_ID = 4201
        private const val BUFFER_SIZE = 256 * 1024
        private const val MAX_ATTEMPTS = 8
    }
}
