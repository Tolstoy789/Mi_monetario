package cl.clpconversor.domain

import cl.clpconversor.domain.usecase.Afp
import cl.clpconversor.domain.usecase.ContractType
import cl.clpconversor.domain.usecase.HealthPlan
import cl.clpconversor.domain.usecase.SalaryCalculator
import cl.clpconversor.domain.usecase.SalaryInput
import cl.clpconversor.domain.usecase.SalaryParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cálculos hechos a mano con UF $ 40.000 y UTM $ 70.000 (números redondos para revisarlos fácil). */
class SalaryCalculatorTest {

    private val params = SalaryParams(ufClp = 40_000.0, utmClp = 70_000.0)

    @Test fun `sueldo exento de impuesto`() {
        val r = SalaryCalculator.compute(SalaryInput(1_000_000, Afp.MODELO, HealthPlan.FONASA), params)
        assertEquals(1_000_000, r.imponible)
        assertEquals(105_800, r.afp) // 10 % + 0,58 %
        assertEquals(70_000, r.health)
        assertEquals(6_000, r.unemployment)
        assertEquals(818_200, r.taxableBase)
        assertEquals(0, r.tax)
        assertEquals(818_200, r.liquido)
        assertEquals(0.0, r.taxBracketPct, 0.0)
        assertFalse(r.cappedByTope)
    }

    @Test fun `sueldo en el tramo del 8 por ciento`() {
        val r = SalaryCalculator.compute(SalaryInput(3_000_000, Afp.HABITAT, HealthPlan.FONASA), params)
        assertEquals(338_100, r.afp)
        assertEquals(210_000, r.health)
        assertEquals(18_000, r.unemployment)
        assertEquals(2_433_900, r.taxableBase)
        assertEquals(72_912, r.tax) // 2.433.900 × 8 % − 1,74 UTM
        assertEquals(2_360_988, r.liquido)
        assertEquals(8.0, r.taxBracketPct, 1e-9)
    }

    @Test fun `sobre el tope imponible con isapre y plazo fijo`() {
        val input = SalaryInput(5_000_000, Afp.UNO, HealthPlan.ISAPRE, isaprePlanUf = 6.0, contract = ContractType.PLAZO_FIJO)
        val r = SalaryCalculator.compute(input, params)
        assertTrue(r.cappedByTope)
        assertEquals(3_600_000, r.imponible) // 90 UF
        assertEquals(376_560, r.afp)
        assertEquals(252_000, r.health) // el plan (240.000) es menor que el 7 % legal
        assertEquals(0, r.unemployment)
        assertEquals(4_371_440, r.taxableBase)
        assertEquals(275_844, r.tax) // 13,5 % − 4,49 UTM
        assertEquals(4_095_596, r.liquido)
    }

    @Test fun `plan de isapre sobre el 7 por ciento no rebaja impuesto`() {
        val input = SalaryInput(1_000_000, Afp.UNO, HealthPlan.ISAPRE, isaprePlanUf = 3.0)
        val r = SalaryCalculator.compute(input, params)
        assertEquals(120_000, r.health)
        assertEquals(819_400, r.taxableBase) // sólo se descuenta el 7 % legal (70.000)
        assertEquals(769_400, r.liquido)
    }

    @Test fun `bruto para un liquido deseado`() {
        val input = SalaryInput(0, Afp.MODELO, HealthPlan.FONASA)
        assertEquals(1_000_000, SalaryCalculator.brutoForLiquido(818_200, input, params).bruto)
        val r = SalaryCalculator.brutoForLiquido(2_360_988, input.copy(afp = Afp.HABITAT), params)
        assertEquals(3_000_000, r.bruto)
        assertEquals(0, SalaryCalculator.brutoForLiquido(0, input, params).bruto)
    }
}
