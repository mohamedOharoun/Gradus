package es.ulpgc.pamn.dominio.data.reminder

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.data.progress.ANA
import es.ulpgc.pamn.dominio.data.progress.GRAPHS
import es.ulpgc.pamn.dominio.data.progress.RoomProgressRule
import es.ulpgc.pamn.dominio.data.progress.START
import es.ulpgc.pamn.dominio.data.progress.TREES
import es.ulpgc.pamn.dominio.data.progress.failureOf
import es.ulpgc.pamn.dominio.data.progress.uploadAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Escritura, validaciones y atomicidad de RoomReminderStore (recordatorios.md, 3b).
@RunWith(AndroidJUnit4::class)
class RoomReminderStoreTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = RoomReminderStore(progress.database.courseReminderDao(), progress.sessions)

    private val initial = CourseReminder(
        courseId = GRAPHS,
        enabled = true,
        state = ReminderState(
            nextDueAt = Instant.parse("2026-12-20T09:00:00.123456789Z"),
            lastReviewedAt = null,
            memory = MemoryState(
                repetitions = 0,
                lapses = 0,
                intervalDays = 1,
                easeFactor = 2.5,
                leitnerBox = 0,
                fsrs = null,
            ),
        ),
        updatedAt = REMINDER_EDITED_AT,
    )

    private val full = CourseReminder(
        courseId = GRAPHS,
        enabled = false,
        state = ReminderState(
            nextDueAt = Instant.parse("2026-12-27T09:00:00.000000001Z"),
            lastReviewedAt = Instant.parse("2026-12-20T18:30:45.999999999Z"),
            memory = MemoryState(
                repetitions = 3,
                lapses = 2,
                intervalDays = 7,
                easeFactor = 2.36,
                leitnerBox = 2,
                fsrs = FsrsMemory(stability = 7.25, difficulty = 5.5),
            ),
        ),
        updatedAt = REMINDER_EDITED_AT,
    )

    @Test
    fun update_creates_reminder_and_change_receives_null_when_absent() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val received = mutableListOf<CourseReminder?>()

        store.update(GRAPHS) { current ->
            received += current
            full
        }

        assertEquals(listOf<CourseReminder?>(null), received)
        assertEquals(full, store.reminder(GRAPHS).first())
    }

    @Test
    fun update_modifies_existing_reminder_and_change_receives_current() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { initial }
        val received = mutableListOf<CourseReminder?>()

        store.update(GRAPHS) { current ->
            received += current
            full
        }

        assertEquals(listOf<CourseReminder?>(initial), received)
        assertEquals(full, store.reminder(GRAPHS).first())
        assertEquals(1, progress.rowCount("course_reminders"))
    }

    @Test
    fun update_writes_nothing_when_change_returns_null() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        store.update(GRAPHS) { initial }

        store.update(TREES) { null }
        store.update(GRAPHS) { null }

        assertNull(store.reminder(TREES).first())
        assertEquals(initial, store.reminder(GRAPHS).first())
        assertEquals(1, progress.rowCount("course_reminders"))
    }

    // Devolver un recordatorio igual al actual (aunque sea otra instancia) no es un cambio: ni UPDATE
    // (lo detecta un trigger) ni pending. Con un cambio real, sí se escribe una vez y queda pendiente.
    @Test
    fun update_does_not_write_or_mark_pending_when_change_returns_an_equal_reminder() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) { initial }
        assertTrue(isPending())
        progress.uploadAll()
        assertFalse(isPending())
        val db = progress.database.openHelper.writableDatabase
        db.execSQL("CREATE TABLE reminder_writes (what TEXT NOT NULL)")
        db.execSQL(
            "CREATE TRIGGER reminder_row_written AFTER UPDATE ON course_reminders " +
                "BEGIN INSERT INTO reminder_writes VALUES ('reminder'); END",
        )

        store.update(GRAPHS) { it!!.copy() }

        assertEquals(0, progress.rowCount("reminder_writes"))
        assertFalse(isPending())
        assertTrue(progress.store.pending(ANA).isEmpty)

        store.update(GRAPHS) { full }

        assertEquals(1, progress.rowCount("reminder_writes"))
        assertTrue(isPending())
        assertEquals(full, store.reminder(GRAPHS).first())
    }

    private fun isPending(): Boolean =
        progress.database.openHelper.readableDatabase
            .query("SELECT pending FROM course_reminders WHERE course_id = ?", arrayOf(GRAPHS))
            .use {
                assertTrue(it.moveToFirst())
                it.getInt(0) == 1
            }

    @Test
    fun update_with_another_course_id_throws_and_leaves_row_unchanged() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        val otherCourse = initial.copy(courseId = TREES)

        // Sin fila previa: lanza y no crea nada.
        val failureWhenAbsent = failureOf { store.update(GRAPHS) { otherCourse } }
        assertEquals("llegó $failureWhenAbsent", IllegalArgumentException::class.java, failureWhenAbsent?.javaClass)
        assertNull(store.reminder(GRAPHS).first())
        assertEquals(0, progress.rowCount("course_reminders"))

        // Con fila previa: lanza y la fila queda tal cual estaba.
        store.update(GRAPHS) { initial }
        val failureWhenPresent = failureOf { store.update(GRAPHS) { otherCourse } }
        assertEquals("llegó $failureWhenPresent", IllegalArgumentException::class.java, failureWhenPresent?.javaClass)
        assertEquals(initial, store.reminder(GRAPHS).first())
        assertEquals(1, progress.rowCount("course_reminders"))
    }

    @Test
    fun update_without_session_does_nothing_and_does_not_call_change() = runTest {
        var called = false

        store.update(GRAPHS) {
            called = true
            initial
        }

        assertFalse(called)
        assertEquals(0, progress.rowCount("course_reminders"))
    }

    @Test
    fun update_without_enrollment_writes_nothing_does_not_throw_and_does_not_call_change() = runTest {
        progress.logInAs(ANA)
        var called = false

        store.update(GRAPHS) {
            called = true
            initial
        }

        assertFalse(called)
        assertEquals(0, progress.rowCount("course_reminders"))
    }

    // Muchas llamadas concurrentes en hilos reales: la @Transaction serializa lectura y escritura,
    // así que ningún incremento de lapses se pierde.
    @Test
    fun concurrent_updates_on_default_dispatcher_do_not_lose_any_lapse() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.update(GRAPHS) {
            CourseReminder(GRAPHS, enabled = true, state = ReminderState(nextDueAt = START + 1.days), updatedAt = REMINDER_EDITED_AT)
        }

        val updates = 30
        withContext(Dispatchers.Default) {
            repeat(updates) {
                launch {
                    store.update(GRAPHS) { current ->
                        val existing = requireNotNull(current)
                        val memory = existing.state.memory
                        existing.copy(state = existing.state.copy(memory = memory.copy(lapses = memory.lapses + 1)))
                    }
                }
            }
        }

        assertEquals(updates, store.reminder(GRAPHS).first()?.state?.memory?.lapses)
    }
}
