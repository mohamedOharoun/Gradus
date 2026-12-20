package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.RecordCoursePractice
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReviewGrade
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
import es.ulpgc.pamn.dominio.ui.testing.RecordingReminderAlarm
import es.ulpgc.pamn.dominio.ui.testing.ReminderTestKit
import es.ulpgc.pamn.dominio.ui.testing.fixedClock
import es.ulpgc.pamn.dominio.ui.testing.madridReminderClock
import es.ulpgc.pamn.dominio.ui.testing.reminderTestNow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// Tests JVM de PracticeRecordLauncher (recordatorios.md, 6d): lanza RecordCoursePractice en appScope
// sin bloquear a quien lo llama, mueve la fecha y reprograma la alarma, descarta Exception del
// almacén sin romper el scope y siempre relanza CancellationException.
@OptIn(ExperimentalCoroutinesApi::class)
class PracticeRecordLauncherTest {

    private val session = Session("tok", "2026-12-25T00:00:00Z", Account("u1", "Ana", "ana@ulpgc.es", "2026-11-17T10:00:00Z"))
    private val dueEarlier = Instant.parse("2026-12-14T18:00:00Z")
    private val tomorrowAt19Madrid = Instant.parse("2026-12-16T18:00:00Z")

    @Test
    fun `record moves the reminder due date and reschedules the alarm`() = runTest {
        val sessions = loggedInSession()
        val progress = InMemoryProgressStore(sessions).apply { enroll("graphs") }
        val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = progress, enrolled = progress)
        kit.reminders.update("graphs") {
            CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueEarlier), updatedAt = REMINDER_EDITED_AT)
        }
        val launcher = PracticeRecordLauncher(kit.recordCoursePractice, this)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        val updated = kit.reminders.reminder("graphs").first()!!
        assertNotEquals(dueEarlier, updated.state.nextDueAt)
        assertEquals(tomorrowAt19Madrid, updated.state.nextDueAt)
        assertEquals(reminderTestNow, updated.state.lastReviewedAt)
        assertEquals(listOf(RecordingReminderAlarm.Scheduled(tomorrowAt19Madrid)), kit.alarm.events)
    }

    @Test
    fun `record does not wait for RecordCoursePractice to finish`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val sessions = loggedInSession()
        val backing = InMemoryReminderStore(sessions)
        backing.update("graphs") {
            CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueEarlier), updatedAt = REMINDER_EDITED_AT)
        }
        val store = ControlledUpdateReminderStore(backing) { courseId, change ->
            gate.await()
            backing.update(courseId, change)
        }
        val alarm = RecordingReminderAlarm()
        val launcher = PracticeRecordLauncher(realUseCase(sessions, store, alarm), this)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        assertTrue(alarm.events.isEmpty())
        assertEquals(dueEarlier, backing.reminder("graphs").first()!!.state.nextDueAt)

        gate.complete(Unit)
        runCurrent()

        assertEquals(tomorrowAt19Madrid, backing.reminder("graphs").first()!!.state.nextDueAt)
        assertEquals(listOf(RecordingReminderAlarm.Scheduled(tomorrowAt19Madrid)), alarm.events)
    }

    @Test
    fun `a store failure does not escape the launcher and a later practice still records`() = runTest {
        val uncaught = mutableListOf<Throwable>()
        val handler = CoroutineExceptionHandler { _, error -> uncaught += error }
        val sessions = loggedInSession()
        val backing = InMemoryReminderStore(sessions)
        backing.update("graphs") {
            CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueEarlier), updatedAt = REMINDER_EDITED_AT)
        }
        var attempts = 0
        val store = ControlledUpdateReminderStore(backing) { courseId, change ->
            if (attempts++ == 0) throw IllegalStateException("database closed")
            backing.update(courseId, change)
        }
        val alarm = RecordingReminderAlarm()
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob() + handler)
        val launcher = PracticeRecordLauncher(realUseCase(sessions, store, alarm), launcherScope)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        assertTrue(uncaught.isEmpty())
        assertTrue(launcherScope.isActive)
        assertTrue(alarm.events.isEmpty())
        assertEquals(dueEarlier, backing.reminder("graphs").first()!!.state.nextDueAt)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        assertEquals(2, attempts)
        assertEquals(tomorrowAt19Madrid, backing.reminder("graphs").first()!!.state.nextDueAt)
        assertEquals(listOf(RecordingReminderAlarm.Scheduled(tomorrowAt19Madrid)), alarm.events)
        launcherScope.cancel()
    }

    @Test
    fun `CancellationException from reminder store is rethrown and not swallowed`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val sessions = loggedInSession()
        val backing = InMemoryReminderStore(sessions)
        val store = ControlledUpdateReminderStore(backing) { _, _ -> gate.await() }
        val alarm = RecordingReminderAlarm()
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val launcher = PracticeRecordLauncher(realUseCase(sessions, store, alarm), launcherScope)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()
        val childJob = launcherScope.coroutineContext.job.children.single()

        gate.cancel(CancellationException("cancelled"))
        runCurrent()

        assertTrue(childJob.isCancelled)
        assertTrue(launcherScope.isActive)
        assertTrue(alarm.events.isEmpty())
        launcherScope.cancel()
    }

    @Test
    fun `record runs in the given scope and stops when that scope is cancelled`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var sawCancellation = false
        val sessions = loggedInSession()
        val backing = InMemoryReminderStore(sessions)
        val store = ControlledUpdateReminderStore(backing) { _, _ ->
            try {
                gate.await()
            } catch (e: CancellationException) {
                sawCancellation = true
                throw e
            }
        }
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val launcher = PracticeRecordLauncher(realUseCase(sessions, store, RecordingReminderAlarm()), launcherScope)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()
        val childJob = launcherScope.coroutineContext.job.children.single()

        launcherScope.cancel()
        runCurrent()

        assertTrue(sawCancellation)
        assertTrue(childJob.isCancelled)
    }

    // RecordCoursePractice llama siempre a sync(), que cancela la alarma cuando no hay
    // recordatorios activados; aquí comprobamos que no crea ni toca nada y que no programa alarma.
    @Test
    fun `without a reminder nothing is created and no alarm is scheduled`() = runTest {
        val sessions = loggedInSession()
        val progress = InMemoryProgressStore(sessions).apply { enroll("graphs") }
        val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = progress, enrolled = progress)
        val launcher = PracticeRecordLauncher(kit.recordCoursePractice, this)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        assertNull(kit.reminders.reminder("graphs").first())
        assertTrue(kit.alarm.events.none { it is RecordingReminderAlarm.Scheduled })
    }

    @Test
    fun `with a disabled reminder nothing changes and no alarm is scheduled`() = runTest {
        val sessions = loggedInSession()
        val progress = InMemoryProgressStore(sessions).apply { enroll("graphs") }
        val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = progress, enrolled = progress)
        val disabled = CourseReminder("graphs", enabled = false, state = ReminderState(nextDueAt = dueEarlier), updatedAt = REMINDER_EDITED_AT)
        kit.reminders.update("graphs") { disabled }
        val launcher = PracticeRecordLauncher(kit.recordCoursePractice, this)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        assertEquals(disabled, kit.reminders.reminder("graphs").first())
        assertTrue(kit.alarm.events.none { it is RecordingReminderAlarm.Scheduled })
    }

    // D2: practicar un curso pausado también actualiza el recordatorio, pero la pausa silencia
    // los avisos (no se programa alarma).
    @Test
    fun `practicing a paused course updates the reminder without scheduling an alarm`() = runTest {
        val sessions = loggedInSession()
        val progress = InMemoryProgressStore(sessions).apply {
            enroll("graphs")
            setPause("graphs", EnrollmentPause(true, REMINDER_EDITED_AT))
        }
        val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = progress, enrolled = progress)
        kit.reminders.update("graphs") {
            CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueEarlier), updatedAt = REMINDER_EDITED_AT)
        }
        val launcher = PracticeRecordLauncher(kit.recordCoursePractice, this)

        launcher.record("graphs", ReviewGrade.GOOD)
        runCurrent()

        val updated = kit.reminders.reminder("graphs").first()!!
        assertEquals(tomorrowAt19Madrid, updated.state.nextDueAt)
        assertEquals(reminderTestNow, updated.state.lastReviewedAt)
        assertTrue(kit.alarm.events.none { it is RecordingReminderAlarm.Scheduled })
    }

    // --- Ayudantes ---

    private suspend fun loggedInSession() = InMemorySessionStore().apply { save(session) }

    private fun realUseCase(
        sessions: InMemorySessionStore,
        store: ReminderStore,
        alarm: RecordingReminderAlarm,
    ): RecordCoursePractice {
        val clock = fixedClock(reminderTestNow)
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(sessions), alarm, clock)
        return RecordCoursePractice(store, InMemorySettingsStore(), madridReminderClock(), sync, {}, clock)
    }
}

private class ControlledUpdateReminderStore(
    private val delegate: ReminderStore,
    private val onUpdate: suspend (String, (CourseReminder?) -> CourseReminder?) -> Unit,
) : ReminderStore by delegate {
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        onUpdate(courseId, change)
    }
}
