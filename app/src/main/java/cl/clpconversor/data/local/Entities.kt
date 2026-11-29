package cl.clpconversor.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Último valor conocido de cada instrumento (caché offline). */
@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey val instrument: String,
    val valueClp: Double,
    val changePct: Double?,
    /** Fecha oficial en formato ISO "AAAA-MM-DD". */
    val officialDate: String,
    val updatedAtMillis: Long,
    val source: String,
)

/** Un valor diario por instrumento, para los gráficos de 7/30 días. */
@Entity(tableName = "history", primaryKeys = ["instrument", "date"])
data class HistoryEntity(
    val instrument: String,
    /** ISO "AAAA-MM-DD": ordenar como texto equivale a ordenar por fecha. */
    val date: String,
    val valueClp: Double,
)

/** Último dato de cada indicador en porcentaje (IPC, TPM, Imacec, desempleo). */
@Entity(tableName = "rates")
data class RateEntity(
    @PrimaryKey val code: String,
    val value: Double,
    val previousValue: Double?,
    val officialDate: String,
    val updatedAtMillis: Long,
    val source: String,
)

/** Valores de días futuros (la UF se publica por adelantado). */
@Entity(tableName = "future_values", primaryKeys = ["instrument", "date"])
data class FutureValueEntity(
    val instrument: String,
    val date: String,
    val valueClp: Double,
    /** true = calculado por la app con el IPC; false = publicado por la fuente. */
    val estimated: Boolean,
)
