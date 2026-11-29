package cl.clpconversor.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.WidgetSelection

/** Lectura y escritura de la selección de cada widget (estado de Glance, uno por widget). */
internal object WidgetStore {

    val INSTRUMENTS_KEY = stringPreferencesKey("instruments")

    suspend fun load(context: Context, appWidgetId: Int): List<Instrument> {
        val glanceId = runCatching { GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId) }.getOrNull()
            ?: return Instrument.DEFAULT_WIDGET
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
        return WidgetSelection.forWidget(prefs[INSTRUMENTS_KEY])
    }

    /** Guarda y redibuja ese widget al tiro. */
    suspend fun save(context: Context, appWidgetId: Int, instruments: List<Instrument>) {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[INSTRUMENTS_KEY] = WidgetSelection.encode(instruments)
        }
        ClpWidget().update(context, glanceId)
    }
}
