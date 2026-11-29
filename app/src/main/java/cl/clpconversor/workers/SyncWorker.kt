package cl.clpconversor.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Descarga los valores en segundo plano (widget, alertas y botón de la cortina incluidos). */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val coordinator: SyncCoordinator,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val result = coordinator.refresh() ?: return Result.success()
        return when {
            result.isSuccess -> Result.success()
            runAttemptCount < MAX_RETRIES -> Result.retry()
            else -> Result.failure()
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
