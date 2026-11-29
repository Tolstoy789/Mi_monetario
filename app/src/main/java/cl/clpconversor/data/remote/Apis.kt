package cl.clpconversor.data.remote

import cl.clpconversor.data.remote.dto.CoinPriceDto
import cl.clpconversor.data.remote.dto.ExchangeRatesDto
import cl.clpconversor.data.remote.dto.IndicatorSeriesDto
import cl.clpconversor.data.remote.dto.MetalPriceDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Lo implementan tanto mindicador.cl (principal) como findic.cl (respaldo). */
interface ChileIndicatorsApi {
    @GET("api/{codigo}")
    suspend fun series(@Path("codigo") codigo: String): IndicatorSeriesDto

    /** [periodo] = año ("2025") para la serie completa del año, o fecha ("10-11-2026") para un día. */
    @GET("api/{codigo}/{periodo}")
    suspend fun seriesFor(@Path("codigo") codigo: String, @Path("periodo") periodo: String): IndicatorSeriesDto
}

/** open.er-api.com, sin API key, se actualiza una vez al día. */
interface ExchangeRatesApi {
    @GET("v6/latest/{base}")
    suspend fun latest(@Path("base") base: String = "USD"): ExchangeRatesDto
}

/** gold-api.com, sin API key, precio en tiempo real. */
interface MetalsApi {
    @GET("price/{symbol}")
    suspend fun price(@Path("symbol") symbol: String): MetalPriceDto
}

/** CoinGecko, plan público sin API key. */
interface CryptoApi {
    @GET("api/v3/simple/price")
    suspend fun prices(
        @Query("ids") ids: String = "bitcoin,tether",
        @Query("vs_currencies") vsCurrencies: String = "clp",
        @Query("include_24hr_change") include24hChange: Boolean = true,
    ): Map<String, CoinPriceDto>
}
