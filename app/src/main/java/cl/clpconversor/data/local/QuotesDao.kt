package cl.clpconversor.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface QuotesDao {

    @Query("SELECT * FROM quotes")
    fun observeQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes")
    suspend fun quotes(): List<QuoteEntity>

    @Query("SELECT MAX(updatedAtMillis) FROM quotes")
    fun observeLastSync(): Flow<Long?>

    @Query("SELECT MAX(updatedAtMillis) FROM quotes")
    suspend fun lastSync(): Long?

    // --- Historial ---

    @Query("SELECT * FROM history WHERE instrument = :instrument AND date >= :fromDate ORDER BY date ASC")
    fun observeHistory(instrument: String, fromDate: String): Flow<List<HistoryEntity>>

    /** Últimos [count] puntos (del más reciente al más antiguo). */
    @Query("SELECT * FROM history WHERE instrument = :instrument ORDER BY date DESC LIMIT :count")
    fun observeLatestHistory(instrument: String, count: Int): Flow<List<HistoryEntity>>

    /** Último valor guardado antes de [beforeDate]; sirve para calcular la variación diaria. */
    @Query("SELECT * FROM history WHERE instrument = :instrument AND date < :beforeDate ORDER BY date DESC LIMIT 1")
    suspend fun latestBefore(instrument: String, beforeDate: String): HistoryEntity?

    @Query("SELECT * FROM history WHERE instrument = :instrument AND date = :date LIMIT 1")
    suspend fun historyOn(instrument: String, date: String): HistoryEntity?

    @Query("SELECT * FROM history WHERE instrument = :instrument AND date >= :fromDate ORDER BY date ASC")
    suspend fun historySince(instrument: String, fromDate: String): List<HistoryEntity>

    @Query("SELECT MIN(date) FROM history WHERE instrument = :instrument")
    suspend fun oldestDate(instrument: String): String?

    @Upsert
    suspend fun upsertQuotes(quotes: List<QuoteEntity>)

    @Upsert
    suspend fun upsertHistory(points: List<HistoryEntity>)

    @Query("DELETE FROM history WHERE date < :beforeDate")
    suspend fun pruneHistory(beforeDate: String)

    // --- Indicadores en % ---

    @Query("SELECT * FROM rates")
    fun observeRates(): Flow<List<RateEntity>>

    @Upsert
    suspend fun upsertRates(rates: List<RateEntity>)

    // --- Valores futuros ---

    @Query("SELECT * FROM future_values WHERE instrument = :instrument AND date > :afterDate ORDER BY date ASC")
    fun observeFuture(instrument: String, afterDate: String): Flow<List<FutureValueEntity>>

    @Query("SELECT * FROM future_values WHERE instrument = :instrument AND date = :date LIMIT 1")
    suspend fun futureOn(instrument: String, date: String): FutureValueEntity?

    @Query("DELETE FROM future_values WHERE instrument = :instrument")
    suspend fun clearFuture(instrument: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuture(values: List<FutureValueEntity>)

    /** Guarda una sincronización completa de una sola vez. [future] null = no tocar los futuros. */
    @Transaction
    suspend fun saveSync(
        quotes: List<QuoteEntity>,
        history: List<HistoryEntity>,
        rates: List<RateEntity>,
        futureInstrument: String,
        future: List<FutureValueEntity>?,
        pruneBefore: String,
    ) {
        upsertQuotes(quotes)
        upsertHistory(history)
        upsertRates(rates)
        if (future != null) {
            clearFuture(futureInstrument)
            insertFuture(future)
        }
        pruneHistory(pruneBefore)
    }
}
