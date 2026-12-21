package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.FakeAccountGateway
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT
import es.ulpgc.pamn.dominio.settings.AppSettings
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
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

// Los diálogos y preferencias de «Recordatorios» en Ajustes (recordatorios.md, paso 5; D3/D4).
// Usa los casos de uso REALES ChangeReminderAlgorithm y ChangeReminderTime con almacenes en memoria.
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
    private val beto = Account("u2", "Beto Gil", "beto@ejemplo.com", "2026-11-17T10:00:00Z")
    private val sessions = InMemorySessionStore()
    private val appSettings = InMemorySettingsStore()
    private val reminderSettings = CountingReminderSettingsStore(InMemoryProgressStore(sessions))
    private var syncRequests = 0
    private val kit = ReminderTestKit(
        sessions = sessions,
        reminderSettings = reminderSettings,
        progressSync = { syncRequests++ },
    )
    private val alarm: RecordingReminderAlarm get() = kit.alarm

    // 19:00 en Madrid del día siguiente (invierno: 18:00 UTC). No ha vencido a las 10:00 UTC de «hoy».
    private val dueTomorrow = Instant.parse("2026-12-16T18:00:00Z")
    private val reminder = CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = dueTomorrow), updatedAt = REMINDER_EDITED_AT)

    private suspend fun seedReminder() {
        sessions.save(Session("token-ana", "2026-12-17T10:00:00Z", ana))
        kit.reminders.update("graphs") { reminder }
    }

    private fun viewModel() = SettingsViewModel(
        accounts = FakeAccountGateway(),
        sessions = sessions,
        settings = appSettings,
        reminderSettings = reminderSettings,
        languages = FakeLanguageSetting(),
        changeReminderAlgorithm = kit.changeReminderAlgorithm,
        changeReminderTime = kit.changeReminderTime,
    )

    private suspend fun storedReminder() = kit.reminders.reminder("graphs").first()

    // ── Lectura inicial, sin sesión y cambio de cuenta ──

    @Test
    fun `shows algorithm and time stored for the active account`() = runTest {
        sessions.save(Session("token-ana", "2026-12-17T10:00:00Z", ana))
        reminderSettings.setAlgorithm(ReminderAlgorithm.FSRS, REMINDER_EDITED_AT)
        reminderSettings.setTime(ReminderTime(7, 45), REMINDER_EDITED_AT)

        val viewModel = viewModel()
        runCurrent()

        assertEquals(ReminderAlgorithm.FSRS, viewModel.preferences.value.reminders.algorithm)
        assertEquals(ReminderTime(7, 45), viewModel.preferences.value.reminders.time)
    }

    @Test
    fun `without a session shows default reminder settings`() = runTest {
        val viewModel = viewModel()
        runCurrent()

        assertEquals(ReminderSettings.DEFAULT, viewModel.preferences.value.reminders)
    }

    @Test
    fun `switching account updates reminder settings without leaking the previous account`() = runTest {
        sessions.save(Session("token-ana", "2026-12-17T10:00:00Z", ana))
        reminderSettings.setAlgorithm(ReminderAlgorithm.FSRS, REMINDER_EDITED_AT)
        reminderSettings.setTime(ReminderTime(7, 45), REMINDER_EDITED_AT)

        val viewModel = viewModel()
        runCurrent()
        assertEquals(ReminderAlgorithm.FSRS, viewModel.preferences.value.reminders.algorithm)
        assertEquals(ReminderTime(7, 45), viewModel.preferences.value.reminders.time)

        // Beto entra sin preferencias propias: no puede ver FSRS ni 07:45 de Ana.
        sessions.save(Session("token-beto", "2026-12-17T10:00:00Z", beto))
        viewModel.onResume()
        runCurrent()
        assertEquals(ReminderSettings.DEFAULT, viewModel.preferences.value.reminders)

        // Beto guarda LEITNER y 21:15; al volver a Ana, se ven las de Ana.
        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.LEITNER)
        viewModel.onReminderTimeChosen(ReminderTime(21, 15))
        runCurrent()
        assertEquals(ReminderAlgorithm.LEITNER, viewModel.preferences.value.reminders.algorithm)
        assertEquals(ReminderTime(21, 15), viewModel.preferences.value.reminders.time)

        sessions.save(Session("token-ana", "2026-12-17T10:00:00Z", ana))
        viewModel.onResume()
        runCurrent()
        assertEquals(ReminderAlgorithm.FSRS, viewModel.preferences.value.reminders.algorithm)
        assertEquals(ReminderTime(7, 45), viewModel.preferences.value.reminders.time)
    }

    // ── Algoritmo ──

    @Test
    fun `choosing another algorithm calls ChangeReminderAlgorithm and updates preferences`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        runCurrent()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.FSRS)
        runCurrent()

        assertEquals(ReminderAlgorithm.FSRS, viewModel.preferences.value.reminders.algorithm)
        assertEquals(1, reminderSettings.algorithmWrites)
        assertEquals(1, syncRequests)
    }

    @Test
    fun `choosing another algorithm does not move dates nor reschedule the alarm`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        runCurrent()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.LEITNER)
        runCurrent()

        assertEquals(reminder, storedReminder())
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    @Test
    fun `choosing the same algorithm writes nothing and does not request sync`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        runCurrent()

        viewModel.onReminderAlgorithmChosen(ReminderAlgorithm.DEFAULT)
        runCurrent()

        assertEquals(0, reminderSettings.algorithmWrites)
        assertEquals(0, syncRequests)
        assertEquals(emptyList<RecordingReminderAlarm.Event>(), alarm.events)
    }

    // ── Hora ──

    @Test
    fun `choosing another time calls ChangeReminderTime and updates preferences`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        runCurrent()

        viewModel.onReminderTimeChosen(ReminderTime(8, 30))
        runCurrent()

        assertEquals(ReminderTime(8, 30), viewModel.preferences.value.reminders.time)
        assertEquals(1, reminderSettings.timeWrites)
        assertEquals(1, syncRequests)
    }

    // 08:30 en Madrid = 07:30 UTC. La alarma se reprograma para esa fecha nueva.
    @Test
    fun `choosing another time moves a reminder that is not due and reschedules the alarm`() = runTest {
        seedReminder()
        val viewModel = viewModel()
        runCurrent()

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
        runCurrent()

        viewModel.onReminderTimeChosen(ReminderTime.DEFAULT)
        runCurrent()

        assertEquals(0, reminderSettings.timeWrites)
        assertEquals(0, syncRequests)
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
        runCurrent()
        viewModel.onOpenReminderPicker(ReminderPicker.TIME)

        viewModel.onDismissReminderPicker()
        runCurrent()

        assertNull(viewModel.reminderPicker)
        assertEquals(SettingsPreferences(AppSettings(), ReminderSettings.DEFAULT), viewModel.preferences.value)
        assertEquals(0, reminderSettings.timeWrites + reminderSettings.algorithmWrites)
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

// Cuenta solo las escrituras efectivas (cuando el almacén devuelve true).
private class CountingReminderSettingsStore(
    private val delegate: ReminderSettingsStore,
) : ReminderSettingsStore by delegate {
    var algorithmWrites = 0
    var timeWrites = 0

    override suspend fun setAlgorithm(algorithm: ReminderAlgorithm, updatedAt: Instant): Boolean {
        val changed = delegate.setAlgorithm(algorithm, updatedAt)
        if (changed) algorithmWrites++
        return changed
    }

    override suspend fun setTime(time: ReminderTime, updatedAt: Instant): Boolean {
        val changed = delegate.setTime(time, updatedAt)
        if (changed) timeWrites++
        return changed
    }
}
