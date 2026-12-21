package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Instant

// Tests de la función pura LWW para ReminderSettings (sincronizacion-preferencias-recordatorios.md, D2).
class ReminderSettingsMergeTest {

    private val t1 = Instant.parse("2026-04-01T10:00:00Z")
    private val t2 = Instant.parse("2026-04-01T11:00:00Z")

    @Test
    fun `newer wins and older loses`() {
        val older = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)
        val newer = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), t2)

        assertEquals(newer, mergeReminderSettings(existing = older, incoming = newer))
        assertEquals(newer, mergeReminderSettings(existing = newer, incoming = older))
    }

    @Test
    fun `null loses on left and right`() {
        val value = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 15), t1)

        assertEquals(value, mergeReminderSettings(existing = null, incoming = value))
        assertEquals(value, mergeReminderSettings(existing = value, incoming = null))
    }

    @Test
    fun `null with null returns null`() {
        assertNull(mergeReminderSettings(existing = null, incoming = null))
    }

    @Test
    fun `tie broken by algorithm`() {
        val sm2 = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(7, 0), t1)
        val leitner = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(22, 59), t1)
        val fsrs = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(23, 59), t1)

        assertEquals(sm2, mergeReminderSettings(leitner, sm2))
        assertEquals(sm2, mergeReminderSettings(sm2, leitner))
        assertEquals(leitner, mergeReminderSettings(fsrs, leitner))
        assertEquals(leitner, mergeReminderSettings(leitner, fsrs))
        assertEquals(sm2, mergeReminderSettings(fsrs, sm2))
        assertEquals(sm2, mergeReminderSettings(sm2, fsrs))
    }

    @Test
    fun `tie broken by hour`() {
        val earlier = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(8, 59), t1)
        val later = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 0), t1)

        assertEquals(later, mergeReminderSettings(earlier, later))
        assertEquals(later, mergeReminderSettings(later, earlier))
    }

    @Test
    fun `tie broken by minute`() {
        val earlier = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(14, 15), t1)
        val later = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(14, 45), t1)

        assertEquals(later, mergeReminderSettings(earlier, later))
        assertEquals(later, mergeReminderSettings(later, earlier))
    }

    @Test
    fun `full tie keeps existing`() {
        val existing = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)
        val incoming = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)

        assertSame(existing, mergeReminderSettings(existing, incoming))
    }

    @Test
    fun `merge is commutative`() {
        val pairs = listOf(
            ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1) to
                ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 0), t2),
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(10, 0), t1) to
                ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(10, 0), t1),
            ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(8, 30), t1) to
                ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(18, 0), t1),
            ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(8, 15), t1) to
                ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(8, 45), t1),
            null to ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 0), t1),
        )

        pairs.forEach { (a, b) ->
            assertEquals(mergeReminderSettings(a, b), mergeReminderSettings(b, a))
        }
    }

    @Test
    fun `merge is idempotent`() {
        val a = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 30), t1)
        val b = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(21, 0), t2)

        assertEquals(a, mergeReminderSettings(a, a))
        val merged = mergeReminderSettings(a, b)
        assertEquals(merged, mergeReminderSettings(merged, b))
        assertEquals(merged, mergeReminderSettings(merged, a))
    }

    @Test
    fun `truncates updatedAt to micros`() {
        val withNanos = Instant.parse("2026-04-01T10:00:00.123456789Z")
        val truncated = Instant.parse("2026-04-01T10:00:00.123456Z")
        val a = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(10, 0), withNanos)
        val b = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(10, 0), truncated)

        // Tras truncar a microsegundos, ambos empatan en fecha y desempata el algoritmo (SM2 > FSRS).
        assertEquals(b, mergeReminderSettings(a, b))
        assertEquals(b, mergeReminderSettings(b, a))
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(10, 0), truncated),
            mergeReminderSettings(null, a),
        )
    }

    @Test
    fun `remoteWins is true when remote is newer`() {
        val local = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)
        val remote = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(8, 30), t2)

        assertTrue(remoteWins(local, remote))
        assertFalse(remoteWins(remote, local))
    }

    @Test
    fun `remoteWins is false when remote is null`() {
        val local = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(9, 15), t1)

        assertFalse(remoteWins(local, null))
        assertFalse(remoteWins(null, null))
    }

    @Test
    fun `remoteWins is true when local is null and remote exists`() {
        val remote = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(21, 0), t1)

        assertTrue(remoteWins(null, remote))
    }

    @Test
    fun `remoteWins is false on full tie`() {
        val local = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)
        val remote = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), t1)

        assertFalse(remoteWins(local, remote))
    }

    @Test
    fun `remoteWins ignores sub micro differences`() {
        val withNanos = Instant.parse("2026-04-01T10:00:00.123456789Z")
        val truncated = Instant.parse("2026-04-01T10:00:00.123456Z")
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(10, 0), withNanos)
        val remoteSame = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(10, 0), truncated)
        val remoteHigherAlgo = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(10, 0), truncated)

        assertFalse(remoteWins(local, remoteSame))
        assertTrue(remoteWins(local, remoteHigherAlgo))
    }
}
