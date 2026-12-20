package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.progress.UserProgress
import es.ulpgc.pamn.dominio.course.progress.pending
import es.ulpgc.pamn.dominio.course.progress.sessionOf
import es.ulpgc.pamn.dominio.course.progress.settled
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

// Tests de ReminderSettingsStore + pending/settle sobre InMemoryProgressStore (D2 y D3).
class ReminderSettingsSyncTest {

    private val t1 = Instant.parse("2026-04-01T10:00:00Z")
    private val t2 = Instant.parse("2026-04-01T11:00:00Z")
    private val t3 = Instant.parse("2026-04-01T12:00:00Z")

    private val alice = sessionOf("u-alice")
    private val bob = sessionOf("u-bob")

    @Test
    fun `pending with empty enrollments includes reminderSettings`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)

        assertTrue(store.setAlgorithm(ReminderAlgorithm.FSRS, t1))

        val pending = store.pending(alice.account.id)
        assertEquals(emptyList(), pending.enrollments)
        assertEquals(ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, t1), pending.reminderSettings)
        assertFalse(pending.isEmpty)
    }

    @Test
    fun `pending without changes omits reminderSettings`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)

        val pending = store.pending(alice.account.id)
        assertEquals(emptyList(), pending.enrollments)
        assertNull(pending.reminderSettings)
        assertTrue(pending.isEmpty)
    }

    @Test
    fun `settle clears pending when updatedAt matches`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.setTime(ReminderTime(8, 30), t1)
        val sent = store.pending(alice.account.id)

        store.settle(alice.account.id, sent = sent, remote = sent)

        assertNull(store.pending(alice.account.id).reminderSettings)
        assertEquals(ReminderSettings(ReminderAlgorithm.DEFAULT, ReminderTime(8, 30), t1), store.settings().first())
    }

    @Test
    fun `in flight edit preserves local value and pending`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.setAlgorithm(ReminderAlgorithm.LEITNER, t1)
        val sent = store.pending(alice.account.id)

        // Edición en vuelo mientras la petición viaja al servidor.
        store.setAlgorithm(ReminderAlgorithm.FSRS, t2)

        store.settle(alice.account.id, sent = sent, remote = sent)

        val expected = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, t2)
        assertEquals(expected, store.settings().first())
        assertEquals(expected, store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `remote winner overwrites local and clears pending`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.setAlgorithm(ReminderAlgorithm.LEITNER, t1)
        val sent = store.pending(alice.account.id)
        store.setTime(ReminderTime(7, 0), t2)

        val remoteSettings = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(21, 15), t3)
        store.settle(
            alice.account.id,
            sent = sent,
            remote = ProgressSnapshot(emptyList(), reminderSettings = remoteSettings),
        )

        assertEquals(remoteSettings, store.settings().first())
        assertNull(store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `edit after pending snapshot with nothing sent keeps pending`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        val sent = store.pending(alice.account.id)
        assertNull(sent.reminderSettings)

        // El usuario cambia la hora mientras viaja una sincronización vacía.
        store.setTime(ReminderTime(10, 45), t2)

        store.settle(
            alice.account.id,
            sent = sent,
            remote = ProgressSnapshot(emptyList(), reminderSettings = null),
        )

        val expected = ReminderSettings(ReminderAlgorithm.DEFAULT, ReminderTime(10, 45), t2)
        assertEquals(expected, store.settings().first())
        assertEquals(expected, store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `remote equal to sent clears pending and keeps value`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.setAlgorithm(ReminderAlgorithm.FSRS, t1)
        store.setTime(ReminderTime(6, 15), t2)
        val sent = store.pending(alice.account.id)

        store.settle(
            alice.account.id,
            sent = sent,
            remote = ProgressSnapshot(emptyList(), reminderSettings = sent.reminderSettings),
        )

        val expected = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(6, 15), t2)
        assertEquals(expected, store.settings().first())
        assertNull(store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `remote null keeps local value`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        val local = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(20, 0), t1)
        store.settle(
            alice.account.id,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = local),
        )

        store.settle(
            alice.account.id,
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = null),
        )

        assertEquals(local, store.settings().first())
        assertNull(store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `isolates settings between two users`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.setAlgorithm(ReminderAlgorithm.FSRS, t1)
        store.setTime(ReminderTime(8, 0), t1)

        sessions.save(bob)
        assertEquals(ReminderSettings.DEFAULT, store.settings().first())
        assertNull(store.pending(bob.account.id).reminderSettings)

        store.setAlgorithm(ReminderAlgorithm.LEITNER, t2)
        assertEquals(ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime.DEFAULT, t2), store.settings().first())

        sessions.save(alice)
        assertEquals(ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 0), t1), store.settings().first())
    }

    @Test
    fun `without session emits default and ignores writes`() = runTest {
        val sessions = InMemorySessionStore()
        val store = InMemoryProgressStore(sessions)

        assertEquals(ReminderSettings.DEFAULT, store.settings().first())
        assertFalse(store.setAlgorithm(ReminderAlgorithm.FSRS, t1))
        assertFalse(store.setTime(ReminderTime(9, 0), t1))
        assertEquals(ReminderSettings.DEFAULT, store.settings().first())
    }

    @Test
    fun `unenrolling last course preserves reminderSettings`() = runTest {
        val sessions = InMemorySessionStore().apply { save(alice) }
        val store = InMemoryProgressStore(sessions)
        store.enroll("algoritmos")
        store.setAlgorithm(ReminderAlgorithm.FSRS, t1)

        store.unenroll(alice.account.id, "algoritmos")

        val expected = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, t1)
        assertEquals(expected, store.settings().first())
        assertEquals(expected, store.pending(alice.account.id).reminderSettings)
    }

    @Test
    fun `local winner with untruncated updatedAt keeps pending`() {
        val untruncated = Instant.parse("2026-04-01T11:00:00.123456789Z")
        val localSettings = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), untruncated)
        val local = UserProgress(reminderSettings = localSettings, reminderSettingsPending = true)
        val olderRemote = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)

        val settled = local.settled(
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = olderRemote),
        )

        assertEquals(localSettings, settled.reminderSettings)
        assertTrue(settled.reminderSettingsPending)
        assertEquals(localSettings, settled.pending().reminderSettings)
    }

    @Test
    fun `remote null keeps untruncated local pending`() {
        val untruncated = Instant.parse("2026-04-01T11:00:00.123456789Z")
        val localSettings = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), untruncated)
        val local = UserProgress(reminderSettings = localSettings, reminderSettingsPending = true)

        val settled = local.settled(
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = null),
        )

        assertEquals(localSettings, settled.reminderSettings)
        assertTrue(settled.reminderSettingsPending)
    }

    @Test
    fun `full tie with untruncated local keeps value and pending`() {
        val untruncated = Instant.parse("2026-04-01T11:00:00.123456789Z")
        val truncated = Instant.parse("2026-04-01T11:00:00.123456Z")
        val localSettings = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), untruncated)
        val local = UserProgress(reminderSettings = localSettings, reminderSettingsPending = true)
        val tiedRemote = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), truncated)

        val settled = local.settled(
            sent = ProgressSnapshot(emptyList()),
            remote = ProgressSnapshot(emptyList(), reminderSettings = tiedRemote),
        )

        assertEquals(localSettings, settled.reminderSettings)
        assertTrue(settled.reminderSettingsPending)
    }
}
