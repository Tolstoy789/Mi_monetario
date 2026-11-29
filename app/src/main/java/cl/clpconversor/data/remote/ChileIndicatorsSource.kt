package cl.clpconversor.data.remote

import cl.clpconversor.data.remote.dto.IndicatorSeriesDto
import javax.inject.Inject
import javax.inject.Named
import kotlin.coroutines.cancellation.CancellationException

/**
 * Pide cada serie a mindicador.cl y, si falla (sin red, error HTTP, JSON inválido),
 * reintenta en findic.cl. Si ambas fallan, lanza la excepción de la fuente principal.
 */
class ChileIndicatorsSource @Inject constructor(
    @Named(PRIMARY) private val primary: ChileIndicatorsApi,
    @Named(FALLBACK) private val fallback: ChileIndicatorsApi,
) {
    /** [periodo]: null = último mes; "2025" = todo el año; "10-11-2026" = un día. */
    suspend fun series(codigo: String, periodo: String? = null): SourcedSeries {
        val primaryError = try {
            return SourcedSeries(primary.fetch(codigo, periodo), source = "mindicador.cl")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
        return try {
            SourcedSeries(fallback.fetch(codigo, periodo), source = "findic.cl")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            primaryError.addSuppressed(e)
            throw primaryError
        }
    }

    private suspend fun ChileIndicatorsApi.fetch(codigo: String, periodo: String?): IndicatorSeriesDto =
        if (periodo == null) series(codigo) else seriesFor(codigo, periodo)

    data class SourcedSeries(val dto: IndicatorSeriesDto, val source: String)

    companion object {
        const val PRIMARY = "mindicador"
        const val FALLBACK = "findic"
    }
}
