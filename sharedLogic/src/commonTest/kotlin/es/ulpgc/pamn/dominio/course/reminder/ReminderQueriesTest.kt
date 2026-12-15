package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.START
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

// dueReminders y nextTriggerInstant (recordatorios.md, subpaso 2b).
class ReminderQueriesTest {

    private val now = START

    @Test
    fun `dueReminders excludes disabled and paused reminders`() {
        val reminders = listOf(
            reminderOf("activo", now - 1.hours),
            reminderOf("desactivado", now - 1.hours, enabled = false),
            reminderOf("pausado", now - 1.hours),
        )

        val due = dueReminders(reminders, pausedCourseIds = setOf("pausado"), now = now)

        assertEquals(listOf("activo"), due.map { it.courseId })
    }

    @Test
    fun `dueReminders excludes reminders not yet due`() {
        val reminders = listOf(reminderOf("vencido", now - 1.hours), reminderOf("futuro", now + 1.hours))

        assertEquals(listOf("vencido"), dueReminders(reminders, emptySet(), now).map { it.courseId })
    }

    @Test
    fun `dueReminders sorts by due date and then by course id`() {
        val reminders = listOf(
            reminderOf("c", now - 1.hours),
            reminderOf("b", now - 2.hours),
            reminderOf("a", now - 1.hours),
        )

        assertEquals(listOf("b", "a", "c"), dueReminders(reminders, emptySet(), now).map { it.courseId })
    }

    @Test
    fun `a reminder due exactly now is due`() {
        val reminders = listOf(reminderOf("grafos", now))

        assertEquals(reminders, dueReminders(reminders, emptySet(), now))
    }

    @Test
    fun `a reminder due exactly now is not a future trigger`() {
        assertNull(nextTriggerInstant(listOf(reminderOf("grafos", now)), emptySet(), now))
    }

    @Test
    fun `nextTriggerInstant gives the earliest future date even with due reminders`() {
        val reminders = listOf(
            reminderOf("vencido", now - 1.hours),
            reminderOf("tarde", now + 3.hours),
            reminderOf("pronto", now + 2.hours),
        )

        assertEquals(now + 2.hours, nextTriggerInstant(reminders, emptySet(), now))
    }

    @Test
    fun `nextTriggerInstant excludes disabled and paused reminders`() {
        val reminders = listOf(
            reminderOf("desactivado", now + 1.hours, enabled = false),
            reminderOf("pausado", now + 2.hours),
            reminderOf("activo", now + 3.hours),
        )

        assertEquals(now + 3.hours, nextTriggerInstant(reminders, setOf("pausado"), now))
    }

    @Test
    fun `nextTriggerInstant is null when every reminder is due`() {
        val reminders = listOf(reminderOf("a", now - 1.hours), reminderOf("b", now - 2.hours))

        assertNull(nextTriggerInstant(reminders, emptySet(), now))
    }

    @Test
    fun `nextTriggerInstant is null without reminders`() {
        assertNull(nextTriggerInstant(emptyList(), emptySet(), now))
    }
}
