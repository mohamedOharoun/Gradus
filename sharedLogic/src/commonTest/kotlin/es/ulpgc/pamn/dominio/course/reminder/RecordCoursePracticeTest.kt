package es.ulpgc.pamn.dominio.course.reminder

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

// RecordCoursePractice (recordatorios.md, D2 y D3). Activar a START deja el aviso el 26-11 a las
// 19:00; las prácticas de estos tests llegan una hora después, ya vencido.
class RecordCoursePracticeTest {

    private val afterFirstDue = at("2026-11-26T20:00:00Z")

    private suspend fun enabled(vararg courseIds: String): ReminderFixture {
        val fixture = ReminderFixture().enrolledIn(*courseIds)
        courseIds.forEach { fixture.toggle.setEnabled(it, enabled = true) }
        fixture.clock.time = afterFirstDue
        return fixture
    }

    private suspend fun firstGoodWith(algorithm: ReminderAlgorithm): ReminderState? {
        val fixture = enabled("grafos")
        fixture.settings.setAlgorithm(algorithm, fixture.clock.time)
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        return fixture.reminder("grafos")?.state
    }

    @Test
    fun `applies SM2 when chosen in settings`() = runTest {
        val state = firstGoodWith(ReminderAlgorithm.SM2)

        assertEquals(1, state?.memory?.intervalDays)
        assertEquals(at("2026-11-27T19:00:00Z"), state?.nextDueAt)
        assertEquals(afterFirstDue, state?.lastReviewedAt)
    }

    @Test
    fun `applies Leitner when chosen in settings`() = runTest {
        val state = firstGoodWith(ReminderAlgorithm.LEITNER)

        assertEquals(3, state?.memory?.intervalDays)
        assertEquals(1, state?.memory?.leitnerBox)
        assertEquals(at("2026-11-29T19:00:00Z"), state?.nextDueAt)
    }

    @Test
    fun `applies FSRS when chosen in settings`() = runTest {
        val state = firstGoodWith(ReminderAlgorithm.FSRS)

        assertEquals(4, state?.memory?.intervalDays)
        assertEquals(at("2026-11-30T19:00:00Z"), state?.nextDueAt)
        assertNotNull(state?.memory?.fsrs)
    }

    @Test
    fun `practicing schedules the alarm for the new date`() = runTest {
        val fixture = enabled("grafos")

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        assertEquals(AlarmCall.Scheduled(at("2026-11-27T19:00:00Z")), fixture.alarm.last)
    }

    // Activado con la hora por defecto (19:00); la práctica ya usa la nueva: 1 día después, a las 08:00.
    @Test
    fun `practicing uses the preferred time from settings`() = runTest {
        val fixture = enabled("grafos")
        fixture.settings.setTime(EIGHT, fixture.clock.time)

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        val due = at("2026-11-27T08:00:00Z")
        assertEquals(due, fixture.reminder("grafos")?.state?.nextDueAt)
        assertEquals(AlarmCall.Scheduled(due), fixture.alarm.last)
    }

