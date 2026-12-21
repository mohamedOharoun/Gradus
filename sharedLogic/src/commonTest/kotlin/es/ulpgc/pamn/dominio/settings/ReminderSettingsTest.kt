package es.ulpgc.pamn.dominio.settings

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.progress.sessionOf
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

// Preferencias de recordatorios por cuenta tras el puerto ReminderSettingsStore (D3).
class ReminderSettingsTest {

    private val t1 = Instant.parse("2026-04-01T10:00:00Z")
    private val t2 = Instant.parse("2026-04-01T11:00:00Z")
    private val t3 = Instant.parse("2026-04-01T12:00:00Z")

    private suspend fun loggedStore(): ReminderSettingsStore {
        val sessions = InMemorySessionStore().apply { save(sessionOf("u-ana")) }
        return InMemoryProgressStore(sessions)
    }

    @Test
    fun `by default the reminder algorithm is sm2 and the time is 19 00`() = runTest {
        assertEquals(ReminderAlgorithm.SM2, ReminderSettings.DEFAULT.algorithm)
        assertEquals(ReminderTime(hour = 19, minute = 0), ReminderSettings.DEFAULT.time)
        assertEquals(ReminderSettings.DEFAULT, loggedStore().settings().first())
    }

    @Test
    fun `the chosen algorithm is remembered without touching the time`() = runTest {
        val store = loggedStore()
        store.setTime(ReminderTime(hour = 8, minute = 30), t1)

        assertTrue(store.setAlgorithm(ReminderAlgorithm.FSRS, t2))

        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(hour = 8, minute = 30), t2),
            store.settings().first(),
        )
    }

    @Test
    fun `the chosen reminder time is remembered without touching the algorithm`() = runTest {
        val store = loggedStore()
        store.setAlgorithm(ReminderAlgorithm.LEITNER, t1)

        assertTrue(store.setTime(ReminderTime(hour = 21, minute = 15), t2))

        assertEquals(
            ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(hour = 21, minute = 15), t2),
            store.settings().first(),
        )
    }

    @Test
    fun `who listens gets each reminder algorithm and time change`() = runTest {
        val store = loggedStore()
        val seen = listenTo(store)

        store.setAlgorithm(ReminderAlgorithm.LEITNER, t1)
        advance()
        store.setTime(ReminderTime(hour = 9, minute = 30), t2)
        advance()
        store.setAlgorithm(ReminderAlgorithm.FSRS, t3)
        advance()

        assertEquals(
            listOf(
                ReminderSettings.DEFAULT,
                ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime.DEFAULT, t1),
                ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 30), t2),
                ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(9, 30), t3),
            ),
            seen,
        )
    }

    // El cambio final a FSRS demuestra que el oyente sigue vivo y que los dos valores repetidos
    // anteriores no provocaron emisiones intermedias.
    @Test
    fun `choosing the same algorithm or time again does not emit again`() = runTest {
        val store = loggedStore()
        store.setAlgorithm(ReminderAlgorithm.LEITNER, t1)
        store.setTime(ReminderTime(hour = 8, minute = 15), t1)
        val initial = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(hour = 8, minute = 15), t1)
        val seen = listenTo(store)

        assertFalse(store.setAlgorithm(ReminderAlgorithm.LEITNER, t2))
        advance()
        assertFalse(store.setTime(ReminderTime(hour = 8, minute = 15), t2))
        advance()
        assertTrue(store.setAlgorithm(ReminderAlgorithm.FSRS, t3))
        advance()

        assertEquals(listOf(initial, initial.copy(algorithm = ReminderAlgorithm.FSRS, updatedAt = t3)), seen)
    }

    private fun TestScope.listenTo(store: ReminderSettingsStore): List<ReminderSettings> {
        val seen = mutableListOf<ReminderSettings>()
        backgroundScope.launch { store.settings().collect { seen.add(it) } }
        advance()
        return seen
    }

    private fun TestScope.advance() = testScheduler.runCurrent()
}
