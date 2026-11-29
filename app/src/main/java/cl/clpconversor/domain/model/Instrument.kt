package cl.clpconversor.domain.model

/** Categorías en las que se agrupan los instrumentos en la UI. */
enum class InstrumentCategory(val title: String) {
    INDICADOR_CHILENO("Indicadores chilenos"),
    DIVISA("Divisas"),
    METAL("Metales y materias primas"),
    CRIPTO("Criptomonedas"),
}

/**
 * Todo lo que la app sabe convertir a CLP.
 * [decimals]: decimales al mostrar su valor en pesos.
 * [unitDecimals]: decimales al mostrar una cantidad de la unidad (ej. "UF 1,2345", "BTC 0,00012345").
 */
enum class Instrument(
    val code: String,
    val displayName: String,
    val category: InstrumentCategory,
    val decimals: Int = 2,
    val unitDecimals: Int = 2,
) {
    UF("UF", "Unidad de Fomento", InstrumentCategory.INDICADOR_CHILENO, unitDecimals = 4),
    UTM("UTM", "Unidad Tributaria Mensual", InstrumentCategory.INDICADOR_CHILENO, decimals = 0, unitDecimals = 4),
    IVP("IVP", "Índice de Valor Promedio", InstrumentCategory.INDICADOR_CHILENO, unitDecimals = 4),

    USD("USD", "Dólar observado", InstrumentCategory.DIVISA),
    EUR("EUR", "Euro", InstrumentCategory.DIVISA),
    ARS("ARS", "Peso argentino", InstrumentCategory.DIVISA, decimals = 4),
    BRL("BRL", "Real brasileño", InstrumentCategory.DIVISA),
    PEN("PEN", "Sol peruano", InstrumentCategory.DIVISA),
    BOB("BOB", "Boliviano", InstrumentCategory.DIVISA),
    MXN("MXN", "Peso mexicano", InstrumentCategory.DIVISA),
    COP("COP", "Peso colombiano", InstrumentCategory.DIVISA, decimals = 4),
    GBP("GBP", "Libra esterlina", InstrumentCategory.DIVISA),
    CNY("CNY", "Yuan chino", InstrumentCategory.DIVISA),
    JPY("JPY", "Yen japonés", InstrumentCategory.DIVISA, decimals = 4),

    XAU_OZ("XAU oz", "Oro (onza troy)", InstrumentCategory.METAL, decimals = 0, unitDecimals = 4),
    XAU_G("XAU g", "Oro (gramo)", InstrumentCategory.METAL, decimals = 0, unitDecimals = 3),
    XAG_OZ("XAG oz", "Plata (onza troy)", InstrumentCategory.METAL, decimals = 0, unitDecimals = 3),
    COBRE_LB("Cu lb", "Libra de cobre", InstrumentCategory.METAL),

    BTC("BTC", "Bitcoin", InstrumentCategory.CRIPTO, decimals = 0, unitDecimals = 8),
    USDT("USDT", "Tether", InstrumentCategory.CRIPTO),
    ;

    companion object {
        /** Divisas que se calculan cruzando las tasas de open.er-api.com (base USD). */
        val MARKET_CURRENCIES = listOf(ARS, BRL, PEN, BOB, MXN, COP, GBP, CNY, JPY)

        /** Chips por defecto del conversor. */
        val DEFAULT_FAVORITES = listOf(UF, USD, UTM, XAU_G, EUR, BTC)

        /** Valores por defecto del widget. */
        val DEFAULT_WIDGET = listOf(UF, USD, EUR, COBRE_LB)

        fun fromName(name: String?): Instrument? = name?.let { n -> entries.firstOrNull { it.name == n } }
    }
}
