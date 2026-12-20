package es.ulpgc.pamn.dominio.course.progress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

// Reglas puras de pausa sobre UserProgress (recordatorios.md, subpaso 2a; sincronizacion-recordatorios.md, Paso 3).
class UserProgressPauseTest {

    @Test
    fun `withPause returns the same instance when the course is not enrolled`() {
        val user = UserProgress()

        assertSame(user, user.withPause("grafos", pauseOf(true)))
        assertSame(user, user.withPause("grafos", pauseOf(false)))
    }

    @Test
    fun `withPause returns the same instance when the course already has that pause state`() {
        val enrolled = UserProgress().enrolledIn("grafos", START)
        assertSame(enrolled, enrolled.withPause("grafos", pauseOf(false)))

        val paused = enrolled.withPause("grafos", pauseOf(true))
        assertSame(paused, paused.withPause("grafos", pauseOf(true)))
    }

    @Test
    fun `withPause changes only the pause and keeps enrollment mastered and their pending marks intact`() {
        val enrolled = UserProgress()
            .enrolledIn("grafos", START)
            .masteredIn("grafos", "bfs", START)

        val paused = enrolled.withPause("grafos", pauseOf(true))

        assertTrue(paused.isPaused("grafos"))
        assertEquals(setOf("grafos"), paused.pausedCourseIds())
        val originalCourse = enrolled.courses.getValue("grafos")
        val pausedCourse = paused.courses.getValue("grafos")
        assertEquals(originalCourse.enrollment, pausedCourse.enrollment)
        assertEquals(originalCourse.mastered, pausedCourse.mastered)
        assertEquals(originalCourse.enrollmentPending, pausedCourse.enrollmentPending)
        assertEquals(originalCourse.pendingModules, pausedCourse.pendingModules)

        val resumed = paused.withPause("grafos", pauseOf(false))
        assertFalse(resumed.isPaused("grafos"))
        assertEquals(emptySet(), resumed.pausedCourseIds())
    }

    @Test
    fun `withPause ignores the date when the pause state does not change`() {
        val paused = UserProgress().enrolledIn("grafos", START).withPause("grafos", pauseOf(true))
        assertSame(paused, paused.withPause("grafos", pauseOf(true, START + 1.minutes)))
    }

    @Test
    fun `withPause stores the pause and marks it pending`() {
        val course = UserProgress().enrolledIn("grafos", START).withPause("grafos", pauseOf(true)).courses.getValue("grafos")
        assertEquals(pauseOf(true), course.pause)
        assertTrue(course.pausePending)
        assertTrue(course.paused)
    }

    @Test
    fun `isPaused is false for a course that is not enrolled`() {
        val user = UserProgress()

        assertFalse(user.isPaused("grafos"))
        assertEquals(emptySet(), user.pausedCourseIds())
    }
}
