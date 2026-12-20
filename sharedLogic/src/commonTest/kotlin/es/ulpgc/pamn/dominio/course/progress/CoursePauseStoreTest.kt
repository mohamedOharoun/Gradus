package es.ulpgc.pamn.dominio.course.progress

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

// Contrato del puerto CoursePauseStore (recordatorios.md, subpaso 2a; sincronizacion-recordatorios.md, Paso 3).
class CoursePauseStoreTest {

    @Test
    fun `enrolling starts the course unpaused`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos").store

        assertFalse(store.paused("grafos").first())
        assertEquals(emptySet(), store.pausedCourseIds().first())
    }

    @Test
    fun `pausing and resuming update both paused and pausedCourseIds`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos").store
        val seenPaused = listenTo(store.paused("grafos"))
        val seenIds = listenTo(store.pausedCourseIds())

        store.setPause("grafos", pauseOf(true))
        advance()
        store.setPause("grafos", pauseOf(false))
        advance()

        assertEquals(listOf(false, true, false), seenPaused)
        assertEquals(listOf(emptySet(), setOf("grafos"), emptySet()), seenIds)
    }

    @Test
    fun `pausing one course does not affect another`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos", "arboles").store

        store.setPause("grafos", pauseOf(true))

        assertTrue(store.paused("grafos").first())
        assertFalse(store.paused("arboles").first())
        assertEquals(setOf("grafos"), store.pausedCourseIds().first())
    }

    // Se parte de la cola vacía (todo subido) para comprobar que pausar y reanudar solo dejan
    // pendiente la pausa (sincronizacion-recordatorios.md, D1): ni la inscripción ni los módulos.
    @Test
    fun `pausing keeps enrollment and mastered modules and queues only the pause`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.markMastered("grafos", "bfs")
        fixture.uploadAll()
        assertSameSnapshot(snapshot(), fixture.store.pending("ana"))

        fixture.store.setPause("grafos", pauseOf(true))

        assertTrue(fixture.store.enrolled("grafos").first())
        assertEquals(setOf("bfs"), fixture.store.mastered("grafos").first())
        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = pauseOf(true))), fixture.store.pending("ana"))

        val resumed = pauseOf(false, START + 1.minutes)
        fixture.store.setPause("grafos", resumed)
        assertSameSnapshot(snapshot(enrollment("grafos", START, pause = resumed)), fixture.store.pending("ana"))
    }

    @Test
    fun `pausing an unenrolled course does nothing and does not enroll`() = runTest {
        val store = ProgressFixture().loggedInAsAna().store

        store.setPause("grafos", pauseOf(true))
        store.setPause("grafos", pauseOf(false))

        assertFalse(store.paused("grafos").first())
        assertEquals(emptySet(), store.pausedCourseIds().first())
        assertFalse(store.enrolled("grafos").first())
        assertSameSnapshot(snapshot(), store.pending("ana"))
    }

    @Test
    fun `without session paused emits false and ends`() = runTest {
        val store = ProgressFixture().store

        assertEquals(listOf(false), store.paused("grafos").toList())
    }

    @Test
    fun `without session pausedCourseIds emits empty and ends`() = runTest {
        val store = ProgressFixture().store

        assertEquals(listOf(emptySet()), store.pausedCourseIds().toList())
    }

    @Test
    fun `without session setPause throws IllegalStateException`() = runTest {
        val store = ProgressFixture().store

        assertFailsWith<IllegalStateException> { store.setPause("grafos", pauseOf(true)) }
    }

    @Test
    fun `another user does not see paused courses`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))

        fixture.logInAs("beto")
        fixture.store.enroll("grafos")

        assertFalse(fixture.store.paused("grafos").first())
        assertEquals(emptySet(), fixture.store.pausedCourseIds().first())
    }

    // Quien ya escucha sigue con Ana aunque entre Beto: los cambios de Beto no llegan y la baja
    // de Ana sí.
    @Test
    fun `who listens keeps the user it started with`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        val seenPaused = listenTo(fixture.store.paused("grafos"))
        val seenIds = listenTo(fixture.store.pausedCourseIds())

        fixture.logInAs("beto")
        fixture.store.enroll("grafos")
        fixture.store.enroll("arboles")
        fixture.store.setPause("arboles", pauseOf(true))
        advance()
        assertEquals(listOf(true), seenPaused)
        assertEquals(listOf(setOf("grafos")), seenIds)

        fixture.store.unenroll("ana", "grafos")
        advance()

        assertEquals(listOf(true, false), seenPaused)
        assertEquals(listOf(setOf("grafos"), emptySet()), seenIds)
    }

    // El Flow se puede crear antes y escuchar después: manda el usuario de cuando empieza a escuchar.
    @Test
    fun `the session is read when listening starts not when the flow is created`() = runTest {
        val fixture = ProgressFixture()
        val paused = fixture.store.paused("grafos")
        val pausedIds = fixture.store.pausedCourseIds()

        fixture.enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))

        assertTrue(paused.first())
        assertEquals(setOf("grafos"), pausedIds.first())
    }

    @Test
    fun `mastering a module or pausing twice does not announce again`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos", "arboles").store
        val seenPaused = listenTo(store.paused("grafos"))
        val seenIds = listenTo(store.pausedCourseIds())

        store.setPause("grafos", pauseOf(false))
        advance()
        store.setPause("grafos", pauseOf(true))
        advance()
        store.markMastered("grafos", "bfs")
        advance()
        store.setPause("grafos", pauseOf(true))
        advance()
        store.setPause("arboles", pauseOf(true))
        advance()
        store.setPause("grafos", pauseOf(false))
        advance()

        assertEquals(listOf(false, true, false), seenPaused)
        assertEquals(
            listOf(emptySet(), setOf("grafos"), setOf("grafos", "arboles"), setOf("arboles")),
            seenIds,
        )
    }

    @Test
    fun `pausing is kept when enrolling again and when mastering a module`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos").store
        store.setPause("grafos", pauseOf(true))

        store.enroll("grafos")
        store.markMastered("grafos", "bfs")

        assertTrue(store.paused("grafos").first())
        assertEquals(setOf("grafos"), store.pausedCourseIds().first())
    }

    // La sincronización copia el curso al vaciar lo enviado y al fusionar la respuesta remota.
    @Test
    fun `pausing is kept after settle when the course is in the server response`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.markMastered("grafos", "bfs")
        fixture.store.setPause("grafos", pauseOf(true))

        fixture.uploadAll()
        assertSameSnapshot(snapshot(), fixture.store.pending("ana"))
        assertTrue(fixture.store.paused("grafos").first())
        assertEquals(setOf("grafos"), fixture.store.pausedCourseIds().first())

        val remote = snapshot(enrollment("grafos", START, "bfs" to START, "dfs" to START + 1.minutes))
        fixture.store.settle("ana", snapshot(), remote = remote)

        assertEquals(setOf("bfs", "dfs"), fixture.store.mastered("grafos").first())
        assertTrue(fixture.store.paused("grafos").first())
        assertEquals(setOf("grafos"), fixture.store.pausedCourseIds().first())
    }

    // Aunque el servidor no devuelva el curso en la respuesta, limpiar lo enviado conserva la pausa.
    @Test
    fun `pausing is kept after settle when the course was sent but absent from the server response`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.markMastered("grafos", "bfs")
        fixture.store.setPause("grafos", pauseOf(true))

        val sent = fixture.store.pending("ana")
        fixture.store.settle("ana", sent, remote = snapshot())

        assertSameSnapshot(snapshot(), fixture.store.pending("ana"))
        assertTrue(fixture.store.paused("grafos").first())
        assertEquals(setOf("grafos"), fixture.store.pausedCourseIds().first())
    }

    @Test
    fun `unenrolling removes the pause and enrolling again starts unpaused`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos").store
        store.setPause("grafos", pauseOf(true))

        store.unenroll("ana", "grafos")
        assertFalse(store.paused("grafos").first())
        assertEquals(emptySet(), store.pausedCourseIds().first())

        store.enroll("grafos")
        assertFalse(store.paused("grafos").first())
        assertEquals(emptySet(), store.pausedCourseIds().first())
    }

    private fun <T> TestScope.listenTo(flow: Flow<T>): List<T> {
        val seen = mutableListOf<T>()
        backgroundScope.launch { flow.collect { seen.add(it) } }
        advance()
        return seen
    }

    private fun TestScope.advance() = testScheduler.runCurrent()
}
