package cl.clpconversor.ui.tools

/** Herramientas de la pestaña "Herramientas Chile", en el orden de los chips. */
enum class Tool(val label: String, val title: String) {
    HONORARIOS("Boleta", "Boleta de honorarios"),
    IVA("IVA", "Calculadora de IVA"),
    SUELDO("Sueldo líquido", "Sueldo líquido"),
    REAJUSTE("Reajuste UF", "Reajuste por UF"),
    UF_FUTURA("UF próxima", "UF de los próximos días"),
}
