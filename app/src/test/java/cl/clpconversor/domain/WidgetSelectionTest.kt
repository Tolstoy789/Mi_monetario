package cl.clpconversor.domain

import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.WidgetSelection
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSelectionTest {

    @Test fun `sin seleccion guardada usa los valores por defecto`() {
        assertEquals(Instrument.DEFAULT_WIDGET, WidgetSelection.forWidget(null))
        assertEquals(Instrument.DEFAULT_WIDGET, WidgetSelection.forWidget(""))
        assertEquals(Instrument.DEFAULT_WIDGET, WidgetSelection.forWidget("NO_EXISTE"))
    }

    @Test fun `respeta el orden, quita repetidos y desconocidos`() {
        assertEquals(listOf(Instrument.BTC, Instrument.UF), WidgetSelection.forWidget("BTC, UF,BTC,XYZ"))
        val seven = "UF,USD,EUR,UTM,BTC,XAU_G,GBP"
        assertEquals(WidgetSelection.MAX, WidgetSelection.parse(seven).size)
        assertEquals("UF,USD", WidgetSelection.encode(listOf(Instrument.UF, Instrument.USD)))
        assertEquals(emptyList<Instrument>(), WidgetSelection.parse(""))
    }

    @Test fun `marcar agrega al final y desmarcar quita`() {
        val start = listOf(Instrument.UF, Instrument.USD)
        assertEquals(listOf(Instrument.UF, Instrument.USD, Instrument.EUR), WidgetSelection.toggle(start, Instrument.EUR))
        assertEquals(listOf(Instrument.USD), WidgetSelection.toggle(start, Instrument.UF))
        val full = WidgetSelection.parse("UF,USD,EUR,UTM,BTC,XAU_G")
        assertEquals(full, WidgetSelection.toggle(full, Instrument.GBP)) // ya hay 6
    }
}
