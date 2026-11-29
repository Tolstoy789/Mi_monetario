package cl.clpconversor.core.format

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fechas al estilo chileno, siempre en hora de Santiago. */
object ChileDates {
    val ZONE: ZoneId = ZoneId.of("America/Santiago")
    private val SPANISH = Locale.forLanguageTag("es-CL")
    private val date = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val dateTime = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")
    private val shortDateTime = DateTimeFormatter.ofPattern("dd-MM HH:mm")
    private val shortDate = DateTimeFormatter.ofPattern("dd-MM")
    private val weekdayDate = DateTimeFormatter.ofPattern("EEEE dd-MM-yyyy", SPANISH)
    private val weekdayShort = DateTimeFormatter.ofPattern("EEE dd-MM", SPANISH)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", SPANISH)
    private val apiDate = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    fun formatDate(value: LocalDate): String = date.format(value)
    fun formatShortDate(value: LocalDate): String = shortDate.format(value)
    fun formatDateTime(value: Instant): String = dateTime.format(value.atZone(ZONE))
    fun formatShortDateTime(value: Instant): String = shortDateTime.format(value.atZone(ZONE))

    /** "Domingo 22-11-2026" */
    fun formatWeekdayDate(value: LocalDate): String =
        weekdayDate.format(value).replaceFirstChar { it.titlecase(SPANISH) }

    /** "Lun 10-11" (para el tooltip del gráfico). */
    fun formatWeekdayShort(value: LocalDate): String =
        weekdayShort.format(value).replace(".", "").replaceFirstChar { it.titlecase(SPANISH) }

    /** "octubre 2026" (para datos mensuales como el IPC). */
    fun formatMonthYear(value: LocalDate): String = monthYear.format(value).lowercase(SPANISH)

    /** Formato de fecha que usan mindicador.cl y findic.cl en sus URLs: "10-11-2026". */
    fun formatApiDate(value: LocalDate): String = apiDate.format(value)

    fun today(): LocalDate = LocalDate.now(ZONE)

    /** "recién", "hace 2 min", "hace 3 h", "el 20-11". */
    fun relative(then: Instant, now: Instant): String {
        val minutes = Duration.between(then, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 1 -> "recién"
            minutes < 60 -> "hace $minutes min"
            minutes < 24 * 60 -> "hace ${minutes / 60} h"
            else -> "el " + shortDate.format(then.atZone(ZONE))
        }
    }

    /** Saludo según la hora en Chile. */
    fun greeting(now: Instant): String = when (now.atZone(ZONE).hour) {
        in 5..11 -> "Buenos días"
        in 12..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }
}
