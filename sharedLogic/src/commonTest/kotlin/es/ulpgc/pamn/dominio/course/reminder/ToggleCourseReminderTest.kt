package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.START
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

// ToggleCourseReminder (recordatorios.md, D4 y reglas del subpaso 2b). START es el 25-11 a las
// 10:00 UTC y la hora preferida por defecto, las 19:00.
class ToggleCourseReminderTest {

    private val memory = MemoryState(repetitions = 2, intervalDays = 6, easeFactor = 2.6)
    private val reviewed = START - 3.days

    @Test
    fun `enabling for the first time schedules tomorrow at the preferred time`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.toggle.setEnabled("grafos", enabled = true)

        val tomorrow = at("2026-11-26T19:00:00Z")
        assertEquals(reminderOf("grafos", tomorrow, updatedAt = START), fixture.reminder("grafos"))
        assertEquals(AlarmCall.Scheduled(tomorrow), fixture.alarm.last)
    }

    @Test
    fun `tomorrow is the next calendar day not 24 hours later`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.settings.setReminderTime(EIGHT)
        fixture.clock.time = at("2026-11-25T23:00:00Z")

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(at("2026-11-26T08:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    // A las 23:30 UTC con +2 h ya es día 26 en local: mañana es el 27, aunque en UTC sea el 26.
    @Test
    fun `tomorrow uses the local day with a positive offset`() = runTest {
        val fixture = ReminderFixture(offset(2)).enrolledIn("grafos")
        fixture.settings.setReminderTime(EIGHT)
        fixture.clock.time = at("2026-11-25T23:30:00Z")

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(at("2026-11-27T06:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    // A las 02:00 UTC con -5 h todavía es día 25 en local: mañana es el 26, aunque en UTC sea el 27.
    @Test
    fun `tomorrow uses the local day with a negative offset`() = runTest {
        val fixture = ReminderFixture(offset(-5)).enrolledIn("grafos")
        fixture.settings.setReminderTime(EIGHT)
        fixture.clock.time = at("2026-11-26T02:00:00Z")

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(at("2026-11-26T13:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    @Test
    fun `disabling only clears enabled`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val enabled = reminderOf("grafos", START + 2.days, lastReviewedAt = reviewed, memory = memory)
        fixture.put(enabled)

        fixture.toggle.setEnabled("grafos", enabled = false)

        assertEquals(enabled.copy(enabled = false, updatedAt = START), fixture.reminder("grafos"))
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `enabling again keeps a later date and the history`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val disabled = reminderOf("grafos", START + 10.days, false, reviewed, memory)
        fixture.put(disabled)

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(disabled.copy(enabled = true, updatedAt = START), fixture.reminder("grafos"))
        assertEquals(AlarmCall.Scheduled(START + 10.days), fixture.alarm.last)
    }

    @Test
    fun `enabling again with a past date moves it to tomorrow and keeps the history`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", START - 2.days, false, reviewed, memory))

        fixture.toggle.setEnabled("grafos", enabled = true)

        val tomorrow = at("2026-11-26T19:00:00Z")
        assertEquals(reminderOf("grafos", tomorrow, true, reviewed, memory, updatedAt = START), fixture.reminder("grafos"))
        assertEquals(AlarmCall.Scheduled(tomorrow), fixture.alarm.last)
    }

    // Hoy a las 15:00 aún no ha vencido, pero es antes que mañana a la hora preferida.
    @Test
    fun `enabling again with a date before tomorrow moves it to tomorrow`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", START + 5.hours, false, reviewed, memory))

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(at("2026-11-26T19:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    @Test
    fun `enabling twice does not move the date`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        val first = fixture.reminder("grafos")

        fixture.clock.time = START + 3.days
        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(first, fixture.reminder("grafos"))
    }

    @Test
    fun `disabling twice changes nothing`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val disabled = reminderOf("grafos", START + 2.days, false, reviewed, memory)
        fixture.put(disabled)

        fixture.toggle.setEnabled("grafos", enabled = false)

        assertEquals(disabled, fixture.reminder("grafos"))
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `disabling a course without reminder creates nothing`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.toggle.setEnabled("grafos", enabled = false)

        assertNull(fixture.reminder("grafos"))
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `enabling a course without enrollment does nothing`() = runTest {
        val fixture = ReminderFixture()
        fixture.progress.loggedInAsAna()

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertNull(fixture.reminder("grafos"))
        assertEquals(emptyList(), fixture.alarm.calls)
    }

    @Test
    fun `enabling again a course without enrollment does nothing`() = runTest {
        val fixture = ReminderFixture()
        fixture.progress.loggedInAsAna()
        val disabled = reminderOf("grafos", START + 2.days, enabled = false)
        fixture.put(disabled)

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(disabled, fixture.reminder("grafos"))
        assertEquals(emptyList(), fixture.alarm.calls)
    }

    // Desactivar no comprueba la inscripción: apagar un aviso que quedó tras una baja nunca hace daño.
    @Test
    fun `disabling an enabled reminder of a course no longer enrolled disables it`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val enabled = reminderOf("grafos", START + 2.days, lastReviewedAt = reviewed, memory = memory)
        fixture.put(enabled)
        fixture.progress.store.unenroll("ana", "grafos")

        fixture.toggle.setEnabled("grafos", enabled = false)

        assertEquals(enabled.copy(enabled = false, updatedAt = START), fixture.reminder("grafos"))
        assertEquals(listOf<AlarmCall>(AlarmCall.Cancelled), fixture.alarm.calls)
    }

    @Test
    fun `without session nothing is written`() = runTest {
        val fixture = ReminderFixture()

        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.toggle.setEnabled("grafos", enabled = false)

        assertEquals(0, fixture.progressSync.calls)
        fixture.progress.loggedInAsAna()
        assertEquals(emptyList(), fixture.reminders())
    }

    // Por esto reactivar conserva lastReviewedAt: si lo borrara, el aprobado se trataría como
    // primera práctica y multiplicaría el intervalo (6 → 15 días con SM-2).
    @Test
    fun `disabling and enabling again then passing before due does not lengthen the interval`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.clock.time = at("2026-11-26T20:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        fixture.clock.time = at("2026-11-27T20:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        val sixDays = at("2026-12-03T19:00:00Z")
        assertEquals(sixDays, fixture.reminder("grafos")?.state?.nextDueAt)

        fixture.clock.time = at("2026-11-28T10:00:00Z")
        fixture.toggle.setEnabled("grafos", enabled = false)
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.practice.record("grafos", ReviewGrade.GOOD)

        val state = fixture.reminder("grafos")?.state
        assertEquals(6, state?.memory?.intervalDays)
        assertEquals(sixDays, state?.nextDueAt)
        assertEquals(AlarmCall.Scheduled(sixDays), fixture.alarm.last)
    }

    @Test
    fun `enabling for the first time truncates updatedAt to microseconds and triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.clock.time = at("2026-11-25T10:00:00.123456789Z")

        fixture.toggle.setEnabled("grafos", enabled = true)

        assertEquals(at("2026-11-25T10:00:00.123456Z"), fixture.reminder("grafos")?.updatedAt)
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `disabling and enabling again update updatedAt truncated to microseconds and trigger sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.progressSync.reset()

        fixture.clock.time = at("2026-11-25T11:00:00.222333999Z")
        fixture.toggle.setEnabled("grafos", enabled = false)
        assertEquals(at("2026-11-25T11:00:00.222333Z"), fixture.reminder("grafos")?.updatedAt)
        assertEquals(1, fixture.progressSync.calls)

        fixture.clock.time = at("2026-11-25T12:00:00.444555999Z")
        fixture.toggle.setEnabled("grafos", enabled = true)
        assertEquals(at("2026-11-25T12:00:00.444555Z"), fixture.reminder("grafos")?.updatedAt)
        assertEquals(2, fixture.progressSync.calls)
    }

    @Test
    fun `enabling twice or disabling twice neither writes nor triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        val enabled = fixture.reminder("grafos")
        fixture.progressSync.reset()

        fixture.clock.time = START + 1.hours
        fixture.toggle.setEnabled("grafos", enabled = true)
        assertEquals(enabled, fixture.reminder("grafos"))
        assertEquals(0, fixture.progressSync.calls)

        fixture.toggle.setEnabled("grafos", enabled = false)
        val disabled = fixture.reminder("grafos")
        fixture.progressSync.reset()

        fixture.clock.time = START + 2.hours
        fixture.toggle.setEnabled("grafos", enabled = false)
        assertEquals(disabled, fixture.reminder("grafos"))
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `disabling without reminder or enabling without enrollment does not trigger sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = false)
        assertEquals(0, fixture.progressSync.calls)

        fixture.toggle.setEnabled("otro", enabled = true)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `a retried update that ends with no change does not trigger sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        val enabled = fixture.reminder("grafos")!!
        val staleDisabled = enabled.copy(enabled = false)
        fixture.progressSync.reset()
        val store = RetryingReminderStore(fixture.store, stale = staleDisabled)
        val toggle = ToggleCourseReminder(
            store,
            fixture.progress.store,
            fixture.settings,
            fixture.localClock,
            fixture.sync,
            fixture.progressSync,
            fixture.clock,
        )

        toggle.setEnabled("grafos", enabled = true)

        assertEquals(enabled, fixture.reminder("grafos"))
        assertEquals(0, fixture.progressSync.calls)
    }
}
