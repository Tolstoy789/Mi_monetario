package cl.clpconversor

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.notifications.AlertNotifier
import cl.clpconversor.workers.SyncScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltAndroidApp
class ClpConversorApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var notifier: AlertNotifier

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // WorkManager se inicializa a mano (ver AndroidManifest) para que los Workers reciban Hilt.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel()
        // La frecuencia y la red dependen de los ajustes guardados.
        startupScope.launch {
            SyncScheduler.schedulePeriodic(this@ClpConversorApp, settings.syncSettings.first())
        }
    }
}
