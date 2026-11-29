package cl.clpconversor.workers

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import cl.clpconversor.data.settings.AlertsRepository
import cl.clpconversor.di.ApplicationScope
import cl.clpconversor.domain.model.RefreshResult
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.notifications.AlertNotifier
import cl.clpconversor.widget.ClpWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Una sola puerta para sincronizar (pantalla, widget y trabajo en segundo plano):
 * descarga, redibuja el widget, revisa las alertas y completa el historial largo.
 */
@Singleton
class SyncCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: QuotesRepository,
    private val alerts: AlertsRepository,
    private val notifier: AlertNotifier,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    /** [onlyIfStale] = sólo si los datos tienen más de 15 minutos. Null si no hizo falta descargar. */
    suspend fun refresh(onlyIfStale: Boolean = false): RefreshResult? {
        val result = if (onlyIfStale) repository.refreshIfStale() else repository.refresh()
        if (result != null) afterSync(result)
        return result
    }

    private suspend fun afterSync(result: RefreshResult) {
        // Aunque falle la descarga, se redibuja el widget para que muestre el caché y su fecha.
        safely("widget") { ClpWidget().updateAll(context) }
        if (!result.isSuccess) return
        safely("alertas") {
            val quotes = repository.observeQuotes().first()
            alerts.evaluate(quotes).forEach(notifier::show)
        }
        // El historial de un año se completa aparte, sin hacer esperar a quien pidió actualizar.
        appScope.launch { safely("historial") { repository.ensureLongHistory() } }
    }

    private suspend fun safely(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SyncCoordinator", "Falló $what", e)
        }
    }
}
