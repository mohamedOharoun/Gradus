package es.ulpgc.pamn.dominio.ui.screens.detail

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import es.ulpgc.pamn.dominio.course.progress.FakeProgressGateway
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.progress.UnenrollFromCourse
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
import es.ulpgc.pamn.dominio.ui.testing.RecordingReminderAlarm
import es.ulpgc.pamn.dominio.ui.testing.ReminderTestKit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// «Pausar curso» / «Reanudar curso» en CourseDetailViewModel (recordatorios.md, paso 6b). Usa el caso de uso
// REAL ToggleCoursePause con almacenes en memoria y la alarma que guarda las llamadas.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseDetailPauseViewModelTest {

    // 19:00 en Madrid del día siguiente (invierno: 18:00 UTC). No ha vencido a las 10:00 UTC de «hoy».
    private val dueTomorrow = Instant.parse("2026-12-16T18:00:00Z")

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- Estado inicial ---

    @Test
    fun `an enrolled course starts unpaused`() = runTest {
        val scene = openScene()
        runCurrent()

        assertFalse(scene.viewModel.ready().paused)
    }

    @Test
    fun `a course that was already paused shows it`() = runTest {
        val scene = openScene(paused = true)
        runCurrent()

        assertTrue(scene.viewModel.ready().paused)
    }

    @Test
    fun `a paused course that is not enrolled does not show as paused`() = runTest {
        val scene = openScene(enrolled = false, pauses = ControlledPauseStore(initial = true))
        runCurrent()

        assertFalse(scene.viewModel.ready().enrolled)
        assertFalse(scene.viewModel.ready().paused)
    }

    @Test
    fun `it stays loading until paused emits too`() = runTest {
        val pauses = ControlledPauseStore()
        val scene = openScene(enrolled = true, pauses = pauses)
        runCurrent()

        assertEquals(CourseDetailState.Loading, scene.viewModel.state)

        pauses.emit(true)
        runCurrent()

        val ready = scene.viewModel.ready()
        assertTrue(ready.enrolled)
        assertTrue(ready.paused)
    }

    // --- Pausar y reanudar ---

    @Test
    fun `pausing and resuming change the state and are saved`() = runTest {
        val scene = openScene()
        runCurrent()

        scene.viewModel.onTogglePause()
        runCurrent()
        assertTrue(scene.viewModel.ready().paused)
        assertTrue(scene.store.paused("g").first())

        scene.viewModel.onTogglePause()
        runCurrent()
        assertFalse(scene.viewModel.ready().paused)
        assertFalse(scene.store.paused("g").first())
    }

    @Test
    fun `a tap on an already paused course resumes it`() = runTest {
        val scene = openScene(paused = true)
        runCurrent()

        scene.viewModel.onTogglePause()
        runCurrent()

        assertFalse(scene.viewModel.ready().paused)
        assertFalse(scene.store.paused("g").first())
    }

    // El estado solo cambia cuando avisa el Flow: no se adelanta a mano.
    @Test
    fun `the state does not change until the flow announces it`() = runTest {
        val scene = openScene()
        runCurrent()

        scene.viewModel.onTogglePause()
        assertFalse(scene.viewModel.ready().paused)

        runCurrent()
        assertTrue(scene.viewModel.ready().paused)
    }

    @Test
    fun `two taps in a row before the flow announces leave the course paused`() = runTest {
        val scene = openScene()
        runCurrent()

        scene.viewModel.onTogglePause()
        scene.viewModel.onTogglePause()
        runCurrent()

        assertTrue(scene.viewModel.ready().paused)
        assertTrue(scene.store.paused("g").first())
    }

    // --- Alarma ---

    @Test
    fun `pausing a course with a reminder cancels the alarm and resuming schedules it again`() = runTest {
        val scene = openScene()
        scene.kit.reminders.update("g") { CourseReminder("g", enabled = true, ReminderState(nextDueAt = dueTomorrow), updatedAt = REMINDER_EDITED_AT) }
        runCurrent()
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), scene.kit.alarm.events)

        scene.viewModel.onTogglePause()
        runCurrent()
        assertEquals(listOf(RecordingReminderAlarm.Cancelled), scene.kit.alarm.events)

        scene.viewModel.onTogglePause()
        runCurrent()
        assertEquals(
            listOf(RecordingReminderAlarm.Cancelled, RecordingReminderAlarm.Scheduled(dueTomorrow)),
            scene.kit.alarm.events,
        )
    }

    @Test
    fun `pausing and resuming do not request reminder sync`() = runTest {
        val scene = openScene()
        runCurrent()

        scene.viewModel.onTogglePause()
        runCurrent()
        assertTrue(scene.viewModel.ready().paused)
        assertEquals(0, scene.reminderSyncCalls)

        scene.viewModel.onTogglePause()
        runCurrent()
        assertFalse(scene.viewModel.ready().paused)
        assertEquals(0, scene.reminderSyncCalls)
    }

    // --- Lo que la pausa no toca ---

    @Test
    fun `pausing changes neither the progress nor an open unenroll dialog`() = runTest {
        val scene = openScene()
        scene.store.markMastered("g", "repr")
        runCurrent()
        scene.viewModel.onOpenUnenrollDialog()

        scene.viewModel.onTogglePause()
        runCurrent()

        val ready = scene.viewModel.ready()
        assertTrue(ready.paused)
        assertTrue(ready.enrolled)
        assertEquals(setOf("repr"), ready.mastered)
        assertEquals(UnenrollDialogState.Confirming, ready.unenrollDialog)
    }

    @Test
    fun `a pause emission during enrollment keeps enrolling and hides paused`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val pauses = ControlledPauseStore(initial = false)
        val scene = openScene(enrolled = false, pauses = pauses, enrollmentGate = gate)
        runCurrent()

        scene.viewModel.onEnroll()
        runCurrent()
        assertTrue(scene.viewModel.ready().enrolling)

        pauses.emit(true)
        runCurrent()
        val duringEnroll = scene.viewModel.ready()
        assertTrue(duringEnroll.enrolling)
        assertFalse(duringEnroll.enrolled)
        assertFalse(duringEnroll.paused)

        gate.complete(Unit)
        runCurrent()
        val afterEnroll = scene.viewModel.ready()
        assertFalse(afterEnroll.enrolling)
        assertTrue(afterEnroll.enrolled)
        assertTrue(afterEnroll.paused)
    }

    // --- Guardias ---

    @Test
    fun `without being enrolled the toggle does nothing`() = runTest {
        val scene = openScene(enrolled = false)
        runCurrent()

        scene.viewModel.onTogglePause()
        runCurrent()

        assertFalse(scene.viewModel.ready().paused)
        assertFalse(scene.store.paused("g").first())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), scene.kit.alarm.events)
    }

    @Test
    fun `while loading the toggle does nothing`() = runTest {
        val scene = openScene()

        assertEquals(CourseDetailState.Loading, scene.viewModel.state)
        scene.viewModel.onTogglePause()
        runCurrent()

        assertFalse(scene.store.paused("g").first())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), scene.kit.alarm.events)
    }

    @Test
    fun `with a problem the toggle does nothing`() = runTest {
        val scene = openScene(gateway = FakeCourseGateway())
        runCurrent()

        assertTrue(scene.viewModel.state is CourseDetailState.Problem)
        scene.viewModel.onTogglePause()
        runCurrent()

        assertFalse(scene.store.paused("g").first())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), scene.kit.alarm.events)
    }

    // --- Baja ---

    @Test
    fun `unenrolling from a paused course leaves paused false`() = runTest {
        val scene = openScene(paused = true)
        runCurrent()
        assertTrue(scene.viewModel.ready().paused)

        scene.viewModel.onOpenUnenrollDialog()
        scene.viewModel.onConfirmUnenroll()
        runCurrent()

        val ready = scene.viewModel.ready()
        assertFalse(ready.enrolled)
        assertFalse(ready.paused)
    }

    // --- Ayudantes ---

    private class Scene(
        val store: InMemoryProgressStore,
        val kit: ReminderTestKit,
        val viewModel: CourseDetailViewModel,
        private val readReminderSyncCalls: () -> Int,
    ) {
        val reminderSyncCalls: Int get() = readReminderSyncCalls()
    }

    // La ficha queda cargando: el test decide cuándo hacer runCurrent().
    private suspend fun openScene(
        enrolled: Boolean = true,
        paused: Boolean = false,
        gateway: CourseGateway = FakeCourseGateway(listOf(detailTestCourse)),
        pauses: CoursePauseStore? = null,
        enrollmentGate: CompletableDeferred<Unit>? = null,
    ): Scene {
        val sessions: InMemorySessionStore = detailSessionStore()
        val progress = InMemoryProgressStore(sessions)
        if (enrolled) progress.enroll("g")
        if (paused) progress.setPause("g", EnrollmentPause(true, REMINDER_EDITED_AT))
        val enrollment: EnrollmentStore = if (enrollmentGate != null) {
            CountingEnrollmentStore(progress, enrollmentGate)
        } else {
            progress
        }
        val usedPauses = pauses ?: progress
        val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = usedPauses)
        var reminderSyncCalls = 0
        val viewModel = CourseDetailViewModel(
            courseId = "g",
            gateway = gateway,
            enrollment = enrollment,
            progress = progress,
            progressSync = {},
            courseCopy = {},
            unenroll = UnenrollFromCourse(sessions, FakeProgressGateway(), enrollment),
            reminderSync = { reminderSyncCalls++ },
            pauses = usedPauses,
            togglePause = kit.toggleCoursePause,
        )
        return Scene(progress, kit, viewModel) { reminderSyncCalls }
    }

    private fun CourseDetailViewModel.ready(): CourseDetailState.Ready = state as CourseDetailState.Ready
}

// Almacén de pausa controlable por el test: con initial = null no emite nada hasta llamar a emit().
private class ControlledPauseStore(initial: Boolean? = null) : CoursePauseStore {
    private val flow = MutableSharedFlow<Boolean>(replay = 1).apply {
        if (initial != null) tryEmit(initial)
    }

    suspend fun emit(paused: Boolean) {
        flow.emit(paused)
    }

    override fun paused(courseId: String): Flow<Boolean> = flow
    override fun pausedCourseIds(): Flow<Set<String>> = flowOf(emptySet())
    override suspend fun setPause(courseId: String, pause: EnrollmentPause) = Unit
}
