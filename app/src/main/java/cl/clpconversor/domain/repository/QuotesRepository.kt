package cl.clpconversor.domain.repository

import cl.clpconversor.domain.model.EconomicIndicator
import cl.clpconversor.domain.model.EconomicRate
import cl.clpconversor.domain.model.HistoryPoint
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.RefreshResult
import cl.clpconversor.domain.model.UpcomingValue
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface QuotesRepository {
    /** Últimos valores guardados (funciona sin internet). */
    fun observeQuotes(): Flow<List<Quote>>

    /** Historial de los últimos [days] días, del más antiguo al más reciente. */
    fun observeHistory(instrument: Instrument, days: Int): Flow<List<HistoryPoint>>

    /** Momento de la última descarga exitosa, o null si nunca se ha sincronizado. */
    fun observeLastSync(): Flow<Instant?>

    /** IPC, TPM, Imacec y desempleo (último dato de cada uno). */
    fun observeRates(): Flow<List<EconomicRate>>

    /** Últimos [count] datos de un indicador en %, del más antiguo al más reciente. */
    fun observeRateHistory(indicator: EconomicIndicator, count: Int): Flow<List<HistoryPoint>>

    /** UF de los próximos días (publicadas por adelantado o estimadas con el IPC). */
    fun observeUpcomingUf(): Flow<List<UpcomingValue>>

    /**
     * Valor de un instrumento con serie oficial (UF, UTM, dólar, euro…) en una fecha.
     * Busca primero en el teléfono y, si no está, lo pide a internet. Null si no se pudo obtener.
     */
    suspend fun valueOn(instrument: Instrument, date: LocalDate): HistoryPoint?

    /** Completa el historial de hasta un año para los gráficos largos (una vez al día como máximo). */
    suspend fun ensureLongHistory()

    /** Descarga todo desde internet y actualiza el caché. */
    suspend fun refresh(): RefreshResult

    /** Igual que [refresh], pero sólo si los datos tienen más de [maxAge]. Devuelve null si no hizo nada. */
    suspend fun refreshIfStale(maxAge: Duration = Duration.ofMinutes(15)): RefreshResult?
}
