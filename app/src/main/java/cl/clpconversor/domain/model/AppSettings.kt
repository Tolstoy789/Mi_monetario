package cl.clpconversor.domain.model

/** Cada cuánto se actualiza en segundo plano. */
enum class SyncInterval(val hours: Long, val label: String) {
    H1(1, "1 h"),
    H3(3, "3 h"),
    H6(6, "6 h"),
    H12(12, "12 h"),
}

data class SyncSettings(
    val interval: SyncInterval = SyncInterval.H1,
    /** Sólo con Wi-Fi (red sin costo por datos). */
    val wifiOnly: Boolean = false,
)

/** Última conversión usada, para abrir la app donde la dejaste. Null = pesos chilenos. */
data class LastConversion(
    val input: String,
    val from: Instrument?,
    val to: Instrument?,
)
