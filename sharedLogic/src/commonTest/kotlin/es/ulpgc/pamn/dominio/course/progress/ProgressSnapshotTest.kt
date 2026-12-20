package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.reminderOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// isEmpty dice si hay algo que subir (ProgressSync llama al servidor igual: B-10). El recordatorio
// que viaja en una inscripción es siempre el de su curso.
class ProgressSnapshotTest {

    @Test
    fun `a snapshot without enrollments is empty`() {
        assertTrue(snapshot().isEmpty)
    }

    @Test
    fun `a snapshot with an enrollment is not empty`() {
        assertFalse(snapshot(enrollment("grafos", START)).isEmpty)
    }

    @Test
    fun `an enrollment carries the reminder of its own course`() {
        val reminder = reminderOf("grafos", START)
        assertEquals(reminder, EnrollmentSnapshot(Enrollment("grafos", START), emptyList(), null, reminder).reminder)
    }

    @Test
    fun `an enrollment rejects the reminder of another course`() {
        assertFailsWith<IllegalArgumentException> {
            EnrollmentSnapshot(Enrollment("grafos", START), emptyList(), null, reminderOf("arboles", START))
        }
    }
}
