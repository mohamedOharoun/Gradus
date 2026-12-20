package es.ulpgc.pamn.dominio.ui.screens.course

import androidx.lifecycle.viewmodel.MutableCreationExtras
import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.CourseOutcome
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.SearchOutcome
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.notes.InMemoryNotesStore
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// Píldora de estado en la cabecera del camino (docs/tareas/mejoras-recordatorios.md, paso 3):
// CourseViewModel combina pausa, recordatorio y reloj, y onResume() recalcula el vencimiento.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseViewModelReminderTest {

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

    private class PendingGateway : CourseGateway {
        var requests = 0
        val answer = CompletableDeferred<CourseOutcome>()
        override suspend fun search(query: CourseQuery, page: Int): SearchOutcome = SearchOutcome.Unreachable
        override suspend fun course(id: String): CourseOutcome {
            requests++
            return answer.await()
        }
    }

    private val graphs = Course(
        "grafos",
        "Grafos",
        listOf(Module("repr", "Representar"), Module("bfs", "BFS", requires = listOf("repr"))),
    )
    private val sessions = InMemorySessionStore()
    private val clock = TestClock()
    private val store = InMemoryProgressStore(sessions, clock)
    private val reminders = InMemoryReminderStore(sessions)
    private val notes = InMemoryNotesStore()

    private suspend fun logInAndEnroll(courseId: String = graphs.id) {
        sessions.save(
            Session("t", "2099-01-01T00:00:00Z", Account("ana", "Ana Ruiz", "ana@ulpgc.es", "2026-01-01T00:00:00Z")),
        )
        store.enroll(courseId)
    }

    private suspend fun remind(courseId: String, dueIn: Duration, enabled: Boolean = true) =
        reminders.update(courseId) {
            CourseReminder(courseId, enabled, ReminderState(nextDueAt = clock.time + dueIn), updatedAt = REMINDER_EDITED_AT)
        }

    private fun TestScope.opened(gateway: CourseGateway = FakeCourseGateway(listOf(graphs))): CourseViewModel {
        val viewModel = CourseViewModel(graphs.id, gateway, store, store, notes, store, reminders, clock)
        runCurrent()
        return viewModel
    }

    private val CourseViewModel.ui: CourseUiState get() = (state as CourseScreenState.Ready).ui

    // ── Arranque y estados iniciales ──

    @Test
    fun `course without reminder or pause reaches ready with no pill`() = runTest {
        logInAndEnroll()
        val viewModel = opened()
        assertTrue(viewModel.state is CourseScreenState.Ready)
        assertNull(viewModel.ui.headerPill)
    }

    @Test
    fun `next reminder today shows next pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 9.hours)
        val ui = opened().ui
        assertEquals(CourseHeaderPill.Next(at = clock.time + 9.hours, now = clock.time), ui.headerPill)
    }

    @Test
    fun `next reminder tomorrow shows next pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 1.days + 9.hours)
        val ui = opened().ui
        assertEquals(CourseHeaderPill.Next(at = clock.time + 1.days + 9.hours, now = clock.time), ui.headerPill)
    }

    @Test
    fun `next reminder on another date shows next pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 6.days)
        val ui = opened().ui
        assertEquals(CourseHeaderPill.Next(at = clock.time + 6.days, now = clock.time), ui.headerPill)
    }

    @Test
    fun `due reminder shows due pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = (-2).hours)
        assertEquals(CourseHeaderPill.Due, opened().ui.headerPill)
    }

    @Test
    fun `reminder due exactly at now is due`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = Duration.ZERO)
        assertEquals(CourseHeaderPill.Due, opened().ui.headerPill)
    }

    @Test
    fun `disabled reminder and not paused shows no pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 3.hours, enabled = false)
        assertNull(opened().ui.headerPill)
    }

    // ── Prioridad de la pausa ──

    @Test
    fun `paused course with active reminder shows paused pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 3.hours, enabled = true)
        store.setPause(graphs.id, EnrollmentPause(true, REMINDER_EDITED_AT))
        assertEquals(CourseHeaderPill.Paused, opened().ui.headerPill)
    }

    @Test
    fun `paused course without reminder shows paused pill`() = runTest {
        logInAndEnroll()
        store.setPause(graphs.id, EnrollmentPause(true, REMINDER_EDITED_AT))
        assertEquals(CourseHeaderPill.Paused, opened().ui.headerPill)
    }

    @Test
    fun `paused course with disabled reminder shows paused pill`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = (-1).hours, enabled = false)
        store.setPause(graphs.id, EnrollmentPause(true, REMINDER_EDITED_AT))
        assertEquals(CourseHeaderPill.Paused, opened().ui.headerPill)
    }

    // ── Aislamiento por curso ──

    @Test
    fun `reminder of another course never appears`() = runTest {
        logInAndEnroll()
        store.enroll("kotlin")
        remind("kotlin", dueIn = (-1).hours)
        assertNull(opened().ui.headerPill)
    }

    @Test
    fun `pure function ignores reminder of another course`() {
        val other = CourseReminder("kotlin", enabled = true, state = ReminderState(nextDueAt = clock.time + 1.hours), updatedAt = REMINDER_EDITED_AT)
        assertNull(courseHeaderPillOf("grafos", other, paused = false, now = clock.time))
    }

    // ── onResume y cambios en los almacenes ──

    @Test
    fun `onResume turns next into due when clock advances`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 2.hours)
        val viewModel = opened()
        assertEquals(CourseHeaderPill.Next(clock.time + 2.hours, clock.time), viewModel.ui.headerPill)

        clock.time += 2.hours + 1.minutes
        viewModel.onResume()
        assertEquals(CourseHeaderPill.Due, viewModel.ui.headerPill)
    }

    @Test
    fun `onResume does nothing and does not redownload while loading`() = runTest {
        logInAndEnroll()
        val gateway = PendingGateway()
        val viewModel = opened(gateway)
        assertEquals(CourseScreenState.Loading, viewModel.state)

        viewModel.onResume()
        runCurrent()
        assertEquals(CourseScreenState.Loading, viewModel.state)
        assertEquals(1, gateway.requests)
    }

    @Test
    fun `pausing and resuming updates the pill and keeps sheet and notice`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 4.hours)
        val viewModel = opened()
        viewModel.onModuleClick("repr")
        viewModel.onModuleClick("bfs")
        assertEquals("repr", viewModel.ui.sheet)
        assertTrue(viewModel.ui.notice is CourseNotice.Locked)

        store.setPause(graphs.id, EnrollmentPause(true, REMINDER_EDITED_AT))
        runCurrent()
        assertEquals(CourseHeaderPill.Paused, viewModel.ui.headerPill)
        assertEquals("repr", viewModel.ui.sheet)
        assertTrue(viewModel.ui.notice is CourseNotice.Locked)

        store.setPause(graphs.id, EnrollmentPause(false, REMINDER_EDITED_AT))
        runCurrent()
        assertEquals(CourseHeaderPill.Next(clock.time + 4.hours, clock.time), viewModel.ui.headerPill)
    }

    @Test
    fun `enabling and disabling a reminder updates the pill`() = runTest {
        logInAndEnroll()
        val viewModel = opened()
        assertNull(viewModel.ui.headerPill)

        remind(graphs.id, dueIn = 5.hours, enabled = true)
        runCurrent()
        assertEquals(CourseHeaderPill.Next(clock.time + 5.hours, clock.time), viewModel.ui.headerPill)

        remind(graphs.id, dueIn = 5.hours, enabled = false)
        runCurrent()
        assertNull(viewModel.ui.headerPill)
    }

    @Test
    fun `factory wires pauses reminders and clock`() = runTest {
        logInAndEnroll()
        remind(graphs.id, dueIn = 1.hours, enabled = true)
        val viewModel = CourseViewModel.factory(
            courseId = graphs.id,
            gateway = FakeCourseGateway(listOf(graphs)),
            progress = store,
            enrollment = store,
            notes = notes,
            pauses = store,
            reminders = reminders,
            clock = clock,
        ).create(CourseViewModel::class.java, MutableCreationExtras())
        runCurrent()
        assertEquals(CourseHeaderPill.Next(clock.time + 1.hours, clock.time), viewModel.ui.headerPill)

        clock.time += 1.hours
        viewModel.onResume()
        assertEquals(CourseHeaderPill.Due, viewModel.ui.headerPill)
    }
}
