package cl.clpconversor.domain.usecase

import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import cl.clpconversor.domain.model.Quote
import kotlin.math.abs

data class AlertFiring(
    val alert: PriceAlert,
    val instrument: Instrument,
    val valueClp: Double,
    val changePct: Double?,
)

data class AlertEvaluation(val updated: List<PriceAlert>, val firings: List<AlertFiring>) {
    val changed: Boolean get() = firings.isNotEmpty()
}

/**
 * Decide qué alertas avisar con los valores recién descargados.
 * - Sube de / Baja de: avisa una vez al cruzar el umbral y se rearma al volver al otro lado.
 * - Varía más de: avisa como máximo una vez por fecha oficial del dato.
 */
object AlertEvaluator {

    fun evaluate(alerts: List<PriceAlert>, quotes: Map<Instrument, Quote>): AlertEvaluation {
        val firings = mutableListOf<AlertFiring>()
        val updated = alerts.map { alert ->
            val instrument = alert.instrumentOrNull ?: return@map alert
            val quote = quotes[instrument] ?: return@map alert
            when (alert.condition) {
                AlertCondition.ABOVE, AlertCondition.BELOW -> {
                    val met = if (alert.condition == AlertCondition.ABOVE) {
                        quote.valueClp >= alert.threshold
                    } else {
                        quote.valueClp <= alert.threshold
                    }
                    when {
                        !met -> alert.copy(armed = true)
                        alert.armed && alert.enabled -> {
                            firings += AlertFiring(alert, instrument, quote.valueClp, quote.changePct)
                            alert.copy(armed = false)
                        }
                        else -> alert
                    }
                }
                AlertCondition.DAILY_CHANGE -> {
                    val change = quote.changePct
                    val date = quote.officialDate.toString()
                    if (alert.enabled && change != null && abs(change) >= alert.threshold && alert.lastFiredDate != date) {
                        firings += AlertFiring(alert, instrument, quote.valueClp, change)
                        alert.copy(lastFiredDate = date)
                    } else {
                        alert
                    }
                }
            }
        }
        return AlertEvaluation(updated, firings)
    }
}
