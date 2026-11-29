package cl.clpconversor.domain.usecase

import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.Quote

/** Una equivalencia. [instrument] null significa pesos chilenos (CLP). */
data class Equivalence(val instrument: Instrument?, val amount: Double)

data class ConversionResult(
    /** El monto de entrada expresado en CLP. */
    val amountClp: Double,
    /** Equivalencias en todas las demás unidades con valor conocido (CLP primero si no es el origen). */
    val equivalences: List<Equivalence>,
)

/** Conversión bidireccional entre CLP y cualquier unidad (null = CLP). */
object ConversionCalculator {

    private fun clpPerUnit(instrument: Instrument?, quotes: Map<Instrument, Quote>): Double? =
        if (instrument == null) 1.0 else quotes[instrument]?.valueClp?.takeIf { it > 0 }

    /** Convierte [amount] de [from] a [to]. Null si falta alguno de los dos valores. */
    fun convertBetween(amount: Double, from: Instrument?, to: Instrument?, quotes: Map<Instrument, Quote>): Double? {
        val fromClp = clpPerUnit(from, quotes) ?: return null
        val toClp = clpPerUnit(to, quotes) ?: return null
        return amount * fromClp / toClp
    }

    /** Devuelve null si falta el valor de la unidad de origen. */
    fun convert(amount: Double, from: Instrument?, quotes: Map<Instrument, Quote>): ConversionResult? {
        val amountClp = amount * (clpPerUnit(from, quotes) ?: return null)
        val targets: List<Instrument?> = listOf<Instrument?>(null) + Instrument.entries
        val equivalences = targets
            .filter { it != from }
            .mapNotNull { target ->
                val perUnit = clpPerUnit(target, quotes) ?: return@mapNotNull null
                Equivalence(target, amountClp / perUnit)
            }
        return ConversionResult(amountClp, equivalences)
    }
}
