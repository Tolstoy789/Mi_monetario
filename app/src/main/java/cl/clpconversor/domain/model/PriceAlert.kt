package cl.clpconversor.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AlertCondition(val label: String) {
    /** El valor sube hasta el umbral o más. */
    ABOVE("Sube de"),
    /** El valor baja hasta el umbral o menos. */
    BELOW("Baja de"),
    /** La variación del día (en %, positiva o negativa) alcanza el umbral. */
    DAILY_CHANGE("Varía más de"),
}

/**
 * Alerta de precio guardada por el usuario.
 * [instrument] se guarda como texto ([Instrument.name]) para tolerar cambios futuros del enum.
 * Las alertas de umbral se disparan una vez y se "rearman" cuando el valor vuelve al otro lado.
 */
@Serializable
data class PriceAlert(
    val id: String,
    val instrument: String,
    val condition: AlertCondition,
    /** Pesos para ABOVE/BELOW; porcentaje para DAILY_CHANGE. */
    val threshold: Double,
    val enabled: Boolean = true,
    val armed: Boolean = true,
    /** Fecha oficial (ISO) del último aviso de variación diaria, para no repetirlo el mismo día. */
    val lastFiredDate: String? = null,
    val createdAtMillis: Long = 0,
) {
    val instrumentOrNull: Instrument? get() = Instrument.fromName(instrument)
}
