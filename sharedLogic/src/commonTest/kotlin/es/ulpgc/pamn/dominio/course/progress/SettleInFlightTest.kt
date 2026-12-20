package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.reminderOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// settle con pausa y recordatorio (sincronizacion-recordatorios.md, D3):
// - Lo enviado sale de la cola solo si la fecha de edición local sigue siendo la enviada.
// - Lo remoto se fusiona con LWW: si gana, sobrescribe y deja de estar pendiente; si no, nada cambia.
class SettleInFlightTest {

    private val due = START + 1.days
    private fun reminderAt(updatedAt: Instant, repetitions: Int = 0) =
        reminderOf("grafos", due, memory = MemoryState(repetitions = repetitions), updatedAt = updatedAt)

    @Test
    fun `a confirmed pause leaves the queue`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))

        fixture.uploadAll()

        assertTrue(fixture.store.pending("ana").isEmpty)
        assertTrue(fixture.store.paused("grafos").first())
    }

    @Test
    fun `a confirmed reminder leaves the queue`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.update("grafos") { reminderAt(START) }

        fixture.uploadAll()

        assertTrue(fixture.store.pending("ana").isEmpty)
        assertEquals(reminderAt(START), fixture.store.reminder("grafos").first())
    }

    @Test
    fun `a pause edited during the request stays pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        val sent = fixture.store.pending("ana")
        val edited = pauseOf(false, START + 1.minutes)
        fixture.store.setPause("grafos", edited)

        fixture.store.settle("ana", sent, remote = sent)

        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = edited)), fixture.store.pending("ana"))
    }

    @Test
    fun `a reminder edited during the request stays pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.update("grafos") { reminderAt(START) }
        val sent = fixture.store.pending("ana")
        val edited = reminderAt(START + 1.minutes, repetitions = 1)
        fixture.store.update("grafos") { edited }

        fixture.store.settle("ana", sent, remote = sent)

        assertSameSnapshot(snapshot(enrollment("grafos", START, reminder = edited)), fixture.store.pending("ana"))
    }

    @Test
    fun `a pause and a reminder made during the request stay pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        val sent = fixture.store.pending("ana")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.update("grafos") { reminderAt(START) }

        fixture.store.settle("ana", sent, remote = sent)

        assertSameSnapshot(
            snapshot(enrollment("grafos", START, pause = pauseOf(true), reminder = reminderAt(START))),
            fixture.store.pending("ana"),
        )
    }

    @Test
    fun `a newer remote pause overwrites the local one and clears its pending mark`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()
        fixture.store.setPause("grafos", pauseOf(true))
        val remote = pauseOf(false, START + 1.minutes)

        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("grafos", START, pause = remote)))

        assertEquals(remote, fixture.store.progressOf("ana").courses.getValue("grafos").pause)
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `a newer remote reminder overwrites the local one and clears its pending mark`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()
        fixture.store.update("grafos") { reminderAt(START) }
        val remote = reminderAt(START + 1.minutes, repetitions = 3)

        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("grafos", START, reminder = remote)))

        assertEquals(remote, fixture.store.reminder("grafos").first())
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `a newer local pause is left untouched and stays pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()
        val local = pauseOf(true, START + 1.minutes)
        fixture.store.setPause("grafos", local)

        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("grafos", START, pause = pauseOf(false))))

        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = local)), fixture.store.pending("ana"))
    }

    @Test
    fun `a newer local reminder is left untouched and stays pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()
        val local = reminderAt(START + 1.minutes)
        fixture.store.update("grafos") { local }

        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("grafos", START, reminder = reminderAt(START, 5))))

        assertSameSnapshot(snapshot(enrollment("grafos", START, reminder = local)), fixture.store.pending("ana"))
    }

    // Empate exacto de fechas: gana paused = local || remoto, así que la pausa remota se impone.
    @Test
    fun `a remote pause winning a date tie overwrites a local resume`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.uploadAll()
        fixture.store.setPause("grafos", pauseOf(false, START + 1.minutes))

        val remote = snapshot(enrollment("grafos", START, pause = pauseOf(true, START + 1.minutes)))
        fixture.store.settle("ana", snapshot(), remote = remote)

        assertTrue(fixture.store.paused("grafos").first())
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    // El servidor nunca borra por un null: tampoco el móvil.
    @Test
    fun `a remote without pause or reminder keeps the local ones`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.update("grafos") { reminderAt(START) }
        fixture.uploadAll()

        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("grafos", START)))

        assertTrue(fixture.store.paused("grafos").first())
        assertEquals(reminderAt(START), fixture.store.reminder("grafos").first())
    }

    @Test
    fun `a course new from the server brings its pause and reminder without pending`() = runTest {
        val fixture = ProgressFixture().loggedInAsAna()
        val remote = snapshot(enrollment("grafos", START, pause = pauseOf(true), reminder = reminderAt(START)))

        fixture.store.settle("ana", snapshot(), remote = remote)

        assertTrue(fixture.store.paused("grafos").first())
        assertEquals(reminderAt(START), fixture.store.reminder("grafos").first())
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `settling twice with the same answer leaves the same state`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.setPause("grafos", pauseOf(false, START + 1.minutes))
        fixture.store.update("grafos") { reminderAt(START) }
        val sent = fixture.store.pending("ana")
        assertEquals(pauseOf(false, START + 1.minutes), sent.enrollments.single().pause)
        val remote = snapshot(
            enrollment("grafos", START, pause = pauseOf(true), reminder = reminderAt(START + 2.minutes, repetitions = 1)),
        )

        fixture.store.settle("ana", sent, remote)
        val once = fixture.store.progressOf("ana")
        fixture.store.settle("ana", sent, remote)

        assertEquals(once, fixture.store.progressOf("ana"))
    }
}
