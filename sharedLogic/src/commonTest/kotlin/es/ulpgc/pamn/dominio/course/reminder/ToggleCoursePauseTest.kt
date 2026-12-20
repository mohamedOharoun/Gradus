package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

// ToggleCoursePause: la pausa solo silencia avisos (recordatorios.md, D6). Activar a START deja
// «grafos» el 26-11 a las 19:00; «arboles», activado un día después, el 27-11.
class ToggleCoursePauseTest {

    private val grafosDue = at("2026-11-26T19:00:00Z")
    private val arbolesDue = at("2026-11-27T19:00:00Z")

    private suspend fun twoReminders(): ReminderFixture {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles")
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.clock.time += 1.days
        fixture.toggle.setEnabled("arboles", enabled = true)
        fixture.clock.time -= 1.days
        return fixture
    }

    @Test
    fun `pausing the only course removes the alarm`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
        assertEquals(true, fixture.progress.store.paused("grafos").first())
    }

    @Test
    fun `pausing moves the alarm to the next course`() = runTest {
        val fixture = twoReminders()
        assertEquals(AlarmCall.Scheduled(grafosDue), fixture.alarm.last)

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(AlarmCall.Scheduled(arbolesDue), fixture.alarm.last)
    }

    @Test
    fun `resuming brings the alarm back`() = runTest {
        val fixture = twoReminders()
        fixture.pause.setPaused("grafos", paused = true)

        fixture.pause.setPaused("grafos", paused = false)

        assertEquals(AlarmCall.Scheduled(grafosDue), fixture.alarm.last)
    }

    @Test
    fun `pausing does not change the reminder`() = runTest {
        val fixture = twoReminders()
        val before = fixture.reminders()

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(before, fixture.reminders())
    }

    @Test
    fun `resuming a due course schedules nothing but lists it as due again`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.toggle.setEnabled("grafos", enabled = true)
        fixture.pause.setPaused("grafos", paused = true)
        fixture.clock.time = grafosDue + 1.days
        val paused = fixture.progress.store.pausedCourseIds().first()
        assertEquals(emptyList(), dueReminders(fixture.reminders(), paused, fixture.clock.now()))

        fixture.pause.setPaused("grafos", paused = false)

        assertEquals(AlarmCall.Cancelled, fixture.alarm.last)
        val resumed = fixture.progress.store.pausedCourseIds().first()
        assertEquals(fixture.reminders(), dueReminders(fixture.reminders(), resumed, fixture.clock.now()))
    }

    @Test
    fun `without session throws and does not touch the alarm`() = runTest {
        val fixture = ReminderFixture()

        assertFailsWith<IllegalStateException> { fixture.pause.setPaused("grafos", paused = true) }
        assertEquals(emptyList(), fixture.alarm.calls)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `pausing sets updatedAt truncated to microseconds and triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.clock.time = at("2026-11-25T10:00:00.123456789Z")

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(
            EnrollmentPause(paused = true, updatedAt = at("2026-11-25T10:00:00.123456Z")),
            fixture.progress.store.progressOf("ana").courses.getValue("grafos").pause,
        )
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `resuming sets updatedAt truncated to microseconds and triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.pause.setPaused("grafos", paused = true)
        fixture.progressSync.reset()
        fixture.clock.time = at("2026-11-25T11:00:00.654321999Z")

        fixture.pause.setPaused("grafos", paused = false)

        assertEquals(
            EnrollmentPause(paused = false, updatedAt = at("2026-11-25T11:00:00.654321Z")),
            fixture.progress.store.progressOf("ana").courses.getValue("grafos").pause,
        )
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `pausing twice neither overwrites updatedAt nor triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.pause.setPaused("grafos", paused = true)
        val first = fixture.progress.store.progressOf("ana").courses.getValue("grafos").pause
        fixture.progressSync.reset()
        fixture.clock.time += 5.minutes

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(first, fixture.progress.store.progressOf("ana").courses.getValue("grafos").pause)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `resuming a course never paused neither writes nor triggers sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.pause.setPaused("grafos", paused = false)

        assertNull(fixture.progress.store.progressOf("ana").courses.getValue("grafos").pause)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `pausing a course not enrolled neither writes nor triggers sync`() = runTest {
        val fixture = ReminderFixture()
        fixture.progress.loggedInAsAna()

        fixture.pause.setPaused("grafos", paused = true)

        assertEquals(0, fixture.progressSync.calls)
    }
}
