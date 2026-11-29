package cl.clpconversor.domain.model

/**
 * Qué muestra cada widget: hasta [MAX] instrumentos en el orden en que el usuario los marcó.
 * Se guarda como texto ("UF,USD,EUR") en el estado propio de cada widget.
 */
object WidgetSelection {
    const val MAX = 6

    /** Lectura literal (puede quedar vacía): la usa la pantalla de configuración. */
    fun parse(csv: String): List<Instrument> =
        csv.split(',').mapNotNull { Instrument.fromName(it.trim()) }.distinct().take(MAX)

    /** Lo que dibuja el widget: si no hay nada guardado o válido, los valores por defecto. */
    fun forWidget(csv: String?): List<Instrument> =
        csv?.let(::parse)?.takeIf { it.isNotEmpty() } ?: Instrument.DEFAULT_WIDGET

    fun encode(instruments: List<Instrument>): String =
        instruments.distinct().take(MAX).joinToString(",") { it.name }

    /** Marcar agrega al final (si queda espacio); desmarcar lo quita y los demás suben. */
    fun toggle(current: List<Instrument>, instrument: Instrument): List<Instrument> = when {
        instrument in current -> current - instrument
        current.size >= MAX -> current
        else -> current + instrument
    }
}
