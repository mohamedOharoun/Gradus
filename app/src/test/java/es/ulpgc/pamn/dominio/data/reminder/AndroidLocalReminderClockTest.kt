package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import kotlin.time.Instant

// El reloj local de los recordatorios (docs/tareas/recordatorios.md, D4). Siempre con zonas fijas:
// el resultado no depende de la zona del ordenador donde se ejecuta el test.
class AndroidLocalReminderClockTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val tokyo = ZoneId.of("Asia/Tokyo")

    private fun clock(zone: ZoneId = madrid) = AndroidLocalReminderClock { zone }

    private fun at(utc: String) = Instant.parse(utc)

    @Test
    fun `tomorrow at the chosen local time`() {
        val due = clock().dueAt(at("2026-06-10T10:00:00Z"), days = 1, time = ReminderTime(19, 0))

        assertEquals(at("2026-06-11T17:00:00Z"), due)
    }

    // Con days = 0 es el mismo día local: si la hora ya pasó, el resultado queda antes que `from`.
    @Test
    fun `zero days with the time already passed is before from`() {
        val from = at("2026-06-10T20:00:00Z")

        val due = clock().dueAt(from, days = 0, time = ReminderTime(19, 0))

        assertEquals(at("2026-06-10T17:00:00Z"), due)
        assertTrue(due < from)
    }

    // 23:30 UTC ya es la 01:30 del día siguiente en Madrid: cuenta el día local, no el de UTC.
    @Test
    fun `near midnight the local day counts and not the UTC one`() {
        val due = clock().dueAt(at("2026-06-10T23:30:00Z"), days = 0, time = ReminderTime(8, 0))

        assertEquals(at("2026-06-11T06:00:00Z"), due)
    }

    @Test
    fun `end of month rolls over to the next month`() {
        val due = clock().dueAt(at("2026-01-31T12:00:00Z"), days = 1, time = ReminderTime(19, 0))

        assertEquals(at("2026-02-01T18:00:00Z"), due)
    }

    @Test
    fun `end of year rolls over to the next year`() {
        val due = clock().dueAt(at("2026-12-31T12:00:00Z"), days = 1, time = ReminderTime(19, 0))

        assertEquals(at("2027-01-01T18:00:00Z"), due)
    }

    // Suma días de calendario, no 24 horas: el 29 de marzo de 2026 Madrid pasa a horario de verano
    // y las 19:00 locales del día 30 son las 17:00 UTC (con 48 horas serían las 18:00 UTC).
    @Test
    fun `an interval that crosses the clock change keeps the local time`() {
        val due = clock().dueAt(at("2026-03-28T12:00:00Z"), days = 2, time = ReminderTime(19, 0))

        assertEquals(at("2026-03-30T17:00:00Z"), due)
    }

    // 02:30 no existe el 29-03-2026 en Madrid (a las 02:00 el reloj salta a las 03:00):
    // java.time lo adelanta lo que salta el reloj, a las 03:30 locales (01:30 UTC).
    @Test
    fun `a local time that does not exist moves forward by the clock jump`() {
        val due = clock().dueAt(at("2026-03-28T12:00:00Z"), days = 1, time = ReminderTime(2, 30))

        assertEquals(at("2026-03-29T01:30:00Z"), due)
    }

    // 02:30 ocurre dos veces el 25-10-2026 en Madrid (a las 03:00 el reloj vuelve a las 02:00):
    // vale la primera, la de horario de verano (00:30 UTC).
    @Test
    fun `a local time that happens twice uses the first one`() {
        val due = clock().dueAt(at("2026-10-24T12:00:00Z"), days = 1, time = ReminderTime(2, 30))

        assertEquals(at("2026-10-25T00:30:00Z"), due)
    }

    // La zona se lee en cada llamada: si el móvil cambia de zona, el siguiente cálculo usa la nueva.
    @Test
    fun `the zone is read on every call`() {
        var zone = madrid
        val clock = AndroidLocalReminderClock { zone }
        val from = at("2026-06-10T10:00:00Z")
        val time = ReminderTime(19, 0)

        val inMadrid = clock.dueAt(from, days = 1, time = time)
        zone = tokyo
        val inTokyo = clock.dueAt(from, days = 1, time = time)

        assertEquals(at("2026-06-11T17:00:00Z"), inMadrid)
        assertEquals(at("2026-06-11T10:00:00Z"), inTokyo)
    }
}
