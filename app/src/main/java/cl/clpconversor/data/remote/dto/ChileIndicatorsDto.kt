package cl.clpconversor.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Respuesta de `GET api/{codigo}` en mindicador.cl y findic.cl (mismo formato).
 * La serie viene ordenada de la fecha más reciente a la más antigua (aprox. último mes).
 * `fecha` llega como "2026-11-22T03:00:00.000Z" (mindicador) o "2026-11-22" (findic).
 */
@Serializable
data class IndicatorSeriesDto(
    val codigo: String,
    val nombre: String? = null,
    @SerialName("unidad_medida") val unidadMedida: String? = null,
    val serie: List<SeriesPointDto> = emptyList(),
)

@Serializable
data class SeriesPointDto(
    val fecha: String,
    val valor: Double,
)
