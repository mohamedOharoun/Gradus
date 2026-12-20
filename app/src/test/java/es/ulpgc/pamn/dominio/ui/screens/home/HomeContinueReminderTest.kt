package es.ulpgc.pamn.dominio.ui.screens.home

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// Recordatorio del curso en «Continúa donde lo dejaste» (docs/tareas/mejoras-recordatorios.md, paso 2):
// estado en HomeUiState y función pura continueReminderOf.
@OptIn(ExperimentalCoroutinesApi::class)
class HomeContinueReminderTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class TestClock(var time: Instant = Instant.parse("2026-12-16T10:00:00Z")) : Clock {
        override fun now(): Instant = time
    }

    private val graphs = Course(
        "grafos",
        "Grafos",
        listOf(Module("repr", "Representar"), Module("bfs", "BFS", requires = listOf("repr"))),
    )
    private val kotlin = Course("kotlin", "Kotlin desde cero", listOf(Module("vars", "Variables")))

    private val sessions = InMemorySessionStore()
    private val clock = TestClock()
    private val store = InMemoryProgressStore(sessions, clock)
    private val reminders = InMemoryReminderStore(sessions)

    private suspend fun logIn() = sessions.save(
        Session("t", "2099-01-01T00:00:00Z", Account("ana", "Ana Ruiz", "ana@ulpgc.es", "2026-01-01T00:00:00Z")),
    )

    private suspend fun remind(courseId: String, dueIn: Duration, enabled: Boolean = true) =
        reminders.update(courseId) { CourseReminder(courseId, enabled, ReminderState(nextDueAt = clock.time + dueIn), updatedAt = REMINDER_EDITED_AT) }

    private fun TestScope.opened(): HomeViewModel {
        val viewModel = HomeViewModel(sessions, store, store, reminders, FakeCourseGateway(listOf(graphs, kotlin)), clock)
        runCurrent()
        return viewModel
    }

    private val HomeViewModel.ui: HomeUiState get() = (state as HomeScreenState.Ready).ui

    @Test
    fun `continue course with next reminder today exposes next status`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 8.hours)

        assertEquals(
            ContinueReminder(CourseReminderStatus.Next(clock.time + 8.hours), clock.time),
            opened().ui.continueReminder,
        )
    }

    @Test
    fun `continue course with next reminder tomorrow exposes next status`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 1.days)

        assertEquals(
            ContinueReminder(CourseReminderStatus.Next(clock.time + 1.days), clock.time),
            opened().ui.continueReminder,
        )
    }

    @Test
    fun `continue course with next reminder on another date exposes next status`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 5.days)

        assertEquals(
            ContinueReminder(CourseReminderStatus.Next(clock.time + 5.days), clock.time),
            opened().ui.continueReminder,
        )
    }

    @Test
    fun `continue course with due reminder exposes due status`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", -2.hours)

        assertEquals(
            ContinueReminder(CourseReminderStatus.Due, clock.time),
            opened().ui.continueReminder,
        )
    }

    @Test
    fun `continue course due exactly now exposes due status`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", Duration.ZERO)

        assertEquals(
            ContinueReminder(CourseReminderStatus.Due, clock.time),
            opened().ui.continueReminder,
        )
    }

    @Test
    fun `disabled reminder leaves continue reminder null`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 3.hours, enabled = false)

        assertNull(opened().ui.continueReminder)
    }

    @Test
    fun `course without reminder leaves continue reminder null`() = runTest {
        logIn()
        store.enroll("grafos")

        assertNull(opened().ui.continueReminder)
    }

    @Test
    fun `reminder of another course does not appear in continue`() = runTest {
        logIn()
        store.enroll("kotlin")
        clock.time += 1.hours
        store.enroll("grafos")
        remind("kotlin", 2.hours)

        val ui = opened().ui
        assertEquals("grafos", ui.summary.continueWith?.course?.id)
        assertNull(ui.continueReminder)
    }

    @Test
    fun `muted reminder returns null`() {
        val now = clock.time
        val reminder = CourseReminder("grafos", enabled = true, state = ReminderState(nextDueAt = now + 2.hours), updatedAt = REMINDER_EDITED_AT)

        assertNull(continueReminderOf("grafos", listOf(reminder), pausedCourseIds = setOf("grafos"), now = now))
    }

    @Test
    fun `without continue course reminder is null`() = runTest {
        logIn()
        store.enroll("grafos")
        store.setPause("grafos", EnrollmentPause(true, REMINDER_EDITED_AT))
        remind("grafos", 2.hours)

        val ui = opened().ui
        assertNull(ui.summary.continueWith)
        assertNull(ui.continueReminder)
    }

    @Test
    fun `next reminder becomes due on resume`() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 2.hours)
        val viewModel = opened()
        assertEquals(
            ContinueReminder(CourseReminderStatus.Next(clock.time + 2.hours), clock.time),
            viewModel.ui.continueReminder,
        )

        clock.time += 3.hours
        viewModel.onResume()
        runCurrent()

        assertEquals(ContinueReminder(CourseReminderStatus.Due, clock.time), viewModel.ui.continueReminder)
    }
}
