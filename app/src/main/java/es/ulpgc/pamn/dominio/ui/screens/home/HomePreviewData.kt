package es.ulpgc.pamn.dominio.ui.screens.home

import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.home.EnrolledCourse
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.home.HomeSummary
import es.ulpgc.pamn.dominio.home.homeSummary
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Los cursos de ejemplo del Figma «Inicio», para las previews y los tests instrumentados de Inicio. Pasan por
// homeSummary (la lógica de verdad): el porcentaje, el siguiente módulo y el orden no se escriben a mano.
internal object HomePreviewData {

    private val start = Instant.parse("2026-10-01T10:00:00Z")

    // Un curso de `size` módulos en fila, publicado por `author`, con los `mastered` primeros dominados.
    private fun enrolled(id: String, title: String, author: String, size: Int, mastered: Int, daysAgo: Int): EnrolledCourse {
        val course = Course(
            id = id,
            title = title,
            modules = (1..size).map { Module("m$it", "Módulo $it", requires = if (it == 1) emptyList() else listOf("m${it - 1}")) },
            publication = Publication(Author("a-$id", author), version = 1, publishedAt = "2026-09-01T10:00:00Z"),
        )
        val at = start + (30 - daysAgo).days
        return EnrolledCourse(course, Enrollment(id, start), (1..mastered).map { MasteredModule("m$it", at) })
    }

    private val estructuras = enrolled("estructuras", "Estructuras de datos", "Ana Ruiz", size = 20, mastered = 12, daysAgo = 0)
    private val kotlin = enrolled("kotlin", "Kotlin desde cero", "Equipo PAMN", size = 20, mastered = 7, daysAgo = 1)
    private val algebra = enrolled("algebra", "Álgebra lineal", "Luis Pérez", size = 20, mastered = 16, daysAgo = 2)
    private val redes = enrolled("redes", "Redes de computadores", "Marta Gil", size = 18, mastered = 2, daysAgo = 3)
    private val all = listOf(estructuras, kotlin, algebra, redes)

    val summary: HomeSummary = homeSummary(all)

    // «Tus cursos» del Figma: los tres de abajo (sin el de «Continúa»).
    val courses: List<HomeCourse> = summary.otherCourses

    // «Recordatorios de hoy»: Álgebra (el más atrasado) y Kotlin. Siguen en «Tus cursos»: un curso vencido sale en las dos.
    val dueCourses: List<HomeCourse> = listOf("algebra", "kotlin").map { id -> summary.courses.first { it.course.id == id } }

    // «Cursos pausados»: Kotlin y Redes.
    val pausedCourses: List<HomeCourse> = homeSummary(all, pausedCourseIds = setOf("kotlin", "redes")).pausedCourses

    // Inicio con las cuatro secciones y pocos cursos: Estructuras (Continúa), Álgebra (vence y sigue en «Tus
    // cursos») y Redes (pausado).
    val compactSummary: HomeSummary = homeSummary(listOf(estructuras, algebra, redes), pausedCourseIds = setOf("redes"))
    val compactDueCourses: List<HomeCourse> = compactSummary.courses.filter { it.course.id == "algebra" }

    // Para la preview de Inicio entera: aún menos cursos, para que «Cursos pausados» quepa en el recorte.
    // Estructuras vence y sale también en «Continúa»; Redes está pausado; no hay «Tus cursos».
    val previewSummary: HomeSummary = homeSummary(listOf(estructuras, redes), pausedCourseIds = setOf("redes"))
    val previewDueCourses: List<HomeCourse> = previewSummary.courses.filter { it.course.id == "estructuras" }

    // Todos los cursos pausados: sin «Continúa» ni «Tus cursos».
    val allPausedSummary: HomeSummary = homeSummary(all, pausedCourseIds = all.map { it.course.id }.toSet())
}
