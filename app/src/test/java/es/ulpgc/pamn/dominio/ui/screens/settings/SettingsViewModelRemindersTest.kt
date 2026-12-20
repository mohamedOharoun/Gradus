package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.FakeAccountGateway
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.settings.AppSettings
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
import es.ulpgc.pamn.dominio.settings.SettingsStore
import es.ulpgc.pamn.dominio.ui.testing.RecordingReminderAlarm
import es.ulpgc.pamn.dominio.ui.testing.ReminderTestKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT

// Los diálogos de «Recordatorios» en Ajustes (recordatorios.md, paso 5). Usa el caso de uso REAL
// ChangeReminderTime con almacenes en memoria y la alarma que guarda las llamadas.
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelRemindersTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val ana = Account("u1", "Ana Ruiz", "ana@ejemplo.com", "2026-11-17T10:00:00Z")
    private val sessions = InMemorySessionStore()
    private val settings = CountingSettingsStore()
    private val kit = ReminderTestKit(sessions, settings)
    private val alarm: RecordingReminderAlarm get() = kit.alarm

    // 19:00 en Madrid del día siguiente (invierno: 18:00 UTC). No ha vencido a las 10:00 UTC de «hoy».
    private val dueTomorrow = Instant.parse("2026-12-16T18:00:00Z")
    private val reminder = CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueTomorrow), updatedAt = REMINDER_EDITED_AT)

    private suspend fun seedReminder() {
        sessions.save(Session("token", "2026-12-17T10:00:00Z", ana))
        kit.reminders.update("graphs") { reminder }
    }

    private fun viewModel() =
        SettingsViewModel(FakeAccountGateway(), sessions, settings, FakeLanguageSetting(), kit.changeReminderTime)

    private suspend fun storedReminder() = kit.reminders.reminder("graphs").first()

    // ── Algoritmo ──

    @Test
    fun `choosing another algorithm saves it and updates appSettings`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.FSRS)
        runCurrent()

        assertEquals(ReminderAlgorithm.FSRS, viewModel.appSettings.value.reminderAlgorithm)
        assertEquals(1, settings.algorithmWrites)
    }

    @Test
    fun `choosing another algorithm does not move dates nor reschedule the alarm`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.LEITNER)
        runCurrent()

        assertEquals(reminder, storedReminder())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    @Test
    fun `choosing the same algorithm writes nothing`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.DEFAULT)
        runCurrent()

        assertEquals(0, settings.algorithmWrites)
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    // ── Hora ──

    @Test
    fun `choosing another time saves it and updates appSettings`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderTimeChosen(ReminderTime(8, 30))
        runCurrent()

        assertEquals(ReminderTime(8, 30), viewModel.appSettings.value.reminderTime)
    }

    // 08:30 en Madrid = 07:30 UTC. La alarma se reprograma para esa fecha nueva.
    @Test
    fun `choosing another time moves a reminder that is not due and reschedules the alarm`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderTimeChosen(ReminderTime(8, 30))
        runCurrent()

        val moved = Instant.parse("2026-12-16T07:30:00Z")
        assertEquals(moved, storedReminder()?.state?.nextDueAt)
        assertEquals(listOf<RecordingReminderAlarm.Event>(RecordingReminderAlarm.Scheduled(moved)), alarm.events)
    }

    @Test
    fun `choosing the same time writes nothing and does not reschedule`() = runTest {
        seedReminder()
        val viewModel = viewModel()

        viewModel.onReminderTimeChosen(ReminderTime.DEFAULT)
        runCurrent()

        assertEquals(0, settings.timeWrites)
        assertEquals(reminder, storedReminder())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    // ── El diálogo abierto ──

    @Test
    fun `no dialog is open at the start`() = runTest {
        assertNull(viewModel().reminderPicker)
    }

    @Test
    fun `opening a dialog leaves it open`() = runTest {
        val viewModel = viewModel()

        viewModel.onOpenReminderPicker(ReminderPicker.TIME)

        assertEquals(ReminderPicker.TIME, viewModel.reminderPicker)
    }

    @Test
    fun `only one dialog is open at a time`() = runTest {
        val viewModel = viewModel()

        viewModel.onOpenReminderPicker(ReminderPicker.TIME)
        viewModel.onOpenReminderPicker(ReminderPicker.ALGORITHM)

        assertEquals(ReminderPicker.ALGORITHM, viewModel.reminderPicker)
    }

    @Test
    fun `cancelling closes the dialog and changes nothing`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        viewModel.onOpenReminderPicker(ReminderPicker.TIME)

        viewModel.onDismissReminderPicker()
        runCurrent()

        assertNull(viewModel.reminderPicker)
        assertEquals(AppSettings(), viewModel.appSettings.value)
        assertEquals(0, settings.timeWrites + settings.algorithmWrites)
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    @Test
    fun `choosing an algorithm closes its dialog`() = runTest {
        val viewModel = viewModel()
        viewModel.onOpenReminderPicker(ReminderPicker.ALGORITHM)

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.FSRS)

        assertNull(viewModel.reminderPicker)
    }

    @Test
    fun `choosing the same algorithm also closes its dialog`() = runTest {
        val viewModel = viewModel()
        viewModel.onOpenReminderPicker(ReminderPicker.ALGORITHM)

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.DEFAULT)

        assertNull(viewModel.reminderPicker)
    }

    @Test
    fun `choosing a time closes its dialog`() = runTest {
        val viewModel = viewModel()
        viewModel.onOpenReminderPicker(ReminderPicker.TIME)

        viewModel.onReminderTimeChosen(ReminderTime(8, 30))

        assertNull(viewModel.reminderPicker)
    }

    @Test
    fun `choosing the same time also closes its dialog`() = runTest {
        val viewModel = viewModel()
        viewModel.onOpenReminderPicker(ReminderPicker.TIME)

        viewModel.onReminderTimeChosen(ReminderTime.DEFAULT)

        assertNull(viewModel.reminderPicker)
    }
}

// Un almacén de memoria que cuenta las escrituras: así se comprueba que elegir lo mismo no escribe.
private class CountingSettingsStore(
    private val delegate: SettingsStore = InMemorySettingsStore(),
) : SettingsStore by delegate {
    var algorithmWrites = 0
    var timeWrites = 0

    override suspend fun setReminderAlgorithm(algorithm: ReminderAlgorithm) {
        algorithmWrites++
        delegate.setReminderAlgorithm(algorithm)
    }

    override suspend fun setReminderTime(time: ReminderTime) {
        timeWrites++
        delegate.setReminderTime(time)
    }
}
