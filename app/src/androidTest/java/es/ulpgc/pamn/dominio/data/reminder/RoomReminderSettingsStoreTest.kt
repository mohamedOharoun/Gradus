package es.ulpgc.pamn.dominio.data.reminder

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.progress.RoomProgressRule
import es.ulpgc.pamn.dominio.data.progress.listenTo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

// Tests instrumentados de RoomReminderSettingsStore sobre ProgressDatabase v6 en memoria (D3).
@RunWith(AndroidJUnit4::class)
class RoomReminderSettingsStoreTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val dao get() = progress.database.userReminderSettingsDao()
    private val sessions = InMemorySessionStore()
    private val store get() = RoomReminderSettingsStore(dao, sessions)

    @Test
    fun without_session_settings_emits_default_and_ends() = runTest {
        assertEquals(listOf(ReminderSettings.DEFAULT), store.settings().toList())
    }

    @Test
    fun without_row_settings_emits_default() = runTest {
        sessions.save(sessionOf(ANA))

        assertEquals(ReminderSettings.DEFAULT, store.settings().first())
        assertNull(dao.find(ANA))
    }

    @Test
    fun setAlgorithm_returns_true_on_change_truncates_updated_at_and_marks_pending() = runTest {
        sessions.save(sessionOf(ANA))

        val changed = store.setAlgorithm(ReminderAlgorithm.FSRS, EDITED_WITH_NANOS)

        assertTrue(changed)
        val row = dao.find(ANA)!!
        assertEquals("FSRS", row.algorithm)
        assertEquals(ReminderTime.DEFAULT.hour, row.hour)
        assertEquals(ReminderTime.DEFAULT.minute, row.minute)
        assertEquals(EDITED_TRUNCATED, row.updatedAt)
        assertTrue(row.pending)
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, EDITED_TRUNCATED),
            store.settings().first(),
        )
    }

    @Test
    fun setTime_returns_true_on_change_truncates_updated_at_and_marks_pending() = runTest {
        sessions.save(sessionOf(ANA))

        val changed = store.setTime(ReminderTime(8, 30), EDITED_WITH_NANOS)

        assertTrue(changed)
        val row = dao.find(ANA)!!
        assertEquals(ReminderAlgorithm.DEFAULT.name, row.algorithm)
        assertEquals(8, row.hour)
        assertEquals(30, row.minute)
        assertEquals(EDITED_TRUNCATED, row.updatedAt)
        assertTrue(row.pending)
        assertEquals(
            ReminderSettings(ReminderAlgorithm.DEFAULT, ReminderTime(8, 30), EDITED_TRUNCATED),
            store.settings().first(),
        )
    }

    @Test
    fun setAlgorithm_returns_false_without_writing_when_value_does_not_change() = runTest {
        sessions.save(sessionOf(ANA))

        // Sin fila, repetir DEFAULT no crea fila.
        assertFalse(store.setAlgorithm(ReminderAlgorithm.DEFAULT, EDITED_WITH_NANOS))
        assertNull(dao.find(ANA))

        // Con fila no pendiente, repetir su algoritmo no toca fecha ni pending.
        dao.upsert(UserReminderSettingsEntity(ANA, "FSRS", 19, 0, EDITED_TRUNCATED, pending = false))
        assertFalse(store.setAlgorithm(ReminderAlgorithm.FSRS, LATER))
        val row = dao.find(ANA)!!
        assertEquals(EDITED_TRUNCATED, row.updatedAt)
        assertFalse(row.pending)
    }

    @Test
    fun setTime_returns_false_without_writing_when_value_does_not_change() = runTest {
        sessions.save(sessionOf(ANA))

        assertFalse(store.setTime(ReminderTime.DEFAULT, EDITED_WITH_NANOS))
        assertNull(dao.find(ANA))

        dao.upsert(UserReminderSettingsEntity(ANA, "SM2", 8, 30, EDITED_TRUNCATED, pending = false))
        assertFalse(store.setTime(ReminderTime(8, 30), LATER))
        val row = dao.find(ANA)!!
        assertEquals(EDITED_TRUNCATED, row.updatedAt)
        assertFalse(row.pending)
    }

    @Test
    fun setAlgorithm_and_setTime_return_false_without_session() = runTest {
        assertFalse(store.setAlgorithm(ReminderAlgorithm.FSRS, EDITED_WITH_NANOS))
        assertFalse(store.setTime(ReminderTime(8, 30), EDITED_WITH_NANOS))
        assertNull(dao.find(ANA))
    }

    @Test
    fun two_users_are_isolated_from_each_other() = runTest {
        sessions.save(sessionOf(ANA))
        assertTrue(store.setAlgorithm(ReminderAlgorithm.FSRS, EDITED_TRUNCATED))
        assertTrue(store.setTime(ReminderTime(7, 45), EDITED_TRUNCATED))

        sessions.save(sessionOf(BETO))
        assertEquals(ReminderSettings.DEFAULT, store.settings().first())
        assertTrue(store.setAlgorithm(ReminderAlgorithm.LEITNER, LATER))
        assertTrue(store.setTime(ReminderTime(21, 15), LATER))

        assertEquals(
            ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(21, 15), LATER),
            store.settings().first(),
        )

        sessions.save(sessionOf(ANA))
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(7, 45), EDITED_TRUNCATED),
            store.settings().first(),
        )
    }

    @Test
    fun switching_session_emits_the_new_accounts_settings_and_active_collector_ignores_other_users() = runTest {
        sessions.save(sessionOf(ANA))
        val seen = listenTo(store.settings())
        assertEquals(ReminderSettings.DEFAULT, seen.receive())

        // Cambia Ana -> el colector de Ana lo ve.
        store.setAlgorithm(ReminderAlgorithm.FSRS, EDITED_TRUNCATED)
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, EDITED_TRUNCATED),
            seen.receive(),
        )

        // Cambia la sesión a Beto y Beto escribe -> una nueva suscripción emite el valor de Beto.
        sessions.save(sessionOf(BETO))
        store.setAlgorithm(ReminderAlgorithm.LEITNER, LATER)
        assertEquals(
            ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime.DEFAULT, LATER),
            store.settings().first(),
        )

        // Un cambio centinela de Ana demuestra que el colector de Ana nunca recibió el cambio de Beto.
        sessions.save(sessionOf(ANA))
        store.setTime(ReminderTime(7, 30), LATER)
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(7, 30), LATER),
            seen.receive(),
        )
    }

    private fun sessionOf(userId: String) = Session(
        token = "token-$userId",
        expiresAt = "2026-12-31T00:00:00Z",
        account = Account(userId, "Nombre $userId", "$userId@ejemplo.com", "2026-01-01T00:00:00Z"),
    )

    private companion object {
        const val ANA = "ana"
        const val BETO = "beto"
        val EDITED_WITH_NANOS = Instant.parse("2026-12-20T10:15:30.123456789Z")
        val EDITED_TRUNCATED = Instant.parse("2026-12-20T10:15:30.123456Z")
        val LATER = Instant.parse("2026-12-20T11:00:00Z")
    }
}
