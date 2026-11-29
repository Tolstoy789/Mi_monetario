package cl.clpconversor.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import cl.clpconversor.MainActivity
import cl.clpconversor.R
import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.data.repository.QuotesRepositoryImpl.Companion.CHILE_ZONE
import cl.clpconversor.data.settings.SettingsRepository
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.ThemeMode
import cl.clpconversor.domain.model.WidgetSelection
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.ui.common.LaunchIntents
import cl.clpconversor.ui.theme.ClpColors
import cl.clpconversor.ui.theme.DarkClpColors
import cl.clpconversor.ui.theme.LightClpColors
import cl.clpconversor.workers.SyncScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.glance.color.ColorProvider as dayNightColor

/** Glance no admite inyección por constructor: las dependencias se obtienen con un EntryPoint. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun quotesRepository(): QuotesRepository
    fun settingsRepository(): SettingsRepository
}

/**
 * Widget de pantalla de inicio. Cada widget muestra hasta 6 valores elegidos por el usuario
 * (WidgetConfigActivity), se adapta a su tamaño y sigue el tema de la app.
 */
class ClpWidget : GlanceAppWidget() {

    // Exact: se dibuja para el tamaño real, así caben tantas filas como permite el alto.
    override val sizeMode: SizeMode = SizeMode.Exact

    // Estado propio de cada widget (su lista de instrumentos).
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val settings = entryPoint.settingsRepository()
        val quotesFlow = entryPoint.quotesRepository().observeQuotes().map { list -> list.associateBy { it.instrument } }
        // Primer dibujo con datos (sin parpadeo de "Sin datos"); luego se observan los cambios.
        val initialQuotes = quotesFlow.first()
        val initialTheme = settings.themeMode.first()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)

        provideContent {
            val quotes by quotesFlow.collectAsState(initial = initialQuotes)
            val themeMode by settings.themeMode.collectAsState(initial = initialTheme)
            val instruments = WidgetSelection.forWidget(currentState<Preferences>()[WidgetStore.INSTRUMENTS_KEY])
            WidgetContent(quotes, instruments, widgetColors(themeMode), appWidgetId)
        }
    }
}

class ClpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClpWidget()
}

/** Botón ⟳ del widget: pide una sincronización inmediata. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        SyncScheduler.syncNow(context)
    }
}

/** Nombre corto para el widget y su configuración. */
val Instrument.widgetLabel: String
    get() = when (this) {
        Instrument.USD -> "Dólar"
        Instrument.EUR -> "Euro"
        Instrument.ARS -> "Peso arg."
        Instrument.BRL -> "Real"
        Instrument.PEN -> "Sol"
        Instrument.BOB -> "Boliviano"
        Instrument.MXN -> "Peso mex."
        Instrument.COP -> "Peso col."
        Instrument.GBP -> "Libra"
        Instrument.CNY -> "Yuan"
        Instrument.JPY -> "Yen"
        Instrument.XAU_OZ -> "Oro oz"
        Instrument.XAU_G -> "Oro g"
        Instrument.XAG_OZ -> "Plata oz"
        Instrument.COBRE_LB -> "Cobre lb"
        Instrument.BTC -> "Bitcoin"
        Instrument.USDT -> "Tether"
        else -> code // UF, UTM, IVP
    }

// ------------------------------------------------------------------ Colores "Neo-Banca"

private class WidgetColors(
    val background: ColorProvider,
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider,
    val accent: ColorProvider,
    val gain: ColorProvider,
    val loss: ColorProvider,
)

/** Oscuro o claro fijo según la app; "Sistema" sigue el modo noche del teléfono. */
private fun widgetColors(mode: ThemeMode): WidgetColors {
    val day = if (mode == ThemeMode.DARK) DarkClpColors else LightClpColors
    val night = if (mode == ThemeMode.LIGHT) LightClpColors else DarkClpColors
    fun pick(color: ClpColors.() -> androidx.compose.ui.graphics.Color) =
        dayNightColor(day = day.color(), night = night.color())
    return WidgetColors(
        background = pick { if (isDark) background else surface },
        textPrimary = pick { textPrimary },
        textSecondary = pick { textSecondary },
        accent = pick { accentText },
        gain = pick { positive },
        loss = pick { negative },
    )
}

// ------------------------------------------------------------------ Acciones

private val OpenKey = ActionParameters.Key<String>(LaunchIntents.EXTRA_OPEN)
private val InstrumentKey = ActionParameters.Key<String>(LaunchIntents.EXTRA_INSTRUMENT)

/** Tocar una fila abre el conversor con ese instrumento como origen. */
private fun convertAction(instrument: Instrument): Action = actionStartActivity<MainActivity>(
    actionParametersOf(OpenKey to LaunchIntents.OPEN_CONVERT, InstrumentKey to instrument.name),
)

/** Abre la configuración de este widget (la URI distinta evita mezclar widgets). */
private fun configureAction(context: Context, appWidgetId: Int): Action = actionStartActivity(
    Intent(context, WidgetConfigActivity::class.java)
        .setData(Uri.parse("clpconversor://widget/$appWidgetId"))
        .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
)

// ------------------------------------------------------------------ Contenido

private const val ROW_HEIGHT = 26
private const val LIST_CHROME = 58 // márgenes + encabezado

