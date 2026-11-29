package cl.clpconversor.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import cl.clpconversor.MainActivity
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.ui.tools.Tool

/** Pantalla a la que hay que ir al abrir la app desde el widget, un acceso directo o una alerta. */
sealed interface LaunchRequest {
    data class Convert(val from: Instrument) : LaunchRequest
    data class OpenTool(val tool: Tool) : LaunchRequest
    data object OpenIndicators : LaunchRequest
}

/**
 * Extras que entiende MainActivity. Los usan el widget (parámetros de Glance),
 * los accesos directos (res/xml/shortcuts.xml), las notificaciones y el botón de la cortina.
 */
object LaunchIntents {
    const val EXTRA_OPEN = "open"
    const val EXTRA_INSTRUMENT = "instrument"
    const val EXTRA_TOOL = "tool"

    const val OPEN_CONVERT = "convert"
    const val OPEN_TOOL = "tool"
    const val OPEN_INDICATORS = "indicators"

    fun parse(intent: Intent?): LaunchRequest? {
        val extras = intent?.extras ?: return null
        return when (extras.getString(EXTRA_OPEN)) {
            OPEN_CONVERT -> Instrument.fromName(extras.getString(EXTRA_INSTRUMENT))?.let { LaunchRequest.Convert(it) }
            OPEN_TOOL -> Tool.entries.firstOrNull { it.name == extras.getString(EXTRA_TOOL) }?.let { LaunchRequest.OpenTool(it) }
            OPEN_INDICATORS -> LaunchRequest.OpenIndicators
            else -> null
        }
    }

    /** Abre el conversor con [instrument] como origen. Cada instrumento lleva su propia URI para no mezclar PendingIntents. */
    fun convert(context: Context, instrument: Instrument): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("clpconversor://convert/${instrument.name}")
            putExtra(EXTRA_OPEN, OPEN_CONVERT)
            putExtra(EXTRA_INSTRUMENT, instrument.name)
        }
}
