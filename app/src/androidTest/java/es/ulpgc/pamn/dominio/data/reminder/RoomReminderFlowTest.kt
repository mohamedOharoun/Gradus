package es.ulpgc.pamn.dominio.data.reminder

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.data.progress.ANA
import es.ulpgc.pamn.dominio.data.progress.BETO
import es.ulpgc.pamn.dominio.data.progress.GRAPHS
import es.ulpgc.pamn.dominio.data.progress.RoomProgressRule
import es.ulpgc.pamn.dominio.data.progress.START
import es.ulpgc.pamn.dominio.data.progress.TREES
import es.ulpgc.pamn.dominio.data.progress.listenTo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.days

// Flow, sesión, aislamiento entre usuarios y cascada de baja en RoomReminderStore (3b).
@RunWith(AndroidJUnit4::class)
class RoomReminderFlowTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = RoomReminderStore(progress.database.courseReminderDao(), progress.sessions)

    private val graphs = reminderOf(GRAPHS, days = 1, enabled = true)
    private val trees = reminderOf(TREES, days = 2, enabled = true)
    private val algorithms = reminderOf("algorithms", days = 3, enabled = false)

    @Test
    fun reminders_includes_disabled_ones_and_is_sorted_by_course_id() = runTest {
        progress.enrolledAsAna(TREES, GRAPHS, "algorithms")
        store.update(TREES) { trees }
        store.update(GRAPHS) { graphs }
        store.update("algorithms") { algorithms }

        assertEquals(listOf(algorithms, graphs, trees), store.reminders().first())
    }

    @Test
    fun without_session_reminders_emits_empty_and_ends() = runTest {
        assertEquals(listOf(emptyList<CourseReminder>()), store.reminders().toList())
    }

    @Test
    fun without_session_reminder_emits_null_and_ends() = runTest {
        assertEquals(listOf<CourseReminder?>(null), store.reminder(GRAPHS).toList())
    }

    @Test
    fun session_is_read_when_listening_starts_not_when_flow_is_created() = runTest {
        val all = store.reminders()
        val one = store.reminder(GRAPHS)

        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { graphs }

        assertEquals(listOf(graphs), all.first())
        assertEquals(graphs, one.first())
    }

    // Quien ya escucha sigue con Ana aunque entre Beto; los cambios de Beto no llegan y los de Ana sí.
    @Test
    fun who_listens_keeps_the_user_it_started_with() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        store.update(GRAPHS) { graphs }
        val seenAll = listenTo(store.reminders())
        val seenOne = listenTo(store.reminder(GRAPHS))
        assertEquals(listOf(graphs), seenAll.receive())
        assertEquals(graphs, seenOne.receive())

        progress.logInAs(BETO)
        progress.store.enroll(GRAPHS)
        progress.store.enroll(TREES)
        store.update(GRAPHS) { graphs.copy(enabled = false) }
        store.update(TREES) { trees }

        progress.logInAs(ANA)
        val moved = graphs.copy(state = graphs.state.copy(nextDueAt = START + 5.days))
        store.update(GRAPHS) { moved }

        // El siguiente valor de ambos Flow es el cambio de Ana, nunca el de Beto.
        assertEquals(listOf(moved), seenAll.receive())
        assertEquals(moved, seenOne.receive())
    }

    // Escrituras que no cambian el valor (mismo objeto o change devolviendo null) no vuelven a emitir:
    // tras ellas, un cambio centinela debe ser el siguiente valor recibido.
    @Test
    fun writing_same_reminder_or_returning_null_does_not_announce_again() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { graphs }
        val seenAll = listenTo(store.reminders())
        val seenOne = listenTo(store.reminder(GRAPHS))
        assertEquals(listOf(graphs), seenAll.receive())
        assertEquals(graphs, seenOne.receive())

        store.update(GRAPHS) { graphs }
        store.update(GRAPHS) { null }
        val disabled = graphs.copy(enabled = false)
        store.update(GRAPHS) { disabled }

        assertEquals(listOf(disabled), seenAll.receive())
        assertEquals(disabled, seenOne.receive())
    }

    @Test
    fun changing_another_course_or_another_user_does_not_announce_again() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        store.update(GRAPHS) { graphs }
        val seenOne = listenTo(store.reminder(GRAPHS))
        assertEquals(graphs, seenOne.receive())

        store.update(TREES) { trees }
        progress.logInAs(BETO)
        progress.store.enroll(GRAPHS)
        store.update(GRAPHS) { graphs.copy(enabled = false) }

        // Centinela distinto del cambio de Beto para detectar si se colara su valor.
        progress.logInAs(ANA)
        val moved = graphs.copy(state = graphs.state.copy(nextDueAt = START + 5.days))
        store.update(GRAPHS) { moved }

        assertEquals(moved, seenOne.receive())
    }

    // La baja borra el recordatorio por ON DELETE CASCADE y los Flow de Room avisan al instante.
    @Test
    fun unenrolling_makes_reminder_emit_null_and_removes_it_from_reminders() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { graphs }
        val seenAll = listenTo(store.reminders())
        val seenOne = listenTo(store.reminder(GRAPHS))
        assertEquals(listOf(graphs), seenAll.receive())
        assertEquals(graphs, seenOne.receive())

        progress.store.unenroll(ANA, GRAPHS)

        assertEquals(emptyList<CourseReminder>(), seenAll.receive())
        assertNull(seenOne.receive())
    }

    @Test
    fun another_user_does_not_see_reminders() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { graphs }

        progress.logInAs(BETO)
        progress.store.enroll(GRAPHS)

        assertEquals(emptyList<CourseReminder>(), store.reminders().first())
        assertNull(store.reminder(GRAPHS).first())
    }

    private fun reminderOf(courseId: String, days: Int, enabled: Boolean) = CourseReminder(
        courseId = courseId,
        enabled = enabled,
        state = ReminderState(nextDueAt = START + days.days),
        updatedAt = REMINDER_EDITED_AT,
    )
}
