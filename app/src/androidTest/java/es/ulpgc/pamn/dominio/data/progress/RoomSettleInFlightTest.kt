package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

// settle con pausa y recordatorio sobre Room (sincronizacion-recordatorios.md, D3). Son los mismos
// casos que SettleInFlightTest de sharedLogic con InMemoryProgressStore: Room debe comportarse igual.
// - Lo enviado sale de la cola solo si se envió y su fecha de edición local sigue siendo la enviada.
//   Si lo enviado era null, el pendiente no se toca.
// - Lo remoto se fusiona con LWW: si gana, sobrescribe y deja de estar pendiente; si no, no cambia nada.
@RunWith(AndroidJUnit4::class)
class RoomSettleInFlightTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = progress.store
    private val reminders get() = progress.reminders

    private suspend fun pauseOnDisk() = progress.dao.enrollment(ANA, GRAPHS)!!.pause()

    @Test
    fun a_confirmed_pause_leaves_the_queue() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))

        progress.uploadAll()

        assertTrue(store.pending(ANA).isEmpty)
        assertTrue(store.paused(GRAPHS).first())
    }

    @Test
    fun a_confirmed_reminder_leaves_the_queue() = runTest {
        progress.enrolledAsAna(GRAPHS)
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }

        progress.uploadAll()

        assertTrue(store.pending(ANA).isEmpty)
        assertEquals(reminderAt(GRAPHS, START), reminders.reminder(GRAPHS).first())
    }

    @Test
    fun a_pause_edited_during_the_request_stays_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))
        val sent = store.pending(ANA)
        val edited = pauseOf(false, START + 1.minutes)
        store.setPause(GRAPHS, edited)

        store.settle(ANA, sent, remote = sent)

        assertSameSnapshot(snapshot(enrollment(GRAPHS, START, pause = edited)), store.pending(ANA))
    }

    @Test
    fun a_reminder_edited_during_the_request_stays_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        val sent = store.pending(ANA)
        val edited = reminderAt(GRAPHS, START + 1.minutes, repetitions = 1)
        reminders.update(GRAPHS) { edited }

        store.settle(ANA, sent, remote = sent)

        assertSameSnapshot(snapshot(enrollment(GRAPHS, START, reminder = edited)), store.pending(ANA))
    }

    // Lo enviado era null (sent.pause y sent.reminder son null): no hay fecha que comparar y el
    // pendiente no se toca, aunque la inscripción sí salga de la cola.
    @Test
    fun a_pause_and_a_reminder_made_during_the_request_stay_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val sent = store.pending(ANA)
        assertNull(sent.enrollments.single().pause)
        assertNull(sent.enrollments.single().reminder)
        store.setPause(GRAPHS, pauseOf(true))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }

        store.settle(ANA, sent, remote = sent)

        assertSameSnapshot(
            snapshot(enrollment(GRAPHS, START, pause = pauseOf(true), reminder = reminderAt(GRAPHS, START))),
            store.pending(ANA),
        )
    }

    @Test
    fun a_newer_remote_pause_overwrites_the_local_one_and_clears_its_pending_mark() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.uploadAll()
        store.setPause(GRAPHS, pauseOf(true))
        val remote = pauseOf(false, START + 1.minutes)

        store.settle(ANA, snapshot(), remote = snapshot(enrollment(GRAPHS, START, pause = remote)))

        assertEquals(remote, pauseOnDisk())
        assertTrue(store.pending(ANA).isEmpty)
    }

    @Test
    fun a_newer_remote_reminder_overwrites_the_local_one_and_clears_its_pending_mark() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.uploadAll()
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        val remote = reminderAt(GRAPHS, START + 1.minutes, repetitions = 3)

        store.settle(ANA, snapshot(), remote = snapshot(enrollment(GRAPHS, START, reminder = remote)))

        assertEquals(remote, reminders.reminder(GRAPHS).first())
        assertTrue(store.pending(ANA).isEmpty)
    }

    @Test
    fun a_newer_local_pause_is_left_untouched_and_stays_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.uploadAll()
        val local = pauseOf(true, START + 1.minutes)
        store.setPause(GRAPHS, local)

        store.settle(ANA, snapshot(), remote = snapshot(enrollment(GRAPHS, START, pause = pauseOf(false))))

        assertSameSnapshot(snapshot(enrollment(GRAPHS, START, pause = local)), store.pending(ANA))
    }

    @Test
    fun a_newer_local_reminder_is_left_untouched_and_stays_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.uploadAll()
        val local = reminderAt(GRAPHS, START + 1.minutes)
        reminders.update(GRAPHS) { local }

        store.settle(
            ANA,
            snapshot(),
            remote = snapshot(enrollment(GRAPHS, START, reminder = reminderAt(GRAPHS, START, repetitions = 5))),
        )

        assertSameSnapshot(snapshot(enrollment(GRAPHS, START, reminder = local)), store.pending(ANA))
    }

    // Empate exacto de fechas: gana paused = local || remoto, así que la pausa remota se impone.
    @Test
    fun a_remote_pause_winning_a_date_tie_overwrites_a_local_resume() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))
        progress.uploadAll()
        store.setPause(GRAPHS, pauseOf(false, START + 1.minutes))

        val remote = snapshot(enrollment(GRAPHS, START, pause = pauseOf(true, START + 1.minutes)))
        store.settle(ANA, snapshot(), remote = remote)

        assertTrue(store.paused(GRAPHS).first())
        assertTrue(store.pending(ANA).isEmpty)
    }

    // El servidor nunca borra por un null: tampoco el móvil.
    @Test
    fun a_remote_without_pause_or_reminder_keeps_the_local_ones() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        progress.uploadAll()

        store.settle(ANA, snapshot(), remote = snapshot(enrollment(GRAPHS, START)))

        assertTrue(store.paused(GRAPHS).first())
        assertEquals(reminderAt(GRAPHS, START), reminders.reminder(GRAPHS).first())
    }

    @Test
    fun a_course_new_from_the_server_brings_its_pause_and_reminder_without_pending() = runTest {
        progress.logInAs(ANA)
        val remote = snapshot(
            enrollment(GRAPHS, START, pause = pauseOf(true), reminder = reminderAt(GRAPHS, START)),
        )

        store.settle(ANA, snapshot(), remote = remote)

        assertTrue(store.paused(GRAPHS).first())
        assertEquals(reminderAt(GRAPHS, START), reminders.reminder(GRAPHS).first())
        assertTrue(store.pending(ANA).isEmpty)
    }

    @Test
    fun settling_twice_with_the_same_answer_leaves_the_same_rows() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true))
        store.setPause(GRAPHS, pauseOf(false, START + 1.minutes))
        reminders.update(GRAPHS) { reminderAt(GRAPHS, START) }
        val sent = store.pending(ANA)
        assertEquals(pauseOf(false, START + 1.minutes), sent.enrollments.single().pause)
        val remote = snapshot(
            enrollment(
                GRAPHS,
                START,
                pause = pauseOf(true),
                reminder = reminderAt(GRAPHS, START + 2.minutes, repetitions = 1),
            ),
        )

        store.settle(ANA, sent, remote)
        val once = progress.allRows()
        store.settle(ANA, sent, remote)

        assertEquals(once, progress.allRows())
    }

    // Una confirmación vieja de otra pausa (otra fecha) no saca de la cola la pausa actual.
    @Test
    fun a_sent_pause_with_another_date_does_not_unqueue_the_current_one() = runTest {
        progress.enrolledAsAna(GRAPHS)
        store.setPause(GRAPHS, pauseOf(true, START + 5.minutes))
        val staleSent = snapshot(enrollment(GRAPHS, START, pause = pauseOf(true, START)))

        store.settle(ANA, staleSent, remote = snapshot())

        assertFalse(store.pending(ANA).isEmpty)
        assertEquals(pauseOf(true, START + 5.minutes), store.pending(ANA).enrollments.single().pause)
    }
}
