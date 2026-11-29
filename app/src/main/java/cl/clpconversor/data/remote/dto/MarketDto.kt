package cl.clpconversor.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET https://open.er-api.com/v6/latest/USD`: unidades de cada moneda por 1 USD. */
@Serializable
data class ExchangeRatesDto(
    val result: String,
    @SerialName("base_code") val baseCode: String? = null,
    @SerialName("time_last_update_unix") val lastUpdateUnix: Long? = null,
    val rates: Map<String, Double> = emptyMap(),
)

/** `GET https://api.gold-api.com/price/{XAU|XAG}`: precio por onza troy en USD. */
@Serializable
data class MetalPriceDto(
    val symbol: String,
    val price: Double,
    val currency: String = "USD",
    val updatedAt: String? = null,
)

/** Una moneda dentro de `GET api/v3/simple/price` de CoinGecko. */
@Serializable
data class CoinPriceDto(
    val clp: Double,
    @SerialName("clp_24h_change") val clp24hChange: Double? = null,
)
