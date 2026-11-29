package cl.clpconversor.domain.model

import java.time.Instant
import java.time.LocalDate

/** Valor actual de un instrumento expresado en CLP por 1 unidad. */
data class Quote(
    val instrument: Instrument,
    val valueClp: Double,
    /** Variación porcentual respecto del valor anterior (día hábil previo o últimas 24 h). */
    val changePct: Double?,
    /** Fecha oficial del dato según la fuente. */
    val officialDate: LocalDate,
    /** Momento en que la app lo descargó. */
    val updatedAt: Instant,
    val source: String,
)

data class HistoryPoint(val date: LocalDate, val valueClp: Double)

/** Resultado de una sincronización. Las fuentes que fallan no borran el caché anterior. */
data class RefreshResult(
    val updatedCount: Int,
    val failedSources: List<String>,
) {
    val isSuccess: Boolean get() = updatedCount > 0
}

/**
 * Valor de un día futuro. La UF se publica por adelantado (hasta el día 9 del mes siguiente);
 * [isEstimated] = true cuando la app lo calculó con el IPC porque la fuente aún no lo trae.
 */
data class UpcomingValue(val date: LocalDate, val valueClp: Double, val isEstimated: Boolean)
