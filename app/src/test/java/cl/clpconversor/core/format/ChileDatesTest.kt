package cl.clpconversor.core.format

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ChileDatesTest {
    private val now = Instant.parse("2026-11-22T20:00:00Z") // 17:00 en Santiago

    @Test fun `tiempo relativo`() {
        assertEquals("recién", ChileDates.relative(now.minusSeconds(20), now))
        assertEquals("hace 2 min", ChileDates.relative(now.minusSeconds(130), now))
        assertEquals("hace 3 h", ChileDates.relative(now.minusSeconds(3 * 3600 + 60), now))
        assertEquals("el 20-11", ChileDates.relative(Instant.parse("2026-11-20T15:00:00Z"), now))
    }

    @Test fun `saludo y fecha larga`() {
        assertEquals("Buenas tardes", ChileDates.greeting(now))
        assertEquals("Domingo 22-11-2026", ChileDates.formatWeekdayDate(LocalDate.of(2026, 11, 22)))
        assertEquals("Mar 10-11", ChileDates.formatWeekdayShort(LocalDate.of(2026, 11, 10)))
    }

    @Test fun `mes y fecha para las APIs`() {
        assertEquals("octubre 2026", ChileDates.formatMonthYear(LocalDate.of(2026, 10, 1)))
        assertEquals("10-11-2026", ChileDates.formatApiDate(LocalDate.of(2026, 11, 10)))
    }
}
