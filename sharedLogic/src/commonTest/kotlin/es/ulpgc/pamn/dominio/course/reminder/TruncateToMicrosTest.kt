package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

// Truncado puro a microsegundos: coincide con el del servidor (D2) para que el móvil y el backend
// comparen exactamente los mismos `updatedAt` en la fusión LWW.
class TruncateToMicrosTest {

    @Test
    fun `sub microsecond nanoseconds are truncated down`() {
        assertEquals(
            Instant.parse("2026-11-25T10:00:00.123456Z"),
            Instant.parse("2026-11-25T10:00:00.123456789Z").truncateToMicros(),
        )
        assertEquals(
            Instant.parse("2026-11-25T10:00:00Z"),
            Instant.parse("2026-11-25T10:00:00.000000999Z").truncateToMicros(),
        )
    }

    @Test
    fun `exact microseconds and whole seconds stay untouched`() {
        val exactMicros = Instant.parse("2026-11-25T10:00:00.123456Z")
        val wholeSecond = Instant.parse("2026-11-25T10:00:00Z")

        assertEquals(exactMicros, exactMicros.truncateToMicros())
        assertEquals(wholeSecond, wholeSecond.truncateToMicros())
    }

    @Test
    fun `a date before 1970 is truncated toward the past`() {
        assertEquals(
            Instant.parse("1969-12-31T23:59:59.123456Z"),
            Instant.parse("1969-12-31T23:59:59.123456789Z").truncateToMicros(),
        )
        assertEquals(
            Instant.parse("1969-12-31T23:59:59Z"),
            Instant.parse("1969-12-31T23:59:59.000000999Z").truncateToMicros(),
        )
    }
}
