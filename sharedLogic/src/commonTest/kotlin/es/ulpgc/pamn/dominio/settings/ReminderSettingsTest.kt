package es.ulpgc.pamn.dominio.settings

import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// Preferencias de recordatorios en Ajustes (recordatorios.md, subpaso 2a): algoritmo y hora.
class ReminderSettingsTest {

    @Test
    fun `by default the reminder algorithm is sm2 and the time is 19 00`() = runTest {
        assertEquals(ReminderAlgorithm.SM2, AppSettings().reminderAlgorithm)
        assertEquals(ReminderTime(hour = 19, minute = 0), AppSettings().reminderTime)
        assertEquals(AppSettings(), InMemorySettingsStore().settings.first())
    }

    @Test
    fun `the chosen algorithm is remembered without touching other settings`() = runTest {
        val tags = PreferredTags.of(listOf("grafos", "kotlin"))
        val initial = AppSettings(
            darkMode = true,
            preferredTags = tags,
            reminderTime = ReminderTime(hour = 8, minute = 30),
        )
        val store = InMemorySettingsStore(initial)

        store.setReminderAlgorithm(ReminderAlgorithm.FSRS)

        assertEquals(initial.copy(reminderAlgorithm = ReminderAlgorithm.FSRS), store.settings.value)
    }

    @Test
    fun `the chosen reminder time is remembered without touching other settings`() = runTest {
        val tags = PreferredTags.of(listOf("grafos"))
        val initial = AppSettings(
            darkMode = false,
            preferredTags = tags,
            reminderAlgorithm = ReminderAlgorithm.LEITNER,
        )
        val store = InMemorySettingsStore(initial)

        store.setReminderTime(ReminderTime(hour = 21, minute = 15))

        assertEquals(initial.copy(reminderTime = ReminderTime(hour = 21, minute = 15)), store.settings.value)
    }

    @Test
    fun `changing dark mode keeps reminder algorithm and time`() = runTest {
        val initial = AppSettings(
            reminderAlgorithm = ReminderAlgorithm.FSRS,
            reminderTime = ReminderTime(hour = 7, minute = 45),
        )
        val store = InMemorySettingsStore(initial)

        store.setDarkMode(true)

        assertEquals(ReminderAlgorithm.FSRS, store.settings.value.reminderAlgorithm)
        assertEquals(ReminderTime(hour = 7, minute = 45), store.settings.value.reminderTime)
    }

    @Test
    fun `changing preferred tags keeps reminder algorithm and time`() = runTest {
        val initial = AppSettings(
            reminderAlgorithm = ReminderAlgorithm.LEITNER,
            reminderTime = ReminderTime(hour = 20, minute = 0),
        )
        val store = InMemorySettingsStore(initial)

        store.setPreferredTags(PreferredTags.of(listOf("grafos")))

        assertEquals(ReminderAlgorithm.LEITNER, store.settings.value.reminderAlgorithm)
        assertEquals(ReminderTime(hour = 20, minute = 0), store.settings.value.reminderTime)
    }

    @Test
    fun `who listens gets each reminder algorithm and time change`() = runTest {
        val store = InMemorySettingsStore()
        val seen = listenTo(store)

        store.setReminderAlgorithm(ReminderAlgorithm.LEITNER)
        advance()
        store.setReminderTime(ReminderTime(hour = 9, minute = 30))
        advance()
        store.setReminderAlgorithm(ReminderAlgorithm.FSRS)
        advance()

        assertEquals(
            listOf(
                AppSettings(),
                AppSettings(reminderAlgorithm = ReminderAlgorithm.LEITNER),
                AppSettings(reminderAlgorithm = ReminderAlgorithm.LEITNER, reminderTime = ReminderTime(9, 30)),
                AppSettings(reminderAlgorithm = ReminderAlgorithm.FSRS, reminderTime = ReminderTime(9, 30)),
            ),
            seen,
        )
    }

    // El cambio final a FSRS demuestra que el oyente sigue vivo y que los dos valores repetidos
    // anteriores no provocaron emisiones intermedias.
    @Test
    fun `choosing the same algorithm or time again does not emit again`() = runTest {
        val initial = AppSettings(
            reminderAlgorithm = ReminderAlgorithm.LEITNER,
            reminderTime = ReminderTime(hour = 8, minute = 15),
        )
        val store = InMemorySettingsStore(initial)
        val seen = listenTo(store)

        store.setReminderAlgorithm(ReminderAlgorithm.LEITNER)
        advance()
        store.setReminderTime(ReminderTime(hour = 8, minute = 15))
        advance()
        store.setReminderAlgorithm(ReminderAlgorithm.FSRS)
        advance()

        assertEquals(listOf(initial, initial.copy(reminderAlgorithm = ReminderAlgorithm.FSRS)), seen)
    }

    private fun TestScope.listenTo(store: SettingsStore): List<AppSettings> {
        val seen = mutableListOf<AppSettings>()
        backgroundScope.launch { store.settings.collect { seen.add(it) } }
        advance()
        return seen
    }

    private fun TestScope.advance() = testScheduler.runCurrent()
}
