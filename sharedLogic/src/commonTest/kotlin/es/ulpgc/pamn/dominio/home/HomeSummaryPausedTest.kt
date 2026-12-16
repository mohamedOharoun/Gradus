package es.ulpgc.pamn.dominio.home

import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Cursos pausados en el resumen de Inicio (recordatorios.md, subpaso 2a).
class HomeSummaryPausedTest {

    private val day1: Instant = Instant.parse("2026-11-20T10:00:00Z")

    private fun chain(id: String, title: String = id, size: Int): Course = Course(
        id = id,
        title = title,
        modules = (1..size).map {
            Module("m$it", "Módulo $it", requires = if (it == 1) emptyList() else listOf("m${it - 1}"))
        },
    )

    private fun enrolled(course: Course, at: Instant = day1, mastered: Map<String, Instant> = emptyMap()) =
        EnrolledCourse(
            course = course,
            enrollment = Enrollment(course.id, at),
            mastered = mastered.map { (id, time) -> MasteredModule(id, time) },
        )

    private fun firstOf(count: Int, at: Instant = day1): Map<String, Instant> =
        (1..count).associate { "m$it" to at }

    @Test
    fun `without paused ids the summary matches calling without the parameter`() {
        val list = listOf(
            enrolled(chain("kotlin", "Kotlin", size = 3), at = day1, mastered = firstOf(1, day1 + 1.days)),
            enrolled(chain("grafos", "Grafos", size = 2), at = day1, mastered = firstOf(2, day1 + 2.days)),
        )

        assertEquals(homeSummary(list), homeSummary(list, emptySet()))
    }

    // El curso pausado es el más reciente y aún tiene módulos pendientes: sin la pausa sería el de
    // «Continúa», así el test comprueba de verdad que la pausa lo salta.
    @Test
    fun `continueWith skips a paused course even if it is the most recent with pending modules`() {
        val older = enrolled(chain("kotlin", "Kotlin", size = 2), at = day1)
        val recent = enrolled(
            chain("grafos", "Grafos", size = 3),
            at = day1,
            mastered = firstOf(1, day1 + 2.days),
        )
        val list = listOf(older, recent)

        assertEquals("grafos", homeSummary(list).continueWith?.course?.id)

        val summary = homeSummary(list, pausedCourseIds = setOf("grafos"))
        assertEquals("kotlin", summary.continueWith?.course?.id)
    }

    @Test
    fun `a paused course leaves otherCourses enters pausedCourses and stays in courses`() {
        val activeTop = enrolled(chain("kotlin", "Kotlin", size = 2), at = day1 + 3.days)
        val paused = enrolled(chain("grafos", "Grafos", size = 2), at = day1 + 2.days)
        val activeOther = enrolled(chain("redes", "Redes", size = 2), at = day1 + 1.days)

        val summary = homeSummary(listOf(activeTop, paused, activeOther), pausedCourseIds = setOf("grafos"))

        assertEquals("kotlin", summary.continueWith?.course?.id)
        assertEquals(listOf("redes"), summary.otherCourses.map { it.course.id })
        assertEquals(listOf("grafos"), summary.pausedCourses.map { it.course.id })
        assertTrue(summary.pausedCourses.single().isPaused)
        assertEquals(listOf("kotlin", "grafos", "redes"), summary.courses.map { it.course.id })
    }

    @Test
    fun `paused courses are ordered by activity including finished ones`() {
        val finishedRecent = enrolled(
            chain("c1", "Álgebra", size = 2),
            at = day1,
            mastered = firstOf(2, day1 + 4.days),
        )
        val inProgressMiddle = enrolled(
            chain("c2", "Bases de datos", size = 3),
            at = day1 + 2.days,
            mastered = firstOf(1, day1 + 3.days),
        )
        val finishedOld = enrolled(
            chain("c3", "Compiladores", size = 1),
            at = day1,
            mastered = firstOf(1, day1 + 1.days),
        )

        val summary = homeSummary(
            listOf(finishedOld, finishedRecent, inProgressMiddle),
            pausedCourseIds = setOf("c1", "c2", "c3"),
        )

        assertEquals(listOf("c1", "c2", "c3"), summary.pausedCourses.map { it.course.id })
        assertTrue(summary.pausedCourses[0].isFinished)
        assertFalse(summary.pausedCourses[1].isFinished)
        assertTrue(summary.pausedCourses[2].isFinished)
        assertTrue(summary.pausedCourses.all { it.isPaused })
    }

    @Test
    fun `when all courses are paused there is no continueWith or otherCourses but courses is not empty`() {
        val list = listOf(
            enrolled(chain("kotlin", "Kotlin", size = 3), at = day1 + 1.days),
            enrolled(chain("grafos", "Grafos", size = 2), at = day1),
        )

        val summary = homeSummary(list, pausedCourseIds = setOf("kotlin", "grafos"))

        assertNull(summary.continueWith)
        assertTrue(summary.otherCourses.isEmpty())
        assertEquals(listOf("kotlin", "grafos"), summary.pausedCourses.map { it.course.id })
        assertFalse(summary.courses.isEmpty())
        assertEquals(2, summary.courses.size)
    }

    @Test
    fun `without enrolled courses the courses list is empty even if paused ids are passed`() {
        val summary = homeSummary(emptyList(), pausedCourseIds = setOf("grafos"))

        assertNull(summary.continueWith)
        assertTrue(summary.courses.isEmpty())
        assertTrue(summary.otherCourses.isEmpty())
        assertTrue(summary.pausedCourses.isEmpty())
    }

    @Test
    fun `a paused id that is not among enrolled courses is ignored`() {
        val active = enrolled(chain("kotlin", "Kotlin", size = 2), at = day1)

        val summary = homeSummary(listOf(active), pausedCourseIds = setOf("desconocido"))

        assertEquals("kotlin", summary.continueWith?.course?.id)
        assertFalse(summary.courses.single().isPaused)
        assertTrue(summary.pausedCourses.isEmpty())
    }

    @Test
    fun `mixed active finished and paused courses are split into continueWith otherCourses and pausedCourses`() {
        val pausedFinished = enrolled(chain("c5", "Redes", size = 1), at = day1, mastered = firstOf(1, day1 + 5.days))
        val pausedActive = enrolled(chain("c1", "Grafos", size = 3), at = day1 + 4.days)
        val finishedActive = enrolled(chain("c2", "Lógica", size = 2), at = day1, mastered = firstOf(2, day1 + 3.days))
        val continueCourse = enrolled(chain("c3", "Kotlin", size = 3), at = day1 + 2.days)
        val otherActive = enrolled(chain("c4", "Álgebra", size = 2), at = day1 + 1.days)

        val summary = homeSummary(
            listOf(otherActive, pausedActive, finishedActive, pausedFinished, continueCourse),
            pausedCourseIds = setOf("c1", "c5"),
        )

        assertEquals("c3", summary.continueWith?.course?.id)
        assertEquals(listOf("c2", "c4"), summary.otherCourses.map { it.course.id })
        assertEquals(listOf("c5", "c1"), summary.pausedCourses.map { it.course.id })
        assertEquals(listOf("c5", "c1", "c2", "c3", "c4"), summary.courses.map { it.course.id })
    }
}
