package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// course_reminders cuelga de enrollments con ON DELETE CASCADE. Ninguna escritura sobre la inscripción
// (volver a inscribirse, pausar, reanudar, fusionar lo que llega del servidor) puede hacerse con un
// DELETE + INSERT ni con REPLACE: eso borraría el recordatorio por cascada.
@RunWith(AndroidJUnit4::class)
class RoomReminderCascadeTest {

    @get:Rule
    val progress = RoomProgressRule()

    @Test
    fun enrollment_writes_never_delete_an_existing_reminder() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.reminders.update(GRAPHS) { reminderAt(GRAPHS, START + 1.minutes, repetitions = 2) }
        val saved = progress.reminders.reminder(GRAPHS).first()
        assertNotNull(saved)
        val savedRow = reminderRows()

        progress.store.enroll(GRAPHS)
        progress.store.enroll(GRAPHS)
        progress.store.setPause(GRAPHS, pauseOf(true, START + 2.minutes))
        progress.store.setPause(GRAPHS, pauseOf(false, START + 3.minutes))
        // El servidor trae la inscripción con una fecha anterior (se adopta) y una pausa más nueva (gana).
        val remote = snapshot(enrollment(GRAPHS, START - 5.minutes, pause = pauseOf(true, START + 1.hours)))
        progress.store.settle(ANA, sent = snapshot(), remote = remote)

        assertEquals(START - 5.minutes, progress.dao.enrollment(ANA, GRAPHS)!!.enrolledAt)
        assertEquals(pauseOf(true, START + 1.hours), progress.dao.enrollment(ANA, GRAPHS)!!.pause())
        assertEquals(saved, progress.reminders.reminder(GRAPHS).first())
        assertEquals(1, progress.rowCount("course_reminders"))
        assertEquals(savedRow, reminderRows())
    }

    // La fila entera (con pending y updated_at), no solo el dominio.
    private fun reminderRows() = progress.allRows().filter { it.startsWith("course_reminders:") }
}
