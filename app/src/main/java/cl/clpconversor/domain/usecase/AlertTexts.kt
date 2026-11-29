package cl.clpconversor.domain.usecase

import cl.clpconversor.core.format.ClpFormat
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import kotlin.math.abs

/** Textos de las alertas, en un solo lugar para la lista y las notificaciones. */
object AlertTexts {

    /** "Sube de $ 1.000", "Baja de $ 990", "Varía más de 3 % en el día". */
    fun rule(alert: PriceAlert): String {
        val instrument = alert.instrumentOrNull
        return when (alert.condition) {
            AlertCondition.ABOVE, AlertCondition.BELOW ->
                "${alert.condition.label} ${ClpFormat.formatClp(alert.threshold, instrument?.decimals ?: 0)}"
            AlertCondition.DAILY_CHANGE ->
                "${alert.condition.label} ${ClpFormat.formatNumber(alert.threshold, 1)} % en el día"
        }
    }

    fun title(firing: AlertFiring): String {
        val name = firing.instrument.displayName
        val alert = firing.alert
        return when (alert.condition) {
            AlertCondition.ABOVE -> "$name subió de ${ClpFormat.formatClp(alert.threshold, firing.instrument.decimals)}"
            AlertCondition.BELOW -> "$name bajó de ${ClpFormat.formatClp(alert.threshold, firing.instrument.decimals)}"
            AlertCondition.DAILY_CHANGE -> {
                val move = abs(firing.changePct ?: 0.0)
                val verb = if ((firing.changePct ?: 0.0) >= 0) "subió" else "bajó"
                "$name $verb ${ClpFormat.formatNumber(move, 1)} % hoy"
            }
        }
    }

    fun body(firing: AlertFiring): String {
        val value = ClpFormat.formatClp(firing.valueClp, firing.instrument.decimals)
        val change = firing.changePct?.let { " (${ClpFormat.formatPercent(it)} hoy)" }.orEmpty()
        return "Ahora está en $value$change."
    }

    /** Valor sugerido al crear una alerta: el actual redondeado según su tamaño. */
    fun suggestedThreshold(instrument: Instrument, current: Double, condition: AlertCondition): Double =
        when (condition) {
            AlertCondition.DAILY_CHANGE -> if (instrument.category == cl.clpconversor.domain.model.InstrumentCategory.CRIPTO) 5.0 else 1.0
            else -> {
                val step = when {
                    current >= 10_000_000 -> 100_000.0
                    current >= 100_000 -> 1_000.0
                    current >= 10_000 -> 100.0
                    current >= 100 -> 10.0
                    current >= 1 -> 1.0
                    else -> 0.01
                }
                val rounded = kotlin.math.round(current / step) * step
                if (condition == AlertCondition.ABOVE) rounded + step else rounded - step
            }
        }
}
