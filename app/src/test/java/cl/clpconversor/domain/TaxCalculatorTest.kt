package cl.clpconversor.domain

import cl.clpconversor.domain.usecase.TaxCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class TaxCalculatorTest {

    private val rate2026 = TaxCalculator.retentionRate(2026)

    @Test fun `tasas por año`() {
        assertEquals(0.145, TaxCalculator.retentionRate(2025), 0.0)
        assertEquals(0.1525, rate2026, 0.0)
        assertEquals(0.17, TaxCalculator.retentionRate(2030), 0.0)
    }

    @Test fun `honorarios desde liquido`() {
        val r = TaxCalculator.honorariosFromLiquido(500_000, rate2026)
        assertEquals(589_971, r.bruto)
        assertEquals(89_971, r.retencion)
        assertEquals(500_000, r.liquido)
    }

    @Test fun `honorarios desde bruto es consistente`() {
        val r = TaxCalculator.honorariosFromBruto(589_971, rate2026)
        assertEquals(89_971, r.retencion)
        assertEquals(500_000, r.liquido)
        val r2 = TaxCalculator.honorariosFromBruto(1_000_000, rate2026)
        assertEquals(152_500, r2.retencion)
        assertEquals(847_500, r2.liquido)
    }

    @Test fun `iva desde neto y desde total`() {
        val a = TaxCalculator.ivaFromNeto(100_000)
        assertEquals(19_000, a.iva); assertEquals(119_000, a.total)
        val b = TaxCalculator.ivaFromTotal(119_000)
        assertEquals(100_000, b.neto); assertEquals(19_000, b.iva)
        val c = TaxCalculator.ivaFromTotal(9_990)
        assertEquals(8_395, c.neto); assertEquals(1_595, c.iva)
    }
}