    // Con SM-2, dos aprobados dejan 6 días. Leitner adopta la caja más alta que cabe en 6 (la 1,
    // de 3 días) y GOOD la sube a la 2 (7 días). Sin adaptar, partiría de la caja 0 y daría 3.
    @Test
    fun `after switching algorithm the next practice uses the new one from the current interval`() = runTest {
        val fixture = enabled("grafos")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        fixture.clock.time = at("2026-11-27T20:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        assertEquals(6, fixture.reminder("grafos")?.state?.memory?.intervalDays)

        fixture.settings.setAlgorithm(ReminderAlgorithm.LEITNER, fixture.clock.time)
        fixture.clock.time = at("2026-12-03T20:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.GOOD)

        val memory = fixture.reminder("grafos")?.state?.memory
        assertEquals(2, memory?.leitnerBox)
        assertEquals(7, memory?.intervalDays)
    }

    @Test
    fun `switching algorithm does not move the date`() = runTest {
        val fixture = enabled("grafos")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        val before = fixture.reminder("grafos")
        val calls = fixture.alarm.calls.toList()

        fixture.settings.setAlgorithm(ReminderAlgorithm.FSRS, fixture.clock.time)

        assertEquals(before, fixture.reminder("grafos"))
        assertEquals(calls, fixture.alarm.calls)
    }

    @Test
    fun `a pass before due keeps the date`() = runTest {
        val fixture = enabled("grafos")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        val before = fixture.reminder("grafos")

        fixture.clock.time = afterFirstDue + 1.days / 2
        fixture.practice.record("grafos", ReviewGrade.EASY)

        assertEquals(before, fixture.reminder("grafos"))
        assertEquals(AlarmCall.Scheduled(at("2026-11-27T19:00:00Z")), fixture.alarm.last)
    }

    // Con 6 días por delante (hasta el 03-12), suspender el 28-11 deja SM-2 en 1 día: el 29-11.
    @Test
    fun `a fail before due brings the date forward and reschedules`() = runTest {
        val fixture = enabled("grafos")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        fixture.clock.time = at("2026-11-27T20:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.GOOD)

        fixture.clock.time = at("2026-11-28T10:00:00Z")
        fixture.practice.record("grafos", ReviewGrade.AGAIN)

        val sooner = at("2026-11-29T19:00:00Z")
        assertEquals(sooner, fixture.reminder("grafos")?.state?.nextDueAt)
        assertEquals(AlarmCall.Scheduled(sooner), fixture.alarm.last)
    }

    @Test
    fun `practice counts in a paused course but does not schedule its alarm`() = runTest {
        val fixture = enabled("grafos")
        fixture.pause.setPaused("grafos", paused = true)

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        assertEquals(afterFirstDue, fixture.reminder("grafos")?.state?.lastReviewedAt)
        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
    }

    @Test
    fun `without reminder nothing changes`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        assertNull(fixture.reminder("grafos"))
    }

    @Test
    fun `a disabled reminder does not change`() = runTest {
        val fixture = enabled("grafos")
        fixture.toggle.setEnabled("grafos", enabled = false)
        val before = fixture.reminder("grafos")

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        assertEquals(before, fixture.reminder("grafos"))
    }

    @Test
    fun `without session nothing changes`() = runTest {
        val fixture = enabled("grafos")
        val before = fixture.reminder("grafos")
        fixture.progress.sessions.clear()

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        fixture.progress.logInAs("ana")
        assertEquals(before, fixture.reminder("grafos"))
    }

    @Test
    fun `does not touch other courses or other users`() = runTest {
        val fixture = ReminderFixture()
        fixture.progress.logInAs("beto")
        fixture.progress.store.enroll("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        val beto = fixture.reminders()
        fixture.progress.enrolledIn("grafos", "arboles")
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.toggle.setEnabled("arboles", enabled = true)
        val arboles = fixture.reminder("arboles")
        fixture.clock.time = afterFirstDue

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        assertEquals(afterFirstDue, fixture.reminder("grafos")?.state?.lastReviewedAt)
        assertEquals(arboles, fixture.reminder("arboles"))
        fixture.progress.logInAs("beto")
        assertEquals(beto, fixture.reminders())
    }

    @Test
    fun `practicing sets updatedAt and lastReviewedAt truncated to microseconds and triggers sync`() = runTest {
        val fixture = enabled("grafos")
        fixture.progressSync.reset()
        fixture.clock.time = at("2026-11-26T20:00:00.123456789Z")

        fixture.practice.record("grafos", ReviewGrade.GOOD)

        val expected = at("2026-11-26T20:00:00.123456Z")
        val reminder = fixture.reminder("grafos")
        assertEquals(expected, reminder?.updatedAt)
        assertEquals(expected, reminder?.state?.lastReviewedAt)
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `a pass before due neither updates updatedAt nor triggers sync`() = runTest {
        val fixture = enabled("grafos")
        fixture.practice.record("grafos", ReviewGrade.GOOD)
        val before = fixture.reminder("grafos")
        fixture.progressSync.reset()

        fixture.clock.time = afterFirstDue + 1.days / 2
        fixture.practice.record("grafos", ReviewGrade.EASY)

        assertEquals(before, fixture.reminder("grafos"))
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `without reminder or disabled or without session does not trigger sync`() = runTest {
        val noReminder = ReminderFixture().enrolledIn("grafos")
        noReminder.practice.record("grafos", ReviewGrade.GOOD)
        assertEquals(0, noReminder.progressSync.calls)

        val disabled = enabled("grafos")
        disabled.toggle.setEnabled("grafos", enabled = false)
        disabled.progressSync.reset()
        disabled.practice.record("grafos", ReviewGrade.GOOD)
        assertEquals(0, disabled.progressSync.calls)

        val noSession = enabled("grafos")
        noSession.progress.sessions.clear()
        noSession.progressSync.reset()
        noSession.practice.record("grafos", ReviewGrade.GOOD)
        assertEquals(0, noSession.progressSync.calls)
    }

    @Test
    fun `a retried update that ends with no change does not trigger sync`() = runTest {
        val fixture = enabled("grafos")
        val staleEnabled = fixture.reminder("grafos")!!
        fixture.toggle.setEnabled("grafos", enabled = false)
        val disabled = fixture.reminder("grafos")
        fixture.progressSync.reset()
        val store = RetryingReminderStore(fixture.store, stale = staleEnabled)
        val practice = RecordCoursePractice(
            store,
            fixture.settings,
            fixture.localClock,
            fixture.sync,
            fixture.progressSync,
            fixture.clock,
        )

        practice.record("grafos", ReviewGrade.GOOD)

        assertEquals(disabled, fixture.reminder("grafos"))
        assertEquals(0, fixture.progressSync.calls)
    }
}
