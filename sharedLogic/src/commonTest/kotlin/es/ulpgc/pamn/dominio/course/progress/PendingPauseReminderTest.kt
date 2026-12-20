package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.reminderOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

// pending() con pausa y recordatorio (sincronizacion-recordatorios.md, D1): la inscripción viaja si
// algo suyo está pendiente, y en lo que no está pendiente va null («sin cambio que subir»).
class PendingPauseReminderTest {

    private val reminder = reminderOf("grafos", START + 1.days)

    @Test
    fun `a pending pause alone puts its enrollment in the queue`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()

        fixture.store.setPause("grafos", pauseOf(true))

        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = pauseOf(true))), fixture.store.pending("ana"))
    }

    @Test
    fun `a pending reminder alone puts its enrollment in the queue`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()

        fixture.store.update("grafos") { reminder }

        assertSameSnapshot(snapshot(enrollment("grafos", START, reminder = reminder)), fixture.store.pending("ana"))
    }

    @Test
    fun `a new enrollment travels with its pending pause and reminder`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")

        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.update("grafos") { reminder }

        assertSameSnapshot(
            snapshot(enrollment("grafos", START, pause = pauseOf(true), reminder = reminder)),
            fixture.store.pending("ana"),
        )
    }

    @Test
    fun `an uploaded pause travels as null when only the reminder is pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.uploadAll()

        fixture.store.update("grafos") { reminder }

        assertSameSnapshot(snapshot(enrollment("grafos", START, reminder = reminder)), fixture.store.pending("ana"))
    }

    @Test
    fun `an uploaded reminder travels as null when only the pause is pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.update("grafos") { reminder }
        fixture.uploadAll()

        fixture.store.setPause("grafos", pauseOf(true))

        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = pauseOf(true))), fixture.store.pending("ana"))
    }

    @Test
    fun `uploaded pause and reminder travel as null with a pending module`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.update("grafos") { reminder }
        fixture.uploadAll()

        fixture.clock.time = START + 1.minutes
        fixture.store.markMastered("grafos", "bfs")

        assertSameSnapshot(snapshot(enrollment("grafos", START, "bfs" to START + 1.minutes)), fixture.store.pending("ana"))
    }
}
