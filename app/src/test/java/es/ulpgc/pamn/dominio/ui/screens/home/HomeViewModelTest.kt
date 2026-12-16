package es.ulpgc.pamn.dominio.ui.screens.home

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseOutcome
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.SearchOutcome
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
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// La pantalla Inicio (docs/tareas/inicio.md, paso 3): junta la sesión, las inscripciones y cada curso.
// Tiempo simulado: nada corre hasta runCurrent().
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class TestClock(var time: Instant = Instant.parse("2026-11-28T10:00:00Z")) : Clock {
        override fun now(): Instant = time
    }

    private val graphs = Course("grafos", "Grafos", listOf(Module("repr", "Representar"), Module("bfs", "BFS", requires = listOf("repr"))))
    private val kotlin = Course("kotlin", "Kotlin desde cero", listOf(Module("vars", "Variables")))

    private val sessions = InMemorySessionStore()
    private val clock = TestClock()
    private val store = InMemoryProgressStore(sessions, clock)

    private suspend fun logInAs(name: String) = sessions.save(
        Session("t", "2099-01-01T00:00:00Z", Account("ana", name, "ana@ulpgc.es", "2026-01-01T00:00:00Z")),
    )

    private fun TestScope.opened(gateway: FakeCourseGateway = FakeCourseGateway(listOf(graphs, kotlin))): HomeViewModel {
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()
        return viewModel
    }

    private val HomeViewModel.ui: HomeUiState get() = (state as HomeScreenState.Ready).ui

    // ── Al abrir ──

    @Test
    fun it_is_loading_until_it_knows_the_courses() = runTest {
        logInAs("Ana Ruiz")
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), FakeCourseGateway(), clock)
        assertEquals(HomeScreenState.Loading, viewModel.state)
    }

    @Test
    fun the_header_greets_with_the_first_name_and_shows_the_initials() = runTest {
        logInAs("Ana Ruiz")
        val ui = opened().ui
        assertEquals("Ana", ui.name)
        assertEquals("AR", ui.initials)
    }

    @Test
    fun without_enrollments_there_are_no_courses() = runTest {
        logInAs("Ana Ruiz")
        val ui = opened().ui
        assertTrue(ui.summary.courses.isEmpty())
        assertNull(ui.summary.continueWith)
    }

    // Sin sesión (no debería pasar en Inicio), no se rompe: sin nombre y sin cursos.
    @Test
    fun without_a_session_there_is_no_name_and_no_courses() = runTest {
        val ui = opened().ui
        assertNull(ui.name)
        assertTrue(ui.summary.courses.isEmpty())
    }

    // ── Los cursos ──

    @Test
    fun the_enrolled_courses_are_shown_most_recent_first() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        clock.time += 1.hours
        store.enroll("kotlin")

        val ui = opened().ui

        assertEquals(listOf("kotlin", "grafos"), ui.summary.courses.map { it.course.id })
        assertEquals("kotlin", ui.summary.continueWith?.course?.id)
    }

    // Al volver de estudiar, Inicio ya lo sabe: escucha el almacén.
    @Test
    fun mastering_a_module_updates_its_course() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val viewModel = opened()

        store.markMastered("grafos", "repr")
        runCurrent()

        val course = viewModel.ui.summary.courses.single()
        assertEquals(50, course.percent)
        assertEquals("bfs", course.next?.id)
    }

    @Test
    fun enrolling_in_a_course_adds_it() = runTest {
        logInAs("Ana Ruiz")
        val viewModel = opened()

        store.enroll("kotlin")
        runCurrent()

        assertEquals(listOf("kotlin"), viewModel.ui.summary.courses.map { it.course.id })
    }

    // Un cambio de progreso no vuelve a descargar los cursos que ya tiene.
    @Test
    fun a_course_is_downloaded_only_once() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = FakeCourseGateway(listOf(graphs))
        opened(gateway)

        store.markMastered("grafos", "repr")
        runCurrent()

        assertEquals(listOf("grafos"), gateway.requestedCourses)
    }

    // ── Cursos que no se pueden cargar ──

    // Un curso que no se puede descargar (y sin copia) se queda fuera; los demás se ven.
    @Test
    fun a_course_that_cannot_be_loaded_is_left_out_and_counted() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (id == "grafos") CourseOutcome.Found(graphs) else CourseOutcome.Unreachable })

        val ui = opened(gateway).ui

        assertEquals(listOf("grafos"), ui.summary.courses.map { it.course.id })
        assertEquals(1, ui.unavailable)
    }

    // El que falló se vuelve a pedir en el siguiente cambio (puede que ya haya red).
    @Test
    fun a_course_that_failed_is_asked_again_on_the_next_change() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        var online = false
        val byId = mapOf("grafos" to graphs, "kotlin" to kotlin)
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (online) CourseOutcome.Found(byId.getValue(id)) else CourseOutcome.Unreachable })
        val viewModel = opened(gateway)
        assertEquals(1, viewModel.ui.unavailable)

        online = true
        store.enroll("kotlin")
        runCurrent()

        assertEquals(setOf("grafos", "kotlin"), viewModel.ui.summary.courses.map { it.course.id }.toSet())
        assertEquals(0, viewModel.ui.unavailable)
        assertEquals(listOf("grafos", "grafos", "kotlin"), gateway.requestedCourses.sorted())
    }

    // ── Descargas lentas ──

    // Un gateway que no responde hasta que el test lo dice (complete o fail): así se ve qué pasa mientras
    // tanto. Cada respuesta vale para una petición: la siguiente vez que se pida ese curso, vuelve a esperar.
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

    // Se piden todos a la vez: el segundo se pide antes de que responda el primero.
    @Test
    fun the_courses_are_downloaded_at_the_same_time() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()

        assertEquals(setOf("grafos", "kotlin"), gateway.requested.toSet())
        assertEquals(HomeScreenState.Loading, viewModel.state)

        gateway.complete(graphs)
        gateway.complete(kotlin)
        runCurrent()
        assertEquals(2, viewModel.ui.summary.courses.size)
    }

    // Un cambio en mitad de una descarga: se deja esa y se empieza con la lista nueva (collectLatest), así
    // que se pinta lo último y no una lista vieja.
    @Test
    fun a_change_while_downloading_shows_the_latest_list() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()

        store.enroll("kotlin")
        runCurrent()
        gateway.complete(graphs)
        gateway.complete(kotlin)
        runCurrent()

        assertEquals(setOf("grafos", "kotlin"), viewModel.ui.summary.courses.map { it.course.id }.toSet())
        assertEquals(0, viewModel.ui.unavailable)
    }

    // ── Reintentar (servidor caído) ──

    // «Reintentar» vuelve a pedir los que fallaron, sin esperar a un cambio de progreso.
    @Test
    fun retrying_downloads_the_courses_that_failed() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        var online = false
        val gateway = FakeCourseGateway(courseAnswer = { if (online) CourseOutcome.Found(graphs) else CourseOutcome.Unreachable })
        val viewModel = opened(gateway)
        assertEquals(1, viewModel.ui.unavailable)

        online = true
        viewModel.onRetry()
        runCurrent()

        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
        assertEquals(0, viewModel.ui.unavailable)
    }

    // Solo pide los que faltan: los ya descargados no se vuelven a pedir.
    @Test
    fun retrying_asks_only_for_the_missing_courses() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (id == "grafos") CourseOutcome.Found(graphs) else CourseOutcome.Unreachable })
        val viewModel = opened(gateway)

        viewModel.onRetry()
        runCurrent()

        assertEquals(listOf("grafos", "kotlin", "kotlin"), gateway.requestedCourses.sorted())
        assertEquals(1, viewModel.ui.unavailable)
    }

    // Con todo cargado, reintentar no pide nada.
    @Test
    fun retrying_with_every_course_loaded_asks_for_nothing() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = FakeCourseGateway(listOf(graphs))
        val viewModel = opened(gateway)

        viewModel.onRetry()
        runCurrent()

        assertEquals(listOf("grafos"), gateway.requestedCourses)
        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
    }

    // Sin ningún curso en pantalla, mientras se reintenta sale la carga (como al abrir).
    @Test
    fun retrying_without_any_course_shows_loading() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()
        gateway.fail("grafos")
        runCurrent()
        assertEquals(1, viewModel.ui.unavailable)

        viewModel.onRetry()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        gateway.complete(graphs)
        runCurrent()
        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
    }

    // Con cursos en pantalla, se quedan mientras se reintenta: no se cambian por la carga.
    @Test
    fun retrying_with_courses_keeps_them_while_downloading() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()
        gateway.complete(graphs)
        gateway.fail("kotlin")
        runCurrent()

        viewModel.onRetry()
        runCurrent()
        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
        assertEquals(1, viewModel.ui.unavailable)

        gateway.complete(kotlin)
        runCurrent()
        assertEquals(setOf("grafos", "kotlin"), viewModel.ui.summary.courses.map { it.course.id }.toSet())
        assertEquals(0, viewModel.ui.unavailable)
    }

    // Dos toques seguidos: el segundo deja el primero (collectLatest) y el curso sale una sola vez.
    @Test
    fun two_retries_in_a_row_show_each_course_once() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()
        gateway.fail("grafos")
        runCurrent()

        viewModel.onRetry()
        runCurrent()
        viewModel.onRetry()
        runCurrent()
        gateway.complete(graphs)
        runCurrent()

        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
        assertEquals(0, viewModel.ui.unavailable)
    }

    // ── Sin cursos (paso 4d) ──

    // El aviso «Todavía no estás en ningún curso» solo sale si de verdad no hay ninguno.
    @Test
    fun without_enrollments_the_home_is_empty() = runTest {
        logInAs("Ana Ruiz")
        assertTrue(opened().ui.isEmpty)
    }

    @Test
    fun with_a_course_the_home_is_not_empty() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        assertEquals(false, opened().ui.isEmpty)
    }

    // Inscrito en cursos que no se pueden cargar (sin red): no es «sin cursos», es «no se han podido cargar».
    @Test
    fun courses_that_could_not_be_loaded_are_not_an_empty_home() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val ui = opened(FakeCourseGateway(courseAnswer = { CourseOutcome.Unreachable })).ui
        assertEquals(false, ui.isEmpty)
        assertEquals(1, ui.unavailable)
    }

    // ── Qué aviso de «Reintentar» toca (paso 2) ──

    // Ninguno cargado: el aviso grande en el centro.
    @Test
    fun with_no_course_loaded_nothing_is_loaded() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val ui = opened(FakeCourseGateway(courseAnswer = { CourseOutcome.Unreachable })).ui
        assertTrue(ui.nothingLoaded)
    }

    // Alguno cargado: no es «nada cargado» (los cursos se ven y el aviso va abajo).
    @Test
    fun with_some_course_loaded_something_is_loaded() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        store.enroll("kotlin")
        val gateway = FakeCourseGateway(courseAnswer = { id -> if (id == "grafos") CourseOutcome.Found(graphs) else CourseOutcome.Unreachable })
        assertEquals(false, opened(gateway).ui.nothingLoaded)
    }

    // Sin inscripciones no hay nada que cargar: es «sin cursos», no un fallo.
    @Test
    fun without_enrollments_nothing_failed_to_load() = runTest {
        logInAs("Ana Ruiz")
        assertEquals(false, opened().ui.nothingLoaded)
    }

    // ── El saludo al volver a Inicio (p. ej. de «Editar perfil») ──

    // Editar perfil guarda la sesión con el nombre nuevo; al volver, Inicio la relee (onResume).
    @Test
    fun coming_back_after_a_name_change_greets_with_the_new_name() = runTest {
        logInAs("Ana Ruiz")
        val viewModel = opened()

        logInAs("Beatriz Gil")
        viewModel.onResume()
        runCurrent()

        assertEquals("Beatriz", viewModel.ui.name)
        assertEquals("BG", viewModel.ui.initials)
    }

    // Releer la sesión no toca los cursos ni los vuelve a descargar.
    @Test
    fun coming_back_keeps_the_courses_without_downloading_them_again() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = FakeCourseGateway(listOf(graphs))
        val viewModel = opened(gateway)

        viewModel.onResume()
        runCurrent()

        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
        assertEquals(listOf("grafos"), gateway.requestedCourses)
    }

    // Lo siguiente que llegue (dominar un módulo) usa ya el nombre nuevo, no el del principio.
    @Test
    fun the_new_name_stays_after_a_progress_change() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val viewModel = opened()
        logInAs("Beatriz Gil")
        viewModel.onResume()
        runCurrent()

        store.markMastered("grafos", "repr")
        runCurrent()

        assertEquals("Beatriz", viewModel.ui.name)
        assertEquals(50, viewModel.ui.summary.courses.single().percent)
    }

    // Si vuelve antes de tener los cursos, no se rompe: al llegar salen ya con el nombre nuevo.
    @Test
    fun coming_back_while_loading_uses_the_new_name_when_ready() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()

        logInAs("Beatriz Gil")
        viewModel.onResume()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        gateway.complete(graphs)
        runCurrent()
        assertEquals("Beatriz", viewModel.ui.name)
    }

    // Al volver durante un reintento sin cursos en pantalla, sigue en Loading y usa el nombre nuevo al acabar.
    @Test
    fun coming_back_while_retrying_from_no_connection_stays_loading() = runTest {
        logInAs("Ana Ruiz")
        store.enroll("grafos")
        val gateway = SlowGateway()
        val viewModel = HomeViewModel(sessions, store, store, InMemoryReminderStore(sessions), gateway, clock)
        runCurrent()
        gateway.fail("grafos")
        runCurrent()
        assertTrue(viewModel.ui.nothingLoaded)

        viewModel.onRetry()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        logInAs("Beatriz Gil")
        viewModel.onResume()
        runCurrent()
        assertEquals(HomeScreenState.Loading, viewModel.state)

        gateway.complete(graphs)
        runCurrent()
        assertEquals("Beatriz", viewModel.ui.name)
        assertEquals(listOf("grafos"), viewModel.ui.summary.courses.map { it.course.id })
    }
}

