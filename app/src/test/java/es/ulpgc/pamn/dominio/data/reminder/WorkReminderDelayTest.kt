package es.ulpgc.pamn.dominio.data.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

// El retraso de la alarma (recordatorios.md, 4b): hacia arriba al milisegundo para no despertar
// antes del vencimiento, y nunca negativo.
class WorkReminderDelayTest {

    private val now = Instant.parse("2026-12-15T10:00:00Z")

    @Test
    fun `a future instant gives the exact milliseconds`() {
        assertEquals(2.hours.inWholeMilliseconds, delayMillisUntil(now + 2.hours, now))
    }

    @Test
    fun `one nanosecond ahead rounds up to one millisecond`() {
        assertEquals(1L, delayMillisUntil(now + 1.nanoseconds, now))
    }

    @Test
    fun `a millisecond and a bit rounds up to two`() {
        assertEquals(2L, delayMillisUntil(now + 1.milliseconds + 1.nanoseconds, now))
    }

    @Test
    fun `right now gives zero`() {
        assertEquals(0L, delayMillisUntil(now, now))
    }

    @Test
    fun `one nanosecond in the past gives zero`() {
        assertEquals(0L, delayMillisUntil(now - 1.nanoseconds, now))
    }

    @Test
    fun `a past instant gives zero`() {
        assertEquals(0L, delayMillisUntil(now - 1.hours, now))
    }
}
