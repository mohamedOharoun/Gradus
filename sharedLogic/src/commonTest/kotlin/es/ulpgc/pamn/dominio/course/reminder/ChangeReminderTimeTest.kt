package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.START
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

// ChangeReminderTime: los no vencidos pasan al mismo día local con la hora nueva; los vencidos no
// se tocan (recordatorios.md, D4 y reglas del subpaso 2b). START es el 25-11 a las 10:00 UTC.
class ChangeReminderTimeTest {

    @Test
    fun `saves the time in settings`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.changeTime.change(EIGHT)

        assertEquals(EIGHT, fixture.settings.settings().first().time)
    }

    @Test
    fun `moves a future reminder to the same day at the new time and reschedules`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-26T19:00:00Z")))

        fixture.changeTime.change(EIGHT)

        val moved = at("2026-11-26T08:00:00Z")
        assertEquals(moved, fixture.reminder("grafos")?.state?.nextDueAt)
        assertEquals(AlarmCall.Scheduled(moved), fixture.alarm.last)
    }

    // 23:30 UTC con +2 h es el 27 en local: pasa al 27 a las 08:00 local, no al 26 en UTC.
    @Test
    fun `keeps the local day with a positive offset`() = runTest {
        val fixture = ReminderFixture(offset(2)).enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-26T23:30:00Z")))

        fixture.changeTime.change(EIGHT)

        assertEquals(at("2026-11-27T06:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    // 02:00 UTC del 27 con -5 h es el 26 en local: pasa al 26 a las 08:00 local, no al 27 en UTC.
    @Test
    fun `keeps the local day with a negative offset`() = runTest {
        val fixture = ReminderFixture(offset(-5)).enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-27T02:00:00Z")))

        fixture.changeTime.change(EIGHT)

        assertEquals(at("2026-11-26T13:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
    }

    @Test
    fun `due reminders are not moved`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles")
        val due = reminderOf("grafos", START - 1.hours)
        val dueNow = reminderOf("arboles", START)
        fixture.put(due)
        fixture.put(dueNow)

        fixture.changeTime.change(EIGHT)

        assertEquals(listOf(dueNow, due), fixture.reminders())
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `disabled reminders are moved too`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-26T19:00:00Z"), enabled = false))

        fixture.changeTime.change(EIGHT)

        assertEquals(
            reminderOf("grafos", at("2026-11-26T08:00:00Z"), enabled = false, updatedAt = START),
            fixture.reminder("grafos"),
        )
    }

    // Son las 10:00 y el aviso de hoy era a las 19:00: a las 08:00 de hoy ya ha pasado.
    @Test
    fun `a time already past today leaves today reminder due`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-25T19:00:00Z")))

        fixture.changeTime.change(EIGHT)

        val reminders = fixture.reminders()
        assertEquals(at("2026-11-25T08:00:00Z"), reminders.single().state.nextDueAt)
        assertEquals(reminders, dueReminders(reminders, emptySet(), fixture.clock.now()))
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `moves every future reminder and schedules the earliest`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles")
        fixture.put(reminderOf("grafos", at("2026-11-28T19:00:00Z")))
        fixture.put(reminderOf("arboles", at("2026-11-27T19:00:00Z")))

        fixture.changeTime.change(EIGHT)

        assertEquals(at("2026-11-28T08:00:00Z"), fixture.reminder("grafos")?.state?.nextDueAt)
        assertEquals(AlarmCall.Scheduled(at("2026-11-27T08:00:00Z")), fixture.alarm.last)
    }

    @Test
    fun `does not touch reminders of another user`() = runTest {
        val fixture = ReminderFixture()
        fixture.progress.logInAs("beto")
        val beto = reminderOf("grafos", START + 1.days)
        fixture.put(beto)
        fixture.progress.loggedInAsAna()

        fixture.changeTime.change(EIGHT)

        fixture.progress.logInAs("beto")
        assertEquals(beto, fixture.reminder("grafos"))
    }

    @Test
    fun `without session ignores the change without touching reminders or alarm`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val ana = reminderOf("grafos", at("2026-11-26T19:00:00Z"))
        fixture.put(ana)
        fixture.progress.sessions.clear()

        fixture.changeTime.change(EIGHT)

        assertEquals(ReminderSettings.DEFAULT, fixture.settings.settings().first())
        assertEquals(emptyList(), fixture.alarm.calls)
        assertEquals(0, fixture.progressSync.calls)
        fixture.progress.logInAs("ana")
        assertEquals(ana, fixture.reminder("grafos"))
    }

    // Si otra escritura (p. ej. una práctica, que ya usa la hora nueva) cambia la fecha entre la
    // lectura y el update, el caso de uso no la pisa con la que calculó a partir de la vieja.
    // La hora preferida sí cambió, así que se pide sincronizar una vez.
    @Test
    fun `a reminder changed meanwhile is not moved`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", at("2026-11-26T19:00:00Z")))
        val meanwhile = reminderOf("grafos", at("2026-11-30T08:00:00Z"))
        val store = InterferingReminderStore(fixture.store) { fixture.put(meanwhile) }
        val changeTime = ChangeReminderTime(
            store,
            fixture.settings,
            fixture.localClock,
            fixture.sync,
            fixture.progressSync,
            fixture.clock,
        )

        changeTime.change(EIGHT)

        assertEquals(meanwhile, fixture.reminder("grafos"))
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `moving reminders sets updatedAt truncated to microseconds and triggers sync once`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles")
        fixture.put(reminderOf("grafos", at("2026-11-26T19:00:00Z")))
        fixture.put(reminderOf("arboles", at("2026-11-27T19:00:00Z")))
        fixture.clock.time = at("2026-11-25T10:00:00.123456789Z")

        fixture.changeTime.change(EIGHT)

        val expectedUpdatedAt = at("2026-11-25T10:00:00.123456Z")
        assertEquals(expectedUpdatedAt, fixture.reminder("grafos")?.updatedAt)
        assertEquals(expectedUpdatedAt, fixture.reminder("arboles")?.updatedAt)
        assertEquals(expectedUpdatedAt, fixture.settings.settings().first().updatedAt)
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `changing time triggers sync even with zero reminders`() = runTest {
        val empty = ReminderFixture().enrolledIn("grafos")
        empty.changeTime.change(EIGHT)
        assertEquals(1, empty.progressSync.calls)

        val onlyDue = ReminderFixture().enrolledIn("grafos")
        onlyDue.put(reminderOf("grafos", START - 1.hours))
        onlyDue.changeTime.change(EIGHT)
        assertEquals(1, onlyDue.progressSync.calls)

        val noCourses = ReminderFixture()
        noCourses.progress.logInAs("ana")
        noCourses.changeTime.change(EIGHT)
        assertEquals(1, noCourses.progressSync.calls)

        val noSession = ReminderFixture().enrolledIn("grafos")
        noSession.put(reminderOf("grafos", at("2026-11-26T19:00:00Z")))
        noSession.progress.sessions.clear()
        noSession.changeTime.change(EIGHT)
        assertEquals(0, noSession.progressSync.calls)
    }

    @Test
    fun `same time does nothing`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val initial = reminderOf("grafos", at("2026-11-26T19:00:00Z"))
        fixture.put(initial)

        fixture.changeTime.change(ReminderTime.DEFAULT)

        assertEquals(ReminderSettings.DEFAULT, fixture.settings.settings().first())
        assertEquals(initial, fixture.reminder("grafos"))
        assertEquals(emptyList(), fixture.alarm.calls)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `a retried update that ends with no change keeps newer reminder and syncs preferred time`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        val original = reminderOf("grafos", at("2026-11-26T19:00:00Z"))
        fixture.put(original)
        val meanwhile = reminderOf("grafos", at("2026-11-30T08:00:00Z"))
        val store = RetryingReminderStore(
            InterferingReminderStore(fixture.store) { fixture.put(meanwhile) },
            stale = original,
        )
        val changeTime = ChangeReminderTime(
            store,
            fixture.settings,
            fixture.localClock,
            fixture.sync,
            fixture.progressSync,
            fixture.clock,
        )

        changeTime.change(EIGHT)

        assertEquals(meanwhile, fixture.reminder("grafos"))
        assertEquals(1, fixture.progressSync.calls)
    }
}
