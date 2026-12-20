package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

// RoomProgressStore.enrollments() junta tres flujos (inscripciones, dominados y recordatorios) con
// combine: cada inscripción sale con su pausa y su recordatorio, como InMemoryProgressStore.
@RunWith(AndroidJUnit4::class)
class RoomEnrollmentsReminderFlowTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = progress.store

    @Test
    fun each_enrollment_comes_with_its_pause_and_its_reminder() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        store.setPause(GRAPHS, pauseOf(true, START + 1.minutes))
        progress.reminders.update(TREES) { reminderAt(TREES, START) }

        val byCourse = store.enrollments().first().associateBy { it.enrollment.courseId }

        assertEquals(pauseOf(true, START + 1.minutes), byCourse.getValue(GRAPHS).pause)
        assertNull(byCourse.getValue(GRAPHS).reminder)
        assertNull(byCourse.getValue(TREES).pause)
        assertEquals(reminderAt(TREES, START), byCourse.getValue(TREES).reminder)
    }

    // A diferencia de pending(), enrollments() da todo, esté o no pendiente.
    @Test
    fun the_pause_and_the_reminder_are_emitted_also_when_they_are_not_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))
        progress.reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        progress.uploadAll()
        assertTrue(store.pending(ANA).isEmpty)

        val enrollment = store.enrollments().first().single()

        assertEquals(pauseOf(true), enrollment.pause)
        assertEquals(reminderAt(GRAPHS, START), enrollment.reminder)
    }

    // La baja borra la inscripción y, por cascada, su recordatorio. Los tres Flow de Room se actualizan
    // por separado, así que el combine puede ver un instante con el recordatorio y sin la inscripción:
    // ese recordatorio se descarta sin lanzar (si lanzara, backgroundScope haría fallar el test) y al
    // final llega la lista vacía.
    @Test
    fun unenrolling_with_the_reminder_still_emitted_drops_it_without_failing() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        val seen = listenTo(store.enrollments())
        assertEquals(reminderAt(GRAPHS, START), seen.receive().single().reminder)

        store.unenroll(ANA, GRAPHS)

        // Cualquier emisión intermedia es válida; lo que cuenta es que no lance y que termine vacía.
        do {
            val emitted = seen.receive()
        } while (emitted.isNotEmpty())
        assertEquals(0, progress.rowCount("course_reminders"))
    }

    @Test
    fun a_reminder_of_another_user_does_not_appear() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.sessions.save(sessionOf(BETO))
        progress.store.enroll(GRAPHS)
        progress.reminders.update(GRAPHS) { reminderAt(GRAPHS, START) } // el de beto
        progress.sessions.save(sessionOf(ANA))

        val enrollment = store.enrollments().first().single()

        assertNull(enrollment.reminder)
    }
}
