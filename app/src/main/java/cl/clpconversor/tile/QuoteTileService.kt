package cl.clpconversor.tile

import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import cl.clpconversor.R
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.ui.common.LaunchIntents
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TileEntryPoint {
    fun quotesRepository(): QuotesRepository
}

/**
 * Botón de la cortina de ajustes rápidos con el dólar del día (valor guardado, sin gastar datos).
 * Se lee cada vez que se abre la cortina; al tocarlo abre el conversor con dólares.
 */
class QuoteTileService : TileService() {

    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = newScope
        newScope.launch {
            val repository = EntryPointAccessors.fromApplication(applicationContext, TileEntryPoint::class.java)
                .quotesRepository()
            val quote = runCatching {
                repository.observeQuotes().first().firstOrNull { it.instrument == Instrument.USD }
            }.getOrNull()
            render(quote)
        }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        super.onStopListening()
    }

    private fun render(quote: Quote?) {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_clp)
        tile.label = quote?.let { "Dólar ${ClpFormat.formatClp(it.valueClp, 2)}" } ?: "Dólar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = quote?.let { q ->
                val change = q.changePct?.let { ClpFormat.formatPercent(it) + " · " }.orEmpty()
                change + ChileDates.formatShortDate(q.officialDate)
            } ?: "Abre la app para descargar"
        }
        tile.state = Tile.STATE_ACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = LaunchIntents.convert(this, Instrument.USD)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
