package cl.clpconversor.core.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClpFormatTest {

    @Test fun `monto con miles y decimales`() =
        assertEquals("$ 41.371,05", ClpFormat.formatClp(41371.05))

    @Test fun `monto sin decimales`() =
        assertEquals("$ 1.234.567", ClpFormat.formatClp(1_234_567.4, decimals = 0))

    @Test fun `redondeo hacia arriba en la mitad`() {
        assertEquals("2,68", ClpFormat.formatNumber(2.675, 2))
        assertEquals("$ 1.001", ClpFormat.formatClp(1000.5, 0))
    }

    @Test fun `montos negativos y cero`() {
        assertEquals("-$ 500", ClpFormat.formatClp(-500.0, 0))
        assertEquals("$ 0", ClpFormat.formatClp(-0.2, 0))
        assertEquals("0,00", ClpFormat.formatNumber(-0.001, 2))
    }

    @Test fun `unidades y porcentajes`() {
        assertEquals("UF 1,5000", ClpFormat.formatUnit(1.5, "UF", 4))
        assertEquals("+0,25 %", ClpFormat.formatPercent(0.254))
        assertEquals("-1,30 %", ClpFormat.formatPercent(-1.3))
        assertEquals("0,00 %", ClpFormat.formatPercent(0.0))
    }

    @Test fun `parse formatos chilenos`() {
        assertEquals(41371.05, ClpFormat.parse("41.371,05")!!, 0.0)
        assertEquals(41371.05, ClpFormat.parse("$ 41.371,05")!!, 0.0)
        assertEquals(41371.05, ClpFormat.parse("41371,05")!!, 0.0)
        assertEquals(1_000_000.0, ClpFormat.parse("1.000.000")!!, 0.0)
        assertEquals(1000.0, ClpFormat.parse("1.000")!!, 0.0)
        assertEquals(1.5, ClpFormat.parse("1.5")!!, 0.0)
        assertEquals(-20.0, ClpFormat.parse("-20")!!, 0.0)
    }

    @Test fun `parse rechaza texto invalido`() {
        assertNull(ClpFormat.parse(""))
        assertNull(ClpFormat.parse("abc"))
        assertNull(ClpFormat.parse("1,2,3"))
        assertNull(ClpFormat.parse("-"))
        assertNull(ClpFormat.parse(","))
    }

    @Test fun `texto del teclado`() {
        assertEquals("1.000.000", ClpFormat.groupInput("1000000"))
        assertEquals("1.000.000,5", ClpFormat.groupInput("1000000,5"))
        assertEquals("0,", ClpFormat.groupInput(","))
        assertEquals("24,1636", ClpFormat.toRawInput(24.16357, 4))
        assertEquals("100", ClpFormat.toRawInput(100.0, 2))
    }
}
