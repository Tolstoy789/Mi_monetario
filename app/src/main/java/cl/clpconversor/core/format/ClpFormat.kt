package cl.clpconversor.core.format

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Formato numérico chileno estricto: punto para miles y coma para decimales.
 * Ej.: 41371.05 -> "$ 41.371,05".
 *
 * No depende de la configuración regional del teléfono: los símbolos se fijan a mano
 * para que el resultado sea igual en cualquier dispositivo.
 */
object ClpFormat {

    private val symbols: DecimalFormatSymbols =
        DecimalFormatSymbols(Locale.ROOT).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
            minusSign = '-'
        }

    /** Número con separadores chilenos. `formatNumber(1234.5, 2)` -> "1.234,50". */
    fun formatNumber(value: Double, decimals: Int = 2): String {
        require(decimals >= 0) { "decimals debe ser >= 0" }
        val pattern = if (decimals == 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        // DecimalFormat no es thread-safe: se crea uno por llamada.
        val format = DecimalFormat(pattern, symbols).apply { roundingMode = RoundingMode.HALF_UP }
        // Pasar por BigDecimal(String) evita errores de redondeo de Double (ej. 2,675 -> 2,68).
        val rounded = BigDecimal(value.toString()).setScale(decimals, RoundingMode.HALF_UP)
        val text = format.format(rounded)
        // Evita "-0" o "-0,00" cuando el valor redondeado es cero.
        return if (rounded.signum() == 0) text.removePrefix("-") else text
    }

    /** Monto en pesos. `formatClp(41371.05)` -> "$ 41.371,05"; `formatClp(-500.0, 0)` -> "-$ 500". */
    fun formatClp(value: Double, decimals: Int = 2): String {
        val body = formatNumber(abs(value), decimals)
        val isNegative = value < 0 && body.any { it in '1'..'9' }
        return (if (isNegative) "-$ " else "$ ") + body
    }

    /** Monto en otra unidad. `formatUnit(1.5, "UF", 4)` -> "UF 1,5000". */
    fun formatUnit(value: Double, unit: String, decimals: Int = 2): String =
        "$unit ${formatNumber(value, decimals)}"

    /** Variación porcentual con signo. `formatPercent(0.254)` -> "+0,25 %". */
    fun formatPercent(value: Double, decimals: Int = 2): String {
        val body = formatNumber(value, decimals)
        val sign = if (value > 0 && body.any { it in '1'..'9' }) "+" else ""
        return "$sign$body %"
    }

    /**
     * Interpreta lo que escribe el usuario. Acepta "41.371,05", "41371,05", "41371", "$ 41.371".
     * La coma siempre es decimal. Si no hay coma, un único punto seguido de exactamente
     * 3 dígitos se toma como separador de miles ("1.000" = mil); en otro caso, como decimal
     * ("1.5" = 1,5), porque algunos teclados numéricos sólo ofrecen el punto.
     * Devuelve null si el texto no es un número válido.
     */
    fun parse(input: String): Double? {
        var text = input.trim().replace("$", "").replace(" ", "").replace(" ", "")
        if (text.isEmpty()) return null
        val negative = text.startsWith("-")
        if (negative) text = text.substring(1)
        if (text.isEmpty() || !text.all { it.isDigit() || it == '.' || it == ',' }) return null

        val normalized = when {
            text.count { it == ',' } > 1 -> return null
            ',' in text -> text.replace(".", "").replace(',', '.')
            text.count { it == '.' } == 1 && text.substringAfter('.').length != 3 -> text
            else -> text.replace(".", "")
        }
        if (normalized.isEmpty() || normalized == ".") return null
        val number = normalized.toDoubleOrNull() ?: return null
        return if (negative) -number else number
    }

    /**
     * Muestra lo que se escribe en el teclado con puntos de miles, sin tocar los decimales.
     * El texto crudo usa coma decimal y no lleva puntos: "1000000,5" -> "1.000.000,5".
     */
    fun groupInput(raw: String): String {
        val intPart = raw.substringBefore(',').ifEmpty { "0" }
        val grouped = intPart.reversed().chunked(3).joinToString(".").reversed()
        return if (',' in raw) grouped + "," + raw.substringAfter(',') else grouped
    }

    /** Convierte un número en texto crudo para el teclado: 24.16357 con 4 decimales -> "24,1636". */
    fun toRawInput(value: Double, maxDecimals: Int): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val text = BigDecimal(value.toString())
            .setScale(maxDecimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        return text.replace('.', ',').removePrefix("-")
    }
}
