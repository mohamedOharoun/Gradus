package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Fusión LWW del recordatorio (sincronizacion-recordatorios.md, D3), idéntica a la del servidor:
// fecha de edición → repeticiones + olvidos en 64 bits → activado → se queda el existente.
class ReminderLwwTest {

    private val due = at("2026-12-01T08:00:00Z")
    private val edited = at("2026-11-30T10:00:00Z")

    private fun reminder(
        updatedAt: Instant = edited,
        enabled: Boolean = true,
        repetitions: Int = 0,
        lapses: Int = 0,
        dueAt: Instant = due,
        courseId: String = "grafos",
    ) = reminderOf(courseId, dueAt, enabled, memory = MemoryState(repetitions, lapses), updatedAt = updatedAt)

    @Test
    fun `the local reminder wins when it is newer`() {
        val local = reminder(updatedAt = edited + 1.minutes)
        assertSame(local, mergeReminder(existing = local, incoming = reminder()))
    }

    @Test
    fun `the remote reminder wins when it is newer`() {
        val remote = reminder(updatedAt = edited + 1.minutes)
        assertSame(remote, mergeReminder(existing = reminder(), incoming = remote))
    }

    @Test
    fun `a newer reminder wins even with fewer practices`() {
        val remote = reminder(updatedAt = edited + 1.minutes, repetitions = 0)
        assertSame(remote, mergeReminder(existing = reminder(repetitions = 9), incoming = remote))
    }

    @Test
    fun `a missing remote reminder loses against the local one`() {
        val local = reminder()
        assertSame(local, mergeReminder(existing = local, incoming = null))
    }

    @Test
    fun `a missing local reminder loses against the remote one`() {
        val remote = reminder()
        assertSame(remote, mergeReminder(existing = null, incoming = remote))
    }

    @Test
    fun `two missing reminders stay missing`() {
        assertNull(mergeReminder(existing = null, incoming = null))
    }

    @Test
    fun `on a date tie the remote reminder with more practices wins`() {
        val remote = reminder(repetitions = 2, lapses = 1)
        assertSame(remote, mergeReminder(existing = reminder(repetitions = 2), incoming = remote))
    }

    @Test
    fun `on a date tie the local reminder with more practices wins`() {
        val local = reminder(repetitions = 3)
        assertSame(local, mergeReminder(existing = local, incoming = reminder(repetitions = 2)))
    }

    @Test
    fun `on a date tie lapses count as practices`() {
        val remote = reminder(repetitions = 1, lapses = 3)
        assertSame(remote, mergeReminder(existing = reminder(repetitions = 3), incoming = remote))
    }

    @Test
    fun `the practice count does not overflow at the integer limit`() {
        val remote = reminder(repetitions = Int.MAX_VALUE, lapses = 1)
        assertSame(remote, mergeReminder(existing = reminder(repetitions = Int.MAX_VALUE), incoming = remote))
    }

    @Test
    fun `on a practice tie an enabled remote reminder wins`() {
        val remote = reminder(enabled = true)
        assertSame(remote, mergeReminder(existing = reminder(enabled = false), incoming = remote))
    }

    @Test
    fun `on a practice tie an enabled local reminder wins`() {
        val local = reminder(enabled = true)
        assertSame(local, mergeReminder(existing = local, incoming = reminder(enabled = false)))
    }

    @Test
    fun `on a total tie the existing reminder is kept`() {
        val local = reminder(dueAt = due)
        val remote = reminder(dueAt = due + 1.minutes)
        assertSame(local, mergeReminder(existing = local, incoming = remote))
    }

    @Test
    fun `reminders of different courses cannot be merged`() {
        assertFailsWith<IllegalArgumentException> {
            mergeReminder(existing = reminder(courseId = "grafos"), incoming = reminder(courseId = "arboles"))
        }
    }
}
