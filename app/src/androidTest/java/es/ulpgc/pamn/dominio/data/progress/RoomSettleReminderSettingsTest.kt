package es.ulpgc.pamn.dominio.data.progress

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.reminder.RoomReminderSettingsStore
import es.ulpgc.pamn.dominio.data.reminder.toDomain
import es.ulpgc.pamn.dominio.data.reminder.toEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

// Tests instrumentados de pending() y settle() en Room para `user_reminder_settings` (D2/D3).
@RunWith(AndroidJUnit4::class)
class RoomSettleReminderSettingsTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val settingsDao get() = progress.database.userReminderSettingsDao()
    private val settingsStore get() = RoomReminderSettingsStore(settingsDao, progress.sessions)

    @Test
    fun pending_returns_reminder_settings_even_when_enrollments_are_empty() = runTest {
        progress.logInAs(ANA)
        settingsStore.setAlgorithm(ReminderAlgorithm.FSRS, T1)

        val pending = progress.store.pending(ANA)

        assertTrue(pending.enrollments.isEmpty())
        assertEquals(ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, T1), pending.reminderSettings)
    }

    @Test
    fun pending_query_omits_settled_row() = runTest {
        progress.logInAs(ANA)
        settingsStore.setAlgorithm(ReminderAlgorithm.FSRS, T1)

        val sent = progress.store.pending(ANA)
        progress.store.settle(ANA, sent = sent, remote = sent)

        val nextPending = progress.store.pending(ANA)
        assertTrue(nextPending.isEmpty)
        assertNull(nextPending.reminderSettings)
        assertEquals(false, settingsDao.find(ANA)?.pending)
    }

    @Test
    fun settle_without_local_row_stores_remote_settings_and_leaves_them_not_pending() = runTest {
        progress.logInAs(ANA)
        val remoteSettings = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(7, 30), T1_WITH_NANOS)
        val expected = remoteSettings.copy(updatedAt = T1)

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = remoteSettings),
        )

        val row = settingsDao.find(ANA)!!
        assertEquals(expected, row.toDomain())
        assertFalse(row.pending)
        assertEquals(expected, settingsStore.settings().first())
        assertTrue(progress.store.pending(ANA).isEmpty)
    }

    @Test
    fun settle_overwrites_older_non_pending_local_row_with_newer_remote() = runTest {
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 0), T1)
        val remote = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(21, 30), T2)
        settingsDao.upsert(local.toEntity(ANA, pending = false))

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = remote),
        )

        val row = settingsDao.find(ANA)!!
        assertEquals(remote, row.toDomain())
        assertFalse(row.pending)
    }

    @Test
    fun settle_clears_pending_when_sent_updated_at_matches_local() = runTest {
        val edited = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(9, 15), T1)
        settingsDao.upsert(edited.toEntity(ANA, pending = true))

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList(), reminderSettings = edited),
            remote = ProgressSnapshot(emptyList(), reminderSettings = edited),
        )

        val row = settingsDao.find(ANA)!!
        assertEquals(edited, row.toDomain())
        assertFalse(row.pending)
    }

    @Test
    fun settle_preserves_in_flight_local_edit_and_its_pending_flag() = runTest {
        val sent = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(9, 0), T1)
        val inFlight = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(22, 0), T2)
        settingsDao.upsert(inFlight.toEntity(ANA, pending = true))

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList(), reminderSettings = sent),
            remote = ProgressSnapshot(emptyList(), reminderSettings = sent),
        )

        val row = settingsDao.find(ANA)!!
        assertEquals(inFlight, row.toDomain())
        assertTrue(row.pending)
        assertEquals(inFlight, progress.store.pending(ANA).reminderSettings)
    }

    @Test
    fun settle_with_null_sent_preserves_local_pending_edit_when_remote_is_older_or_null() = runTest {
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 0), T2)
        val olderRemote = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(20, 0), T1)
        settingsDao.upsert(local.toEntity(ANA, pending = true))

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList(), reminderSettings = null),
            remote = ProgressSnapshot(emptyList(), reminderSettings = olderRemote),
        )
        assertEquals(local, settingsDao.find(ANA)?.toDomain())
        assertTrue(settingsDao.find(ANA)!!.pending)

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList(), reminderSettings = null),
            remote = ProgressSnapshot(emptyList(), reminderSettings = null),
        )
        assertEquals(local, settingsDao.find(ANA)?.toDomain())
        assertTrue(settingsDao.find(ANA)!!.pending)
    }

    @Test
    fun settle_overwrites_pending_local_edit_when_remote_wins_lww() = runTest {
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 0), T1)
        val newerRemote = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(22, 15), T2)
        settingsDao.upsert(local.toEntity(ANA, pending = true))

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList(), reminderSettings = null),
            remote = ProgressSnapshot(emptyList(), reminderSettings = newerRemote),
        )

        val row = settingsDao.find(ANA)!!
        assertEquals(newerRemote, row.toDomain())
        assertFalse(row.pending)
    }

    @Test
    fun settle_uses_deterministic_tie_breaker_when_updated_at_is_equal() = runTest {
        // SM2 > LEITNER > FSRS en empate exacto de updatedAt.
        val fsrs = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(19, 0), T1)
        val sm2 = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), T1)

        // Remoto (SM2) gana el desempate sobre local (FSRS) -> sobrescribe y limpia pending.
        settingsDao.upsert(fsrs.toEntity(ANA, pending = true))
        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = sm2),
        )
        assertEquals(sm2, settingsDao.find(ANA)?.toDomain())
        assertFalse(settingsDao.find(ANA)!!.pending)

        // Local (SM2) gana el desempate sobre remoto (FSRS) -> conserva local y su pending.
        settingsDao.upsert(sm2.toEntity(ANA, pending = true))
        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = fsrs),
        )
        assertEquals(sm2, settingsDao.find(ANA)?.toDomain())
        assertTrue(settingsDao.find(ANA)!!.pending)
    }

    @Test
    fun settle_with_exact_tie_leaves_local_row_and_pending_untouched() = runTest {
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), T1)
        val remoteSameTruncated = local.copy(updatedAt = T1_WITH_NANOS)
        settingsDao.upsert(local.toEntity(ANA, pending = true))
        val before = progress.allRows(ANA)

        progress.store.settle(
            ANA,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = remoteSameTruncated),
        )

        assertEquals(before, progress.allRows(ANA))
    }

    @Test
    fun settle_is_atomic_across_enrollments_reminders_and_reminder_settings() = runTest {
        progress.logInAs(ANA)
        progress.store.enroll(GRAPHS)
        settingsStore.setAlgorithm(ReminderAlgorithm.FSRS, T1)

        val sent = progress.store.pending(ANA)
        val before = progress.allRows(ANA)

        // Un recordatorio remoto cuyo curso no existe en enrollments viola la FK dentro de settle:
        // toda la transacción debe deshacerse, incluida la limpieza de pending de user_reminder_settings.
        val invalidRemote = ProgressRows(
            enrollments = emptyList(),
            modules = emptyList(),
            reminders = listOf(reminderAt("missing-course", T2).toEntity(ANA, pending = false)),
            reminderSettings = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(21, 0), T2)
                .toEntity(ANA, pending = false),
        )

        try {
            progress.dao.settle(sent = sent.toRows(ANA), remote = invalidRemote)
            fail("Expected SQLiteConstraintException to roll back the settle transaction")
        } catch (_: SQLiteConstraintException) {
            // Esperado: la transacción se revierte por completo.
        }

        assertEquals(before, progress.allRows(ANA))
        assertTrue(settingsDao.find(ANA)!!.pending)
    }

    private companion object {
        val T1_WITH_NANOS = Instant.parse("2026-12-20T10:00:00.123456789Z")
        val T1 = Instant.parse("2026-12-20T10:00:00.123456Z")
        val T2 = Instant.parse("2026-12-20T10:05:00.000000Z")
    }
}
