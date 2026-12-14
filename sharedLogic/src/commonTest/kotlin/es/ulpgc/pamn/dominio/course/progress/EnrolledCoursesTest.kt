package es.ulpgc.pamn.dominio.course.progress

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// Saber en qué cursos está inscrito el estudiante, todos de golpe (puerto EnrolledCourses).
class EnrolledCoursesTest {

    @Test
    fun `at first no course is enrolled`() = runTest {
        val store = ProgressFixture().loggedInAsAna().store
        assertEquals(emptySet(), store.enrolledCourseIds().first())
    }

    @Test
    fun `the enrolled courses are all the courses enrolled in`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos", "arboles").store
        assertEquals(setOf("grafos", "arboles"), store.enrolledCourseIds().first())
    }

    @Test
    fun `who listens gets each new enrollment`() = runTest {
        val store = ProgressFixture().loggedInAsAna().store
        val seen = listenTo(store.enrolledCourseIds())
        store.enroll("grafos")
        advance()
        store.enroll("arboles")
        advance()
        assertEquals(listOf(emptySet(), setOf("grafos"), setOf("grafos", "arboles")), seen)
    }

    @Test
    fun `unenrolling removes the course from the enrolled courses`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos", "arboles").store
        val seen = listenTo(store.enrolledCourseIds())
        store.unenroll("ana", "grafos")
        advance()
        assertEquals(listOf(setOf("grafos", "arboles"), setOf("arboles")), seen)
    }

    // Dominar un módulo cambia el progreso, pero no el conjunto de cursos: no se avisa.
    @Test
    fun `mastering a module does not announce the enrolled courses again`() = runTest {
        val store = ProgressFixture().enrolledIn("grafos").store
        val seen = listenTo(store.enrolledCourseIds())
        store.markMastered("grafos", "bfs")
        advance()
        assertEquals(listOf(setOf("grafos")), seen)
    }

    @Test
    fun `another user does not see the enrolled courses`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.logInAs("beto")
        assertEquals(emptySet(), fixture.store.enrolledCourseIds().first())
    }

    @Test
    fun `without session the enrolled courses are empty and the flow ends`() = runTest {
        val store = ProgressFixture().store
        assertEquals(listOf(emptySet()), store.enrolledCourseIds().toList())
    }

    // Quien ya escucha sigue con Ana aunque entre Beto: lo de Beto no llega y la baja de Ana sí
    // (unenroll recibe el userId, no lee la sesión).
    @Test
    fun `who listens keeps the user it started with`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        val seen = listenTo(fixture.store.enrolledCourseIds())
        fixture.logInAs("beto")
        fixture.store.enroll("arboles")
        advance()
        fixture.store.unenroll("ana", "grafos")
        advance()
        assertEquals(listOf(setOf("grafos"), emptySet()), seen)
    }

    // El Flow se puede crear antes y escuchar después: manda el usuario de cuando empieza a escuchar.
    @Test
    fun `the session is read when listening starts not when the flow is created`() = runTest {
        val fixture = ProgressFixture()
        val enrolled = fixture.store.enrolledCourseIds()

        fixture.enrolledIn("grafos")

        assertEquals(setOf("grafos"), enrolled.first())
    }

    // El servidor responde con lo que ya había en local: el conjunto no cambia, no se avisa.
    // El enroll final prueba que el oyente sigue vivo y que no hubo un valor repetido entre medias.
    @Test
    fun `settling progress that does not change the enrolled courses does not announce again`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        val seen = listenTo(fixture.store.enrolledCourseIds())
        fixture.store.settle("ana", fixture.store.pending("ana"), remote = snapshot(enrollment("grafos", START)))
        advance()
        fixture.store.enroll("arboles")
        advance()
        assertEquals(listOf(setOf("grafos"), setOf("grafos", "arboles")), seen)
    }

    // Una inscripción hecha en otro móvil llega con el servidor y se avisa.
    @Test
    fun `settling a remote enrollment announces it`() = runTest {
        val fixture = ProgressFixture().loggedInAsAna()
        val seen = listenTo(fixture.store.enrolledCourseIds())
        fixture.store.settle("ana", snapshot(), remote = snapshot(enrollment("arboles", START)))
        advance()
        assertEquals(listOf(emptySet(), setOf("arboles")), seen)
    }

    @Test
    fun `none has no enrolled courses and the flow ends`() = runTest {
        assertEquals(listOf(emptySet()), EnrolledCourses.NONE.enrolledCourseIds().toList())
    }

    // Escucha en segundo plano y deja cada valor en la lista. backgroundScope se cancela solo al
    // terminar el test. Devuelve la lista viva: se lee después de advance().
    private fun TestScope.listenTo(flow: Flow<Set<String>>): List<Set<String>> {
        val seen = mutableListOf<Set<String>>()
        backgroundScope.launch { flow.collect { seen.add(it) } }
        advance()
        return seen
    }

    // Deja que el oyente procese lo pendiente (el Flow en memoria no emite hasta que le toca).
    private fun TestScope.advance() = testScheduler.runCurrent()
}
