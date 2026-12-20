package es.ulpgc.pamn.dominio.ui.screens.home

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
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// «Recordatorios de hoy» y «Cursos pausados» en Inicio (docs/tareas/recordatorios.md, paso 7a): HomeViewModel
// combina inscripciones, pausas y recordatorios con el reloj. Tiempo simulado: nada corre hasta runCurrent().
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelRemindersTest {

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

    private val graphs = Course("grafos", "Grafos", listOf(Module("repr", "Representar"), Module("bfs", "BFS", requires = listOf("repr"))))
    private val kotlin = Course("kotlin", "Kotlin desde cero", listOf(Module("vars", "Variables")))

    private val sessions = InMemorySessionStore()
    private val clock = TestClock()
    private val store = InMemoryProgressStore(sessions, clock)
    private val reminders = InMemoryReminderStore(sessions)

    private suspend fun logIn() = sessions.save(
        Session("t", "2099-01-01T00:00:00Z", Account("ana", "Ana Ruiz", "ana@ulpgc.es", "2026-01-01T00:00:00Z")),
    )

    // Un recordatorio que vence `dueIn` después de ahora (negativo: ya venció).
    private suspend fun remind(courseId: String, dueIn: Duration, enabled: Boolean = true) =
        reminders.update(courseId) { CourseReminder(courseId, enabled, ReminderState(nextDueAt = clock.time + dueIn), updatedAt = REMINDER_EDITED_AT) }

    private fun TestScope.opened(gateway: CourseGateway = FakeCourseGateway(listOf(graphs, kotlin))): HomeViewModel {
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()
        return viewModel
    }

    private val HomeViewModel.ui: HomeUiState get() = (state as HomeScreenState.Ready).ui
    private val HomeUiState.dueIds: List<String> get() = dueCourses.map { it.course.id }
    private val HomeUiState.otherIds: List<String> get() = summary.otherCourses.map { it.course.id }

    // Un gateway que no responde hasta que el test lo dice (complete o fail).
    private class SlowGateway : CourseGateway {
        val requested = mutableListOf<String>()
        private val answers = mutableMapOf<String, CompletableDeferred<CourseOutcome>>()
        override suspend fun search(query: CourseQuery, page: Int): SearchOutcome = SearchOutcome.Unreachable
        override suspend fun course(id: String): CourseOutcome {
            requested += id
            return answers.getOrPut(id) { CompletableDeferred() }.await().also { answers.remove(id) }
        }
        fun complete(course: Course) = answer(course.id, CourseOutcome.Found(course))
        fun fail(id: String) = answer(id, CourseOutcome.Unreachable)
        private fun answer(id: String, outcome: CourseOutcome) = answers.getOrPut(id) { CompletableDeferred() }.complete(outcome)
    }

    // ── Qué cursos salen en «Recordatorios de hoy» ──

    @Test
    fun the_due_courses_come_from_the_most_overdue_to_the_most_recent() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        remind("grafos", -1.hours)
        remind("kotlin", -2.days)

        assertEquals(listOf("kotlin", "grafos"), opened().ui.dueIds)
    }

    @Test
    fun a_reminder_due_exactly_now_is_due() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", Duration.ZERO)

        assertEquals(listOf("grafos"), opened().ui.dueIds)
    }

    @Test
    fun a_future_reminder_is_not_due() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 1.hours)

        assertTrue(opened().ui.dueCourses.isEmpty())
    }

    @Test
    fun a_disabled_reminder_is_not_due() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", -1.days, enabled = false)

        assertTrue(opened().ui.dueCourses.isEmpty())
    }

    @Test
    fun a_paused_course_is_not_due() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", -1.days)
        store.setPause("grafos", EnrollmentPause(true, REMINDER_EDITED_AT))

        assertTrue(opened().ui.dueCourses.isEmpty())
    }

    // Los almacenes de memoria no borran el recordatorio con la baja (Room sí): Inicio lo ignora sin romperse.
    @Test
    fun a_reminder_of_a_course_without_enrollment_is_ignored() = runTest {
        logIn()
        store.enroll("grafos")
        remind("kotlin", -1.days)

        val ui = opened().ui
        assertTrue(ui.dueCourses.isEmpty())
        assertEquals(0, ui.unavailable)
    }

    // ── Un curso vencido sigue en el resto de Inicio ──

    @Test
    fun a_due_course_stays_in_continue_and_in_your_courses() = runTest {
        logIn()
        store.enroll("grafos")
        clock.time += 1.hours
        store.enroll("kotlin")
        remind("grafos", -1.days)
        remind("kotlin", -1.hours)

        val ui = opened().ui

        assertEquals(listOf("grafos", "kotlin"), ui.dueIds)
        assertEquals("kotlin", ui.summary.continueWith?.course?.id)
        assertEquals(listOf("grafos"), ui.otherIds)
    }

    @Test
    fun a_finished_course_can_be_due() = runTest {
        logIn()
        store.enroll("kotlin")
        store.markMastered("kotlin", "vars")
        remind("kotlin", -1.hours)

        val ui = opened().ui

        assertEquals(listOf("kotlin"), ui.dueIds)
        assertTrue(ui.dueCourses.single().isFinished)
        assertNull(ui.summary.continueWith)
    }

    @Test
    fun a_due_course_that_could_not_be_loaded_is_left_out_and_counted() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        remind("grafos", -1.days)
        remind("kotlin", -1.hours)
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (id == "kotlin") CourseOutcome.Found(kotlin) else CourseOutcome.Unreachable })

        val ui = opened(gateway).ui

        assertEquals(listOf("kotlin"), ui.dueIds)
        assertEquals(1, ui.unavailable)
    }

    // ── Reacciona a practicar y a pausar ──

    @Test
    fun practicing_a_course_removes_only_that_one() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        remind("grafos", -1.days)
        remind("kotlin", -1.hours)
        val gateway = FakeCourseGateway(listOf(graphs, kotlin))
        val viewModel = opened(gateway)

        remind("grafos", 3.days)
        runCurrent()

        assertEquals(listOf("kotlin"), viewModel.ui.dueIds)
        assertEquals(listOf("grafos", "kotlin"), gateway.requestedCourses.sorted())
    }

    @Test
    fun pausing_moves_a_course_to_paused_and_resuming_brings_it_back() = runTest {
        logIn()
        store.enroll("grafos")
        clock.time += 1.hours
        store.enroll("kotlin")
        remind("grafos", -1.days)
        remind("kotlin", -1.hours)
        val viewModel = opened()

        store.setPause("kotlin", EnrollmentPause(true, REMINDER_EDITED_AT))
        runCurrent()

        var ui = viewModel.ui
        assertEquals(listOf("kotlin"), ui.summary.pausedCourses.map { it.course.id })
        assertEquals(listOf("grafos"), ui.dueIds)
        assertEquals("grafos", ui.summary.continueWith?.course?.id)
        assertTrue(ui.otherIds.isEmpty())

        store.setPause("kotlin", EnrollmentPause(false, REMINDER_EDITED_AT))
        runCurrent()

        ui = viewModel.ui
        assertTrue(ui.summary.pausedCourses.isEmpty())
        assertEquals(listOf("grafos", "kotlin"), ui.dueIds)
        assertEquals("kotlin", ui.summary.continueWith?.course?.id)
        assertEquals(listOf("grafos"), ui.otherIds)
    }

    @Test
    fun with_every_course_paused_the_home_is_not_empty_and_has_no_continue() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        store.setPause("grafos", EnrollmentPause(true, REMINDER_EDITED_AT))
        store.setPause("kotlin", EnrollmentPause(true, REMINDER_EDITED_AT))

        val ui = opened().ui

        assertEquals(false, ui.isEmpty)
        assertNull(ui.summary.continueWith)
        assertEquals(2, ui.summary.pausedCourses.size)
    }

    // ── Descargas ──

    // Pausar no vuelve a pedir lo que ya está descargado.
    @Test
    fun pausing_does_not_download_the_courses_again() = runTest {
        logIn()
        store.enroll("grafos")
        val gateway = FakeCourseGateway(listOf(graphs))
        val viewModel = opened(gateway)

        store.setPause("grafos", EnrollmentPause(true, REMINDER_EDITED_AT))
        runCurrent()

        assertEquals(1, viewModel.ui.summary.pausedCourses.size)
        assertEquals(listOf("grafos"), gateway.requestedCourses)
    }

    // El que falló se vuelve a pedir con cada cambio de los almacenes, también al pausar (puede que ya haya red).
    @Test
    fun a_course_that_failed_is_asked_again_when_pausing_another() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        var online = false
        val gateway = FakeCourseGateway(
            courseAnswer = { id ->
                when {
                    id == "kotlin" -> CourseOutcome.Found(kotlin)
                    online -> CourseOutcome.Found(graphs)
                    else -> CourseOutcome.Unreachable
                }
            },
        )
        val viewModel = opened(gateway)
        assertEquals(1, viewModel.ui.unavailable)

        online = true
        store.setPause("kotlin", EnrollmentPause(true, REMINDER_EDITED_AT))
        runCurrent()

        assertEquals(0, viewModel.ui.unavailable)
        assertEquals(2, viewModel.ui.summary.courses.size)
        assertEquals(2, gateway.requestedCourses.count { it == "grafos" })
        assertEquals(1, gateway.requestedCourses.count { it == "kotlin" })
    }

    // Se pausa un curso mientras aún se descargan: al terminar sale en pausados y en ninguna otra sección.
    @Test
    fun a_course_paused_while_downloading_ends_up_only_in_paused() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        remind("grafos", -1.days)
        remind("kotlin", -1.hours)
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        store.setPause("kotlin", EnrollmentPause(true, REMINDER_EDITED_AT))
        runCurrent()
        gateway.complete(graphs)
        gateway.complete(kotlin)
        runCurrent()

        val ui = viewModel.ui
        assertEquals(listOf("kotlin"), ui.summary.pausedCourses.map { it.course.id })
        assertEquals(listOf("grafos"), ui.dueIds)
        assertEquals("grafos", ui.summary.continueWith?.course?.id)
        assertTrue(ui.otherIds.isEmpty())
    }

    // ── Al volver a Inicio (onResume) ──

    // Un recordatorio puede vencer con Inicio abierto sin que cambie ningún almacén: se ve al volver, no antes.
    @Test
    fun a_reminder_that_comes_due_while_home_is_open_appears_on_resume() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 1.hours)
        val viewModel = opened()
        assertTrue(viewModel.ui.dueCourses.isEmpty())

        clock.time += 2.hours
        runCurrent()
        assertTrue(viewModel.ui.dueCourses.isEmpty())

        viewModel.onResume()
        runCurrent()

        assertEquals(listOf("grafos"), viewModel.ui.dueIds)
    }

    @Test
    fun resuming_does_not_download_even_the_courses_that_failed() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (id == "kotlin") CourseOutcome.Found(kotlin) else CourseOutcome.Unreachable })
        val viewModel = opened(gateway)
        val requested = gateway.requestedCourses

        viewModel.onResume()
        runCurrent()

        assertEquals(requested, gateway.requestedCourses)
        assertEquals(1, viewModel.ui.unavailable)
    }

    @Test
    fun resuming_before_the_courses_load_changes_nothing_and_downloads_nothing() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", -1.hours)
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()

        viewModel.onResume()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)
        assertEquals(listOf("grafos"), gateway.requested)

        gateway.complete(graphs)
        runCurrent()
        assertEquals(listOf("grafos"), viewModel.ui.dueIds)
    }

    // Volver con la pantalla ya en Ready y otra descarga en curso: se recalcula con lo que hay, sin pedir nada.
    @Test
    fun resuming_with_a_download_in_progress_recalculates_what_is_loaded() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", 1.hours)
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()
        gateway.complete(graphs)
        runCurrent()
        assertTrue(viewModel.ui.dueCourses.isEmpty())

        store.enroll("kotlin")
        runCurrent()
        clock.time += 2.hours
        viewModel.onResume()
        runCurrent()

        var ui = viewModel.ui
        assertEquals(listOf("grafos"), ui.dueIds)
        assertEquals(listOf("grafos"), ui.summary.courses.map { it.course.id })
        assertEquals(0, ui.unavailable)
        assertEquals(listOf("grafos", "kotlin"), gateway.requested)

        gateway.complete(kotlin)
        runCurrent()

        ui = viewModel.ui
        assertEquals(setOf("grafos", "kotlin"), ui.summary.courses.map { it.course.id }.toSet())
        assertEquals(listOf("grafos"), ui.dueIds)
    }

    // ── Interacción entre «Reintentar», pausados y recordatorios ──

    // Con solo un curso pausado cargado, Inicio ya enseña cursos: al reintentar el otro no se borra la pantalla.
    @Test
    fun retrying_with_only_paused_courses_loaded_keeps_them_while_downloading() = runTest {
        logIn()
        store.enroll("grafos")
        store.enroll("kotlin")
        store.setPause("grafos", EnrollmentPause(true, REMINDER_EDITED_AT))
        remind("kotlin", -1.hours)
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()
        gateway.complete(graphs)
        gateway.fail("kotlin")
        runCurrent()
        assertEquals(false, viewModel.ui.nothingLoaded)
        assertEquals(listOf("grafos"), viewModel.ui.summary.pausedCourses.map { it.course.id })
        assertEquals(1, viewModel.ui.unavailable)

        viewModel.onRetry()
        runCurrent()
        assertEquals(listOf("grafos"), viewModel.ui.summary.pausedCourses.map { it.course.id })
        assertEquals(1, viewModel.ui.unavailable)

        gateway.complete(kotlin)
        runCurrent()
        assertEquals(0, viewModel.ui.unavailable)
        assertEquals(listOf("kotlin"), viewModel.ui.dueIds)
        assertEquals(listOf("grafos"), viewModel.ui.summary.pausedCourses.map { it.course.id })
    }

    // Si un curso vencido no se pudo cargar (nothingLoaded), reintentar enseña carga y al llegar sale en vencidos.
    @Test
    fun retrying_downloads_a_due_course_that_failed_and_shows_it_in_reminders() = runTest {
        logIn()
        store.enroll("grafos")
        remind("grafos", -1.hours)
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, reminders, gateway, clock)
        runCurrent()
        gateway.fail("grafos")
        runCurrent()
        assertTrue(viewModel.ui.nothingLoaded)
        assertTrue(viewModel.ui.dueCourses.isEmpty())

        viewModel.onRetry()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        gateway.complete(graphs)
        runCurrent()
        assertEquals(false, viewModel.ui.nothingLoaded)
        assertEquals(listOf("grafos"), viewModel.ui.dueIds)
    }
}
