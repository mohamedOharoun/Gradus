package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.ui.testing.RecordingReminderAlarm
import es.ulpgc.pamn.dominio.ui.testing.reminderTestNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT

// CourseReminderViewModel (recordatorios.md, paso 6c): el interruptor y la próxima fecha. Usa el caso de uso
// REAL ToggleCourseReminder con almacenes en memoria y la alarma que guarda las llamadas. El permiso está en
// CourseReminderPermissionTest.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseReminderViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- Antes y después de la primera emisión ---

    @Test
    fun `the state is null until the store emits for the first time`() = runTest {
        val store = ControlledReminderStore()
        val scene = openReminderScene(store = store)
        runCurrent()

        assertNull(scene.viewModel.state)

        store.emit(null)
        runCurrent()

        assertFalse(scene.state.enabled)
    }

    @Test
    fun `a course without reminder shows it disabled and without date`() = runTest {
        val scene = openReminderScene()
        runCurrent()

        assertFalse(scene.state.enabled)
        assertNull(scene.state.nextDueAt)
        assertEquals(reminderTestNow, scene.state.now)
    }

    @Test
    fun `a reminder that was already on shows its date`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        runCurrent()

        assertTrue(scene.state.enabled)
        assertEquals(dueTomorrow, scene.state.nextDueAt)
    }

    // --- Activar y desactivar ---

    @Test
    fun `enabling saves it for tomorrow at the preferred time and schedules the alarm`() = runTest {
        val scene = openReminderScene()
        runCurrent()

        scene.viewModel.onToggle(true)
        runCurrent()

        assertTrue(scene.state.enabled)
        assertEquals(dueTomorrow, scene.state.nextDueAt)
        assertEquals(true, scene.stored()?.enabled)
        assertEquals(RecordingReminderAlarm.Scheduled(dueTomorrow), scene.kit.alarm.events.last())
    }

    @Test
    fun `disabling saves it and cancels the alarm`() = runTest {
        val scene = openReminderScene()
        runCurrent()
        scene.viewModel.onToggle(true)
        runCurrent()

        scene.viewModel.onToggle(false)
        runCurrent()

        assertFalse(scene.state.enabled)
        assertEquals(false, scene.stored()?.enabled)
        assertEquals(RecordingReminderAlarm.Cancelled, scene.kit.alarm.events.last())
    }

    // Desactivar conserva el estado (CourseReminder): la fecha sigue ahí, aunque la tarjeta no la enseñe.
    @Test
    fun `disabling keeps the date in the state`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        runCurrent()

        scene.viewModel.onToggle(false)
        runCurrent()

        assertEquals(dueTomorrow, scene.state.nextDueAt)
    }

    @Test
    fun `re-enabling keeps the history and the later date`() = runTest {
        val reviewed = Instant.parse("2026-12-14T18:00:00Z")
        val later = Instant.parse("2026-12-20T18:00:00Z")
        val memory = MemoryState(repetitions = 2, intervalDays = 6)
        val history = ReminderState(nextDueAt = later, lastReviewedAt = reviewed, memory = memory)
        val scene = openReminderScene(seed = CourseReminder("g", enabled = false, history, updatedAt = REMINDER_EDITED_AT))
        runCurrent()

        scene.viewModel.onToggle(true)
        runCurrent()

        assertTrue(scene.state.enabled)
        assertEquals(later, scene.state.nextDueAt)
        assertEquals(reviewed, scene.stored()?.state?.lastReviewedAt)
        assertEquals(memory, scene.stored()?.state?.memory)
    }

    // ToggleCourseReminder no activa sin inscripción (la baja puede terminar justo al pulsar).
    @Test
    fun `enabling without enrollment changes nothing`() = runTest {
        val scene = openReminderScene(enrolled = false)
        runCurrent()

        scene.viewModel.onToggle(true)
        runCurrent()

        assertFalse(scene.state.enabled)
        assertNull(scene.stored())
        assertTrue(scene.kit.alarm.events.isEmpty())
    }

    // No se adelanta: aunque el caso de uso ya lo haya guardado, la tarjeta espera a que avise el almacén que
    // escucha (aquí, uno controlado que no emite nada nuevo).
    @Test
    fun `the switch waits for the store instead of changing at once`() = runTest {
        val store = ControlledReminderStore()
        val scene = openReminderScene(store = store)
        store.emit(null)
        runCurrent()

        scene.viewModel.onToggle(true)
        runCurrent()

        assertEquals(true, scene.stored()?.enabled)
        assertFalse(scene.state.enabled)

        store.emit(enabledReminder())
        runCurrent()

        assertTrue(scene.state.enabled)
    }

    // Darse de baja borra el recordatorio (cascada de Room): el almacén pasa a emitir null.
    @Test
    fun `if the reminder disappears after unenrolling the switch goes back to off`() = runTest {
        val store = ControlledReminderStore()
        val scene = openReminderScene(store = store)
        store.emit(enabledReminder())
        runCurrent()
        assertTrue(scene.state.enabled)

        store.emit(null)
        runCurrent()

        assertFalse(scene.state.enabled)
        assertNull(scene.state.nextDueAt)
    }

    // --- La hora de ahora ---

    @Test
    fun `now is read again on each emission`() = runTest {
        val store = ControlledReminderStore()
        val scene = openReminderScene(store = store)
        store.emit(null)
        runCurrent()

        scene.clock.current = reminderTestNow + 2.hours
        store.emit(enabledReminder())
        runCurrent()

        assertEquals(reminderTestNow + 2.hours, scene.state.now)
    }

    // Con la ficha abierta pasa el tiempo: al volver a la pantalla, un recordatorio puede haber vencido.
    @Test
    fun `now is read again when coming back to the screen`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        runCurrent()
        assertEquals(CourseReminderStatus.Next(dueTomorrow), scene.state.status(paused = false))

        scene.clock.current = dueTomorrow + 1.hours
        scene.viewModel.onResume(granted = true, canRequest = true)

        assertEquals(dueTomorrow + 1.hours, scene.state.now)
        assertEquals(CourseReminderStatus.Due, scene.state.status(paused = false))
    }
}
