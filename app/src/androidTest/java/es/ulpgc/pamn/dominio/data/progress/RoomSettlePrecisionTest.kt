package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

// Precisión de las fechas de edición (sincronizacion-recordatorios.md, D3). InstantConverter guarda cada
// Instant como NANOSEGUNDOS desde 1970, sin perder nada; el servidor las redondea (trunca) a
// microsegundos. Estos tests comprueban que esa diferencia no produce un «ping-pong»: tras confirmar,
// settle deja pending = 0, NO reescribe el valor de la pausa ni del recordatorio, y repetir el mismo
// settle no cambia nada. «No reescribe» se comprueba con triggers de SQLite que apuntan cada UPDATE de
// las columnas de valor (el desmarcado de pending no las toca).
@RunWith(AndroidJUnit4::class)
class RoomSettlePrecisionTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = progress.store
    private val reminders get() = progress.reminders

    @Before
    fun installWriteTriggers() {
        val db = progress.database.openHelper.writableDatabase
        db.execSQL("CREATE TABLE value_writes (what TEXT NOT NULL)")
        db.execSQL(
            "CREATE TRIGGER pause_value_written AFTER UPDATE OF paused, paused_updated_at ON enrollments " +
                "BEGIN INSERT INTO value_writes VALUES ('pause'); END",
        )
        db.execSQL(
            "CREATE TRIGGER reminder_value_written AFTER UPDATE OF next_due_at ON course_reminders " +
                "BEGIN INSERT INTO value_writes VALUES ('reminder'); END",
        )
    }

    private fun valueWrites() = progress.rowCount("value_writes")

    // El servidor ya tenía lo mismo y lo devuelve con microsegundos (lo que de verdad se envió).
    // Los triggers también cuentan las escrituras de las propias ediciones: se compara contra ese total
    // para comprobar que settle no añade ninguna.
    @Test
    fun an_edit_with_microseconds_confirmed_by_the_server_leaves_pending_zero_and_rewrites_nothing() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, EnrollmentPause(true, MICROS))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, MICROS) }
        val sent = store.pending(ANA)
        assertEquals(EnrollmentPause(true, MICROS), sent.enrollments.single().pause)
        assertEquals(reminderAt(GRAPHS, MICROS), sent.enrollments.single().reminder)
        val writesByTheEdits = valueWrites()

        store.settle(ANA, sent, remote = sent)

        assertTrue(store.pending(ANA).isEmpty)
        assertEquals(writesByTheEdits, valueWrites())
        val afterFirst = progress.allRows()

        store.settle(ANA, sent, remote = sent)

        assertEquals(afterFirst, progress.allRows())
        assertEquals(writesByTheEdits, valueWrites())
        assertEquals(EnrollmentPause(true, MICROS), progress.dao.enrollment(ANA, GRAPHS)!!.pause())
        assertEquals(reminderAt(GRAPHS, MICROS), reminders.reminder(GRAPHS).first())
    }

    // Una edición con nanosegundos se envía tal cual; el servidor la guarda truncada a microsegundos y
    // la devuelve así. La local (más nueva por unos nanosegundos) gana: ni se reescribe ni se vuelve a
    // subir, aunque las dos fechas ya no sean iguales.
    @Test
    fun an_edit_with_nanoseconds_answered_truncated_by_the_server_is_not_rewritten_nor_requeued() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, EnrollmentPause(true, NANOS))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, NANOS) }
        val sent = store.pending(ANA)
        val answeredByServer = snapshot(
            enrollment(
                GRAPHS,
                START,
                pause = EnrollmentPause(true, MICROS),
                reminder = reminderAt(GRAPHS, MICROS),
            ),
        )
        val writesByTheEdits = valueWrites()

        store.settle(ANA, sent, remote = answeredByServer)

        assertTrue(store.pending(ANA).isEmpty)
        assertEquals(writesByTheEdits, valueWrites())
        val afterFirst = progress.allRows()
        assertEquals(EnrollmentPause(true, NANOS), progress.dao.enrollment(ANA, GRAPHS)!!.pause())

        store.settle(ANA, sent, remote = answeredByServer)

        assertEquals(afterFirst, progress.allRows())
        assertEquals(writesByTheEdits, valueWrites())
    }

    // Contraste: si el servidor devuelve algo que SÍ gana, se reescribe (el test no es vacío).
    @Test
    fun a_newer_remote_edit_is_written_once_and_the_second_settle_does_not_write_again() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, EnrollmentPause(false, MICROS))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, MICROS) }
        val sent = store.pending(ANA)
        val newer = Instant.parse("2026-11-25T10:00:01.000001Z")
        val remote = snapshot(
            enrollment(GRAPHS, START, pause = EnrollmentPause(true, newer), reminder = reminderAt(GRAPHS, newer, repetitions = 1)),
        )

        store.settle(ANA, sent, remote)

        assertEquals(2, valueWrites())
        assertTrue(store.pending(ANA).isEmpty)

        store.settle(ANA, sent, remote)

        assertEquals(2, valueWrites())
    }

    private companion object {
        val MICROS: Instant = Instant.parse("2026-11-25T10:00:00.123456Z")
        val NANOS: Instant = Instant.parse("2026-11-25T10:00:00.123456789Z")
    }
}
