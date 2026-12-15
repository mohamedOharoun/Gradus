package es.ulpgc.pamn.dominio.course.progress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Reglas puras de pausa sobre UserProgress (recordatorios.md, subpaso 2a).
class UserProgressPauseTest {

    @Test
    fun `withPaused returns the same instance when the course is not enrolled`() {
        val user = UserProgress()

        assertSame(user, user.withPaused("grafos", paused = true))
        assertSame(user, user.withPaused("grafos", paused = false))
    }

    @Test
    fun `withPaused returns the same instance when the course already has that pause state`() {
        val enrolled = UserProgress().enrolledIn("grafos", START)
        assertSame(enrolled, enrolled.withPaused("grafos", paused = false))

        val paused = enrolled.withPaused("grafos", paused = true)
        assertSame(paused, paused.withPaused("grafos", paused = true))
    }

    @Test
    fun `withPaused changes only the pause flag and keeps enrollment mastered and pending intact`() {
        val enrolled = UserProgress()
            .enrolledIn("grafos", START)
            .masteredIn("grafos", "bfs", START)

        val paused = enrolled.withPaused("grafos", paused = true)

        assertTrue(paused.isPaused("grafos"))
        assertEquals(setOf("grafos"), paused.pausedCourseIds())
        val originalCourse = enrolled.courses.getValue("grafos")
        val pausedCourse = paused.courses.getValue("grafos")
        assertEquals(originalCourse.enrollment, pausedCourse.enrollment)
        assertEquals(originalCourse.mastered, pausedCourse.mastered)
        assertEquals(originalCourse.enrollmentPending, pausedCourse.enrollmentPending)
        assertEquals(originalCourse.pendingModules, pausedCourse.pendingModules)

        val resumed = paused.withPaused("grafos", paused = false)
        assertFalse(resumed.isPaused("grafos"))
        assertEquals(emptySet(), resumed.pausedCourseIds())
    }

    @Test
    fun `isPaused is false for a course that is not enrolled`() {
        val user = UserProgress()

        assertFalse(user.isPaused("grafos"))
        assertEquals(emptySet(), user.pausedCourseIds())
    }
}