@Composable
private fun WidgetContent(
    quotes: Map<Instrument, Quote>,
    instruments: List<Instrument>,
    colors: WidgetColors,
    appWidgetId: Int,
) {
    val size = LocalSize.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(colors.background)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        if (size.height < 100.dp) {
            StripLayout(quotes, instruments, colors, maxColumns = (size.width.value / 96f).toInt())
        } else {
            val rows = ((size.height.value - LIST_CHROME) / ROW_HEIGHT).toInt()
            ListLayout(quotes, instruments.take(rows.coerceAtLeast(1)), colors, appWidgetId, wide = size.width >= 200.dp)
        }
    }
}

/** 2 filas o más de alto: encabezado y una fila por instrumento. */
@Composable
private fun ListLayout(
    quotes: Map<Instrument, Quote>,
    instruments: List<Instrument>,
    colors: WidgetColors,
    appWidgetId: Int,
    wide: Boolean,
) {
    val context = LocalContext.current
    val lastUpdate = quotes.values.maxOfOrNull { it.updatedAt }
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (wide) "CLP hoy" else "CLP",
                style = TextStyle(color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight(),
                maxLines = 1,
            )
            Text(
                text = lastUpdate?.let(::formatUpdate) ?: "Sin datos",
                style = TextStyle(color = colors.textSecondary, fontSize = 11.sp),
                maxLines = 1,
            )
            Spacer(GlanceModifier.width(10.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = "Actualizar",
                colorFilter = ColorFilter.tint(colors.textSecondary),
                modifier = GlanceModifier.size(20.dp).clickable(actionRunCallback<RefreshAction>()),
            )
            if (wide) {
                Spacer(GlanceModifier.width(10.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_tune),
                    contentDescription = "Elegir valores",
                    colorFilter = ColorFilter.tint(colors.textSecondary),
                    modifier = GlanceModifier.size(20.dp).clickable(configureAction(context, appWidgetId)),
                )
            }
        }
        Spacer(GlanceModifier.height(6.dp))

        if (quotes.isEmpty()) {
            Text(
                text = "Toca ⟳ para descargar los valores.",
                style = TextStyle(color = colors.textSecondary, fontSize = 12.sp),
            )
        } else {
            // Glance admite hasta 10 hijos por contenedor: las filas van en su propia columna.
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                instruments.forEach { instrument ->
                    QuoteRow(instrument, quotes[instrument], colors, wide)
                }
            }
        }
    }
}

@Composable
private fun QuoteRow(instrument: Instrument, quote: Quote?, colors: WidgetColors, wide: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(ROW_HEIGHT.dp).clickable(convertAction(instrument)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (wide) instrument.widgetLabel else instrument.code,
            style = TextStyle(color = colors.textSecondary, fontSize = 13.sp),
            modifier = GlanceModifier.defaultWeight(),
            maxLines = 1,
        )
        Text(
            text = quote?.let { ClpFormat.formatClp(it.valueClp, instrument.decimals) } ?: "—",
            style = TextStyle(
                color = colors.textPrimary,
                fontSize = if (wide) 14.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
            ),
            maxLines = 1,
        )
        if (wide) {
            Text(
                text = quote?.changePct?.let(::formatChange) ?: "",
                style = TextStyle(color = changeColor(quote?.changePct, colors), fontSize = 11.sp, textAlign = TextAlign.End),
                modifier = GlanceModifier.width(64.dp),
                maxLines = 1,
            )
        }
    }
}

/** 1 fila de alto: los valores uno al lado del otro, sin encabezado. */
@Composable
private fun StripLayout(
    quotes: Map<Instrument, Quote>,
    instruments: List<Instrument>,
    colors: WidgetColors,
    maxColumns: Int,
) {
    Row(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (quotes.isEmpty()) {
            Text(
                text = "Toca para actualizar",
                style = TextStyle(color = colors.textSecondary, fontSize = 12.sp),
                modifier = GlanceModifier.defaultWeight().clickable(actionRunCallback<RefreshAction>()),
            )
        } else {
            instruments.take(maxColumns.coerceAtLeast(1)).forEach { instrument ->
                val quote = quotes[instrument]
                Column(
                    modifier = GlanceModifier.defaultWeight().clickable(convertAction(instrument)),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = instrument.widgetLabel,
                        style = TextStyle(color = colors.textSecondary, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    Text(
                        text = quote?.let { ClpFormat.formatClp(it.valueClp, instrument.decimals) } ?: "—",
                        style = TextStyle(color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        text = quote?.changePct?.let(::formatChange) ?: "",
                        style = TextStyle(color = changeColor(quote?.changePct, colors), fontSize = 10.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun changeColor(change: Double?, colors: WidgetColors): ColorProvider = when {
    change == null -> colors.textSecondary
    change > 0.005 -> colors.gain
    change < -0.005 -> colors.loss
    else -> colors.textSecondary
}

/** "▲ 0,25 %", "▼ 1,10 %" o "= 0,00 %". */
private fun formatChange(change: Double): String {
    val arrow = when {
        change > 0.005 -> "▲"
        change < -0.005 -> "▼"
        else -> "="
    }
    return "$arrow ${ClpFormat.formatPercent(abs(change)).removePrefix("+")}"
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateTimeFormat = DateTimeFormatter.ofPattern("dd-MM HH:mm")

private fun formatUpdate(instant: Instant): String {
    val local = instant.atZone(CHILE_ZONE)
    val isOld = Duration.between(instant, Instant.now()) > Duration.ofHours(12)
    return (if (isOld) dateTimeFormat else timeFormat).format(local)
}
