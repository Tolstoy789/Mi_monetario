package cl.clpconversor.data.repository

import android.util.Log
import cl.clpconversor.core.format.ChileDates
import cl.clpconversor.data.local.FutureValueEntity
import cl.clpconversor.data.local.HistoryEntity
import cl.clpconversor.data.local.QuoteEntity
import cl.clpconversor.data.local.QuotesDao
import cl.clpconversor.data.local.RateEntity
import cl.clpconversor.data.mapper.QuoteMath
import cl.clpconversor.data.remote.ChileIndicatorsSource
import cl.clpconversor.data.remote.CryptoApi
import cl.clpconversor.data.remote.ExchangeRatesApi
import cl.clpconversor.data.remote.MetalsApi
import cl.clpconversor.di.IoDispatcher
import cl.clpconversor.domain.model.EconomicIndicator
import cl.clpconversor.domain.model.EconomicRate
import cl.clpconversor.domain.model.HistoryPoint
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.model.RefreshResult
import cl.clpconversor.domain.model.UpcomingValue
import cl.clpconversor.domain.repository.QuotesRepository
import cl.clpconversor.domain.usecase.UfCalculator
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TreeMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class QuotesRepositoryImpl @Inject constructor(
    private val dao: QuotesDao,
    private val chile: ChileIndicatorsSource,
    private val exchangeRates: ExchangeRatesApi,
    private val metals: MetalsApi,
    private val crypto: CryptoApi,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
) : QuotesRepository {

    /** Evita dos sincronizaciones simultáneas (p. ej. Worker + pull-to-refresh). */
    private val refreshMutex = Mutex()
    private val backfillMutex = Mutex()

    @Volatile
    private var lastBackfillAttempt: LocalDate? = null

    // ------------------------------------------------------------------ Lectura

    override fun observeQuotes(): Flow<List<Quote>> =
        dao.observeQuotes().map { list -> list.mapNotNull { it.toDomain() } }

    override fun observeHistory(instrument: Instrument, days: Int): Flow<List<HistoryPoint>> {
        val from = today().minusDays(days.toLong() - 1).toString()
        return dao.observeHistory(instrument.name, from).map { list ->
            list.map { HistoryPoint(LocalDate.parse(it.date), it.valueClp) }
        }
    }

    override fun observeLastSync(): Flow<Instant?> =
        dao.observeLastSync().map { millis -> millis?.let(Instant::ofEpochMilli) }

    override fun observeRates(): Flow<List<EconomicRate>> =
        dao.observeRates().map { list -> list.mapNotNull { it.toDomain() } }

    override fun observeRateHistory(indicator: EconomicIndicator, count: Int): Flow<List<HistoryPoint>> =
        dao.observeLatestHistory(indicator.historyKey, count).map { list ->
            list.reversed().map { HistoryPoint(LocalDate.parse(it.date), it.valueClp) }
        }

    override fun observeUpcomingUf(): Flow<List<UpcomingValue>> =
        dao.observeFuture(Instrument.UF.name, today().toString()).map { list ->
            list.map { UpcomingValue(LocalDate.parse(it.date), it.valueClp, it.estimated) }
        }

    override suspend fun valueOn(instrument: Instrument, date: LocalDate): HistoryPoint? = withContext(io) {
        val key = date.toString()
        dao.historyOn(instrument.name, key)?.let { return@withContext HistoryPoint(date, it.valueClp) }
        dao.futureOn(instrument.name, key)?.let { return@withContext HistoryPoint(date, it.valueClp) }
        // La libra de cobre viene en dólares: no se puede pedir sola.
        if (instrument == Instrument.COBRE_LB) return@withContext null
        val codigo = CHILE_SERIES[instrument] ?: return@withContext null
        val sourced = attempt { chile.series(codigo, ChileDates.formatApiDate(date)) }.getOrNull()
            ?: return@withContext null
        sourced.dto.serie
            .mapNotNull { p -> runCatching { HistoryPoint(QuoteMath.parseIndicatorDate(p.fecha), p.valor) }.getOrNull() }
            .filter { it.valueClp > 0 }
            .minByOrNull { kotlin.math.abs(it.date.toEpochDay() - date.toEpochDay()) }
    }

    // ------------------------------------------------------------------ Sincronización

    override suspend fun refreshIfStale(maxAge: Duration): RefreshResult? {
        val last = dao.lastSync()?.let(Instant::ofEpochMilli)
        val isStale = last == null || Duration.between(last, clock.instant()) > maxAge
        return if (isStale) refresh() else null
    }

    override suspend fun refresh(): RefreshResult = refreshMutex.withLock {
        withContext(io) { doRefresh() }
    }

    private suspend fun doRefresh(): RefreshResult = coroutineScope {
        val now = clock.instant()
        val today = today()
        val failed = mutableListOf<String>()
        val quotes = mutableListOf<QuoteEntity>()
        val history = mutableListOf<HistoryEntity>()
        val rates = mutableListOf<RateEntity>()

        // Todas las fuentes en paralelo; cada una puede fallar sin afectar a las demás.
        val chileJobs = CHILE_SERIES.mapValues { (_, codigo) -> async { attempt { chile.series(codigo) } } }
        val rateJobs = EconomicIndicator.entries.associateWith { async { attempt { chile.series(it.code) } } }
        val ratesJob = async { attempt { exchangeRates.latest("USD") } }
        val goldJob = async { attempt { metals.price("XAU") } }
        val silverJob = async { attempt { metals.price("XAG") } }
        val cryptoJob = async { attempt { crypto.prices() } }

        // 1) Indicadores chilenos (mindicador.cl -> findic.cl).
        val chileSeries = chileJobs.mapValues { (instrument, job) ->
            job.await().onFailure { failed += "Indicadores (${instrument.code})" }.getOrNull()
        }
        val dolarSeries = chileSeries[Instrument.USD]?.let { QuoteMath.seriesPoints(it.dto, today) }.orEmpty()
        val dolarByDate = dolarSeries.associate { it.date to it.value }

        val fx = ratesJob.await().onFailure { failed += "Divisas" }.getOrNull()?.rates.orEmpty()
        // Dólar para cruzar valores en USD: el observado oficial y, si no hay, el de mercado.
        val usdClp: Double? = dolarSeries.firstOrNull()?.value ?: QuoteMath.clpPerUnit(fx, "USD")

        var ufKnown: Map<LocalDate, Double> = emptyMap()
        var ufFuture: List<QuoteMath.DatedValue>? = null
        for ((instrument, sourced) in chileSeries) {
            sourced ?: continue
            var points = QuoteMath.seriesPoints(sourced.dto, today)
            if (instrument == Instrument.COBRE_LB) {
                // La libra de cobre viene en USD: se convierte con el dólar de cada día.
                points = points.mapNotNull { p ->
                    val rate = dolarByDate[p.date] ?: usdClp ?: return@mapNotNull null
                    p.copy(value = p.value * rate)
                }
            }
            if (instrument == Instrument.UF) {
                ufKnown = points.associate { it.date to it.value }
                ufFuture = QuoteMath.futurePoints(sourced.dto, today)
            }
            val current = points.firstOrNull() ?: continue
            quotes += QuoteEntity(
                instrument = instrument.name,
                valueClp = current.value,
                changePct = QuoteMath.changePct(current.value, points.getOrNull(1)?.value),
                officialDate = current.date.toString(),
                updatedAtMillis = now.toEpochMilli(),
                source = sourced.source,
            )
            history += points.map { HistoryEntity(instrument.name, it.date.toString(), it.value) }
        }

        // 2) Indicadores en porcentaje.
        val ipcByMonth = mutableMapOf<YearMonth, Double>()
        for ((indicator, job) in rateJobs) {
            val sourced = job.await().getOrNull() ?: continue // no son críticos: no se reportan
            val points = QuoteMath.ratePoints(sourced.dto, today)
            val current = points.firstOrNull() ?: continue
            rates += RateEntity(
                code = indicator.name,
                value = current.value,
                // Datos diarios (TPM): el valor anterior es el último distinto, no el de ayer.
                previousValue = if (indicator.isMonthly) {
                    points.getOrNull(1)?.value
                } else {
                    points.drop(1).firstOrNull { it.value != current.value }?.value
                },
                officialDate = current.date.toString(),
                updatedAtMillis = now.toEpochMilli(),
                source = sourced.source,
            )
            history += points.map { HistoryEntity(indicator.historyKey, it.date.toString(), it.value) }
            if (indicator == EconomicIndicator.IPC) points.forEach { ipcByMonth[YearMonth.from(it.date)] = it.value }
        }

        // 3) UF de los próximos días: las publicadas y, más allá, las que alcanza a calcular el IPC.
        val futureEntities = ufFuture?.let { published ->
            val lastKnown = published.lastOrNull()?.date ?: today
            val known = ufKnown.toMutableMap()
            published.forEach { known[it.date] = it.value }
            val base9 = UfCalculator.periodBase(lastKnown.plusDays(1))
            if (base9 !in known) dao.historyOn(Instrument.UF.name, base9.toString())?.let { known[base9] = it.valueClp }
            val estimated = UfCalculator.estimateAfter(lastKnown, known, ipcByMonth)
            published.map { FutureValueEntity(Instrument.UF.name, it.date.toString(), it.value, estimated = false) } +
                estimated.map { FutureValueEntity(Instrument.UF.name, it.date.toString(), it.valueClp, estimated = true) }
        }

        // 4) Valores sin serie histórica en la API: se guarda un punto diario propio.
        val spot = mutableMapOf<Instrument, Pair<Double, String>>()
        for (instrument in Instrument.MARKET_CURRENCIES) {
            QuoteMath.clpPerUnit(fx, instrument.code)?.let { spot[instrument] = it to "open.er-api.com" }
        }
        if (usdClp != null) {
            goldJob.await().onFailure { failed += "Oro" }.getOrNull()?.let { gold ->
                spot[Instrument.XAU_OZ] = gold.price * usdClp to "gold-api.com"
                spot[Instrument.XAU_G] = QuoteMath.ouncesToGrams(gold.price) * usdClp to "gold-api.com"
            }
            silverJob.await().onFailure { failed += "Plata" }.getOrNull()?.let { silver ->
                spot[Instrument.XAG_OZ] = silver.price * usdClp to "gold-api.com"
            }
        } else {
            failed += "Metales (sin tipo de cambio)"
        }
        for ((instrument, pair) in spot) {
            val (value, source) = pair
            val previous = dao.latestBefore(instrument.name, today.toString())?.valueClp
            quotes += QuoteEntity(
                instrument = instrument.name,
                valueClp = value,
                changePct = QuoteMath.changePct(value, previous),
                officialDate = today.toString(),
                updatedAtMillis = now.toEpochMilli(),
                source = source,
            )
            history += HistoryEntity(instrument.name, today.toString(), value)
        }

        // 5) Cripto (CoinGecko ya entrega CLP y variación 24 h).
        val coins = cryptoJob.await().onFailure { failed += "Cripto" }.getOrNull().orEmpty()
        for ((instrument, id) in listOf(Instrument.BTC to "bitcoin", Instrument.USDT to "tether")) {
            val coin = coins[id] ?: continue
            quotes += QuoteEntity(
                instrument = instrument.name,
                valueClp = coin.clp,
                changePct = coin.clp24hChange,
                officialDate = today.toString(),
                updatedAtMillis = now.toEpochMilli(),
                source = "coingecko.com",
            )
            history += HistoryEntity(instrument.name, today.toString(), coin.clp)
        }

        if (quotes.isNotEmpty()) {
            dao.saveSync(
                quotes = quotes,
                history = history,
                rates = rates,
                futureInstrument = Instrument.UF.name,
                future = futureEntities,
                pruneBefore = today.minusDays(HISTORY_DAYS).toString(),
            )
        }
        if (failed.isNotEmpty()) Log.w(TAG, "Fuentes con error: $failed")
        RefreshResult(updatedCount = quotes.size, failedSources = failed)
    }

    // ------------------------------------------------------------------ Historial largo

    override suspend fun ensureLongHistory() {
        val today = today()
        if (lastBackfillAttempt == today) return
        backfillMutex.withLock {
            if (lastBackfillAttempt == today) return
            lastBackfillAttempt = today
            withContext(io) { backfill(today) }
        }
    }

    /** Descarga el año actual y el anterior de cada serie oficial a la que le falte historial. */
    private suspend fun backfill(today: LocalDate): Unit = coroutineScope {
        val threshold = today.minusDays(BACKFILL_MIN_DAYS).toString()
        val missing = CHILE_SERIES.keys.filter { instrument ->
            val oldest = dao.oldestDate(instrument.name)
            oldest == null || oldest > threshold
        }
        if (missing.isEmpty()) return@coroutineScope
        // El cobre necesita el dólar de cada día para pasar a pesos.
        val toFetch = if (Instrument.COBRE_LB in missing) (missing + Instrument.USD).distinct() else missing
        val years = listOf(today.year - 1, today.year).map(Int::toString)
        val jobs = toFetch.associateWith { instrument ->
            years.map { year -> async { attempt { chile.series(CHILE_SERIES.getValue(instrument), year) }.getOrNull() } }
        }
        val results = jobs.mapValues { (_, list) -> list.awaitAll().filterNotNull() }

        val oldestKept = today.minusDays(HISTORY_DAYS)
        fun pointsOf(instrument: Instrument): List<QuoteMath.DatedValue> =
            results[instrument].orEmpty()
                .flatMap { QuoteMath.seriesPoints(it.dto, today) }
                .distinctBy { it.date }
                .filter { !it.date.isBefore(oldestKept) }

        val dolar = TreeMap<LocalDate, Double>()
        pointsOf(Instrument.USD).forEach { dolar[it.date] = it.value }
        if (dolar.isEmpty()) {
            dao.historySince(Instrument.USD.name, oldestKept.toString()).forEach { dolar[LocalDate.parse(it.date)] = it.valueClp }
        }

        val history = mutableListOf<HistoryEntity>()
        for (instrument in toFetch) {
            var points = pointsOf(instrument)
            if (instrument == Instrument.COBRE_LB) {
                points = points.mapNotNull { p -> dolar.floorEntry(p.date)?.value?.let { p.copy(value = p.value * it) } }
            }
            history += points.map { HistoryEntity(instrument.name, it.date.toString(), it.value) }
        }
        if (history.isNotEmpty()) dao.upsertHistory(history)
        Log.i(TAG, "Historial completado: ${history.size} puntos")
    }

    // ------------------------------------------------------------------ Utilidades

    private fun today(): LocalDate = LocalDate.now(clock.withZone(CHILE_ZONE))

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error de red: ${e.message}")
            Result.failure(e)
        }

    private fun QuoteEntity.toDomain(): Quote? {
        val instrument = Instrument.fromName(instrument) ?: return null
        return Quote(
            instrument = instrument,
            valueClp = valueClp,
            changePct = changePct,
            officialDate = LocalDate.parse(officialDate),
            updatedAt = Instant.ofEpochMilli(updatedAtMillis),
            source = source,
        )
    }

    private fun RateEntity.toDomain(): EconomicRate? {
        val indicator = EconomicIndicator.entries.firstOrNull { it.name == code } ?: return null
        return EconomicRate(
            indicator = indicator,
            value = value,
            previous = previousValue,
            date = LocalDate.parse(officialDate),
            updatedAt = Instant.ofEpochMilli(updatedAtMillis),
            source = source,
        )
    }

    companion object {
        private const val TAG = "QuotesRepository"
        private const val HISTORY_DAYS = 400L
        /** Si el historial guardado no llega a esta antigüedad, se completa desde internet. */
        private const val BACKFILL_MIN_DAYS = 330L
        val CHILE_ZONE: ZoneId = ZoneId.of("America/Santiago")

        /** Instrumento -> código en mindicador.cl / findic.cl. */
        private val CHILE_SERIES = linkedMapOf(
            Instrument.UF to "uf",
            Instrument.UTM to "utm",
            Instrument.IVP to "ivp",
            Instrument.USD to "dolar",
            Instrument.EUR to "euro",
            Instrument.COBRE_LB to "libra_cobre",
        )
    }
}
