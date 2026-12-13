package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.course.search.PublishedWithin
import es.ulpgc.pamn.dominio.course.search.SortDirection
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// El gateway falso de las previews y los tests: busca y devuelve los cursos que se le dan.
class FakeCourseGatewayTest {

    private val graphs = Course("g", "Introducción a los grafos", listOf(Module("m1", "Uno"), Module("m2", "Dos")), description = "BFS y DFS")
    private val trees = Course("t", "Árboles", listOf(Module("m1", "Uno")))
    private val gateway = FakeCourseGateway(listOf(graphs, trees))

    @Test
    fun `it finds the courses whose title or description contain the text, ignoring case`() = runTest {
        assertEquals(listOf("g"), found(gateway.search("GRAFOS")).map { it.id })
        assertEquals(listOf("g"), found(gateway.search("dfs")).map { it.id })
        assertEquals(listOf("g", "t"), found(gateway.search("")).map { it.id })
    }

    @Test
    fun `each result describes its course`() = runTest {
        val result = found(gateway.search("grafos")).single()
        assertEquals("Introducción a los grafos", result.title)
        assertEquals(2, result.moduleCount)
    }

    @Test
    fun `each result has no rating by default`() = runTest {
        assertEquals(listOf(CourseRating.NONE, CourseRating.NONE), found(gateway.search("")).map { it.rating })
    }

    @Test
    fun `each result has the rating given for its course`() = runTest {
        val rated = FakeCourseGateway(listOf(graphs, trees), ratings = mapOf("g" to CourseRating(4.5, 2)))
        assertEquals(listOf(CourseRating(4.5, 2), CourseRating.NONE), found(rated.search("")).map { it.rating })
    }

    // `ratings` solo vale para la búsqueda por defecto: un `searchAnswer` propio manda.
    @Test
    fun `a given search answer takes precedence over the ratings`() = runTest {
        val custom = FakeCourseGateway(
            courses = listOf(graphs, trees),
            ratings = mapOf("g" to CourseRating(4.5, 2)),
            searchAnswer = { _, _ -> SearchOutcome.Unreachable },
        )
        assertEquals(SearchOutcome.Unreachable, custom.search(""))
    }

    @Test
    fun `it gives a course by its id, or not found`() = runTest {
        assertEquals(CourseOutcome.Found(trees), gateway.course("t"))
        assertEquals(CourseOutcome.NotFound, gateway.course("no-existe"))
    }

    @Test
    fun `it can be told what to answer`() = runTest {
        val offline = FakeCourseGateway(searchAnswer = { _, _ -> SearchOutcome.Unreachable }, courseAnswer = { CourseOutcome.Unreachable })
        assertEquals(SearchOutcome.Unreachable, offline.search("x"))
        assertEquals(CourseOutcome.Unreachable, offline.course("x"))
    }

    @Test
    fun `it remembers what it was asked`() = runTest {
        gateway.search("grafos", page = 1)
        gateway.course("t")
        assertEquals(listOf(CourseQuery(text = "grafos") to 1), gateway.searches)
        assertEquals(listOf("t"), gateway.requestedCourses)
    }

    // El curso debe tener todas las etiquetas pedidas, no solo alguna.
    @Test
    fun `it only finds the courses that have all the tags`() = runTest {
        val tagged = FakeCourseGateway(
            listOf(
                Course("a", "A", emptyList(), tags = listOf("grafos", "árboles")),
                Course("b", "B", emptyList(), tags = listOf("grafos")),
            ),
        )
        assertEquals(listOf("a", "b"), found(tagged.search(CourseQuery().toggleTag("grafos"))).map { it.id })
        assertEquals(listOf("a"), found(tagged.search(CourseQuery().toggleTag("grafos").toggleTag("árboles"))).map { it.id })
    }

    @Test
    fun `tags are compared ignoring case and extra spaces`() = runTest {
        val tagged = FakeCourseGateway(listOf(Course("a", "A", emptyList(), tags = listOf("Grafos"))))
        assertEquals(listOf("a"), found(tagged.search(CourseQuery().toggleTag("  grafos "))).map { it.id })
    }

    // ── Creador y fecha ──

    @Test
    fun `an author that is part of the name finds every course`() = runTest {
        assertEquals(listOf("g", "t"), found(gateway.search(CourseQuery(author = "PRUEBA"))).map { it.id })
    }

    @Test
    fun `an author that is not in the name finds nothing`() = runTest {
        assertTrue(found(gateway.search(CourseQuery(author = "luis"))).isEmpty())
    }

    @Test
    fun `a blank author does not filter`() = runTest {
        assertEquals(listOf("g", "t"), found(gateway.search(CourseQuery(author = "   "))).map { it.id })
    }

    @Test
    fun `the author is compared ignoring case and extra spaces`() = runTest {
        assertEquals(listOf("g", "t"), found(gateway.search(CourseQuery(author = " autor   DE prueba "))).map { it.id })
        assertTrue(found(gateway.search(CourseQuery(author = "autor  de  luis"))).isEmpty())
    }

    // Como el backend: no quita tildes.
    @Test
    fun `the author is compared without removing accents`() = runTest {
        assertEquals(listOf("g", "t"), found(gateway.search(CourseQuery(author = "prueba"))).map { it.id })
        assertTrue(found(gateway.search(CourseQuery(author = "pruébá"))).isEmpty())
    }

    @Test
    fun `the author and the text must both match`() = runTest {
        assertEquals(listOf("t"), found(gateway.search(CourseQuery(text = "árboles", author = "prueba"))).map { it.id })
        assertTrue(found(gateway.search(CourseQuery(text = "árboles", author = "luis"))).isEmpty())
    }

    // Sin reloj en commonMain no se puede filtrar por fecha (haría falta kotlinx-datetime): se ignora.
    @Test
    fun `the published date is ignored`() = runTest {
        PublishedWithin.entries.forEach { within ->
            assertEquals(listOf("g", "t"), found(gateway.search(CourseQuery(published = within))).map { it.id })
        }
    }

    @Test
    fun `every result has the fixed test author`() = runTest {
        assertEquals(listOf("Autor de prueba"), found(gateway.search("")).map { it.author.name }.distinct())
    }

    @Test
    fun `with no courses every search is empty`() = runTest {
        assertTrue(found(FakeCourseGateway().search("x")).isEmpty())
    }

    // ── Orden (Paso 6): el mismo contrato que backend/docs/api-cursos.md ──

    private fun dated(id: String, publishedAt: String?) = Course(
        id = id,
        title = "Curso $id",
        modules = listOf(Module("m1", "Uno")),
        publication = publishedAt?.let { Publication(Author("u1", "Ana"), version = 1, publishedAt = it) },
    )

    private suspend fun ids(gateway: FakeCourseGateway, query: CourseQuery, page: Int = 0) =
        found(gateway.search(query, page)).map { it.id }

    private val rated = CourseQuery(sort = CourseSort.RATING)
    private val ratedAscending = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)

    @Test
    fun `each result has the publication date of its course`() = runTest {
        val gateway = FakeCourseGateway(listOf(dated("a", "2026-05-01T10:00:00Z")))
        assertEquals("2026-05-01T10:00:00Z", found(gateway.search("")).single().publishedAt)
    }

    @Test
    fun `a course without publication gets the fixed date`() = runTest {
        val gateway = FakeCourseGateway(listOf(dated("a", null)))
        assertEquals("2026-01-01T00:00:00Z", found(gateway.search("")).single().publishedAt)
    }

    // Por fecha, el empate se resuelve por id ascendente en los dos sentidos.
    @Test
    fun `date descending puts the newest first and ties go by id`() = runTest {
        val gateway = FakeCourseGateway(
            listOf(dated("b", "2026-03-01T00:00:00Z"), dated("c", "2026-05-01T00:00:00Z"), dated("a", "2026-03-01T00:00:00Z")),
        )
        assertEquals(listOf("c", "a", "b"), ids(gateway, CourseQuery()))
    }

    @Test
    fun `date ascending puts the oldest first and ties go by id`() = runTest {
        val gateway = FakeCourseGateway(
            listOf(dated("b", "2026-03-01T00:00:00Z"), dated("c", "2026-05-01T00:00:00Z"), dated("a", "2026-03-01T00:00:00Z")),
        )
        assertEquals(listOf("a", "b", "c"), ids(gateway, CourseQuery(direction = SortDirection.ASC)))
    }

    // Bayesiana (5 votos de 3,5): 1 voto de 5★ = 3,75; 20 votos de 4,7★ = 4,46.
    private val bayesian = FakeCourseGateway(
        courses = listOf(dated("one", "2026-01-01T00:00:00Z"), dated("many", "2026-01-01T00:00:00Z")),
        ratings = mapOf("one" to CourseRating(5.0, 1), "many" to CourseRating(4.7, 20)),
    )

    @Test
    fun `rating descending ranks one vote of five stars below many votes of 4 point 7`() = runTest {
        assertEquals(listOf("many", "one"), ids(bayesian, rated))
    }

    @Test
    fun `rating ascending reverses the ranking`() = runTest {
        assertEquals(listOf("one", "many"), ids(bayesian, ratedAscending))
    }

    @Test
    fun `unrated courses go last in both directions`() = runTest {
        val gateway = FakeCourseGateway(
            courses = listOf(dated("none", "2026-12-01T00:00:00Z"), dated("low", "2026-01-01T00:00:00Z"), dated("high", "2026-02-01T00:00:00Z")),
            ratings = mapOf("low" to CourseRating(1.0, 10), "high" to CourseRating(5.0, 10)),
        )
        assertEquals(listOf("high", "low", "none"), ids(gateway, rated))
        assertEquals(listOf("low", "high", "none"), ids(gateway, ratedAscending))
    }

    // Con votos pero sin media no hay puntuación que calcular: cuenta como no valorado.
    @Test
    fun `a course with votes and no average counts as unrated`() = runTest {
        val gateway = FakeCourseGateway(
            courses = listOf(dated("broken", "2026-12-01T00:00:00Z"), dated("low", "2026-01-01T00:00:00Z")),
            ratings = mapOf("broken" to CourseRating(average = null, count = 5), "low" to CourseRating(1.0, 10)),
        )
        assertEquals(listOf("low", "broken"), ids(gateway, rated))
        assertEquals(listOf("low", "broken"), ids(gateway, ratedAscending))
    }

    private val tied = FakeCourseGateway(
        courses = listOf(dated("old", "2026-01-01T00:00:00Z"), dated("new", "2026-06-01T00:00:00Z")),
        ratings = mapOf("old" to CourseRating(4.0, 10), "new" to CourseRating(4.0, 10)),
    )

    @Test
    fun `a rating tie puts the newest first when descending`() = runTest {
        assertEquals(listOf("new", "old"), ids(tied, rated))
    }

    @Test
    fun `a rating tie puts the newest first when ascending too`() = runTest {
        assertEquals(listOf("new", "old"), ids(tied, ratedAscending))
    }

    // Entre no valorados, y con la misma puntuación y fecha, el orden es el mismo en los dos sentidos:
    // más reciente primero y después id ascendente.
    @Test
    fun `unrated courses tie by newest date and then by id in both directions`() = runTest {
        val gateway = FakeCourseGateway(
            courses = listOf(
                dated("b", "2026-03-01T00:00:00Z"),
                dated("c", "2026-05-01T00:00:00Z"),
                dated("a", "2026-03-01T00:00:00Z"),
            ),
        )
        assertEquals(listOf("c", "a", "b"), ids(gateway, rated))
        assertEquals(listOf("c", "a", "b"), ids(gateway, ratedAscending))
    }

    @Test
    fun `rated courses with the same score and date tie by id in both directions`() = runTest {
        val gateway = FakeCourseGateway(
            courses = listOf(dated("b", "2026-03-01T00:00:00Z"), dated("a", "2026-03-01T00:00:00Z")),
            ratings = mapOf("a" to CourseRating(4.0, 10), "b" to CourseRating(4.0, 10)),
        )
        assertEquals(listOf("a", "b"), ids(gateway, rated))
        assertEquals(listOf("a", "b"), ids(gateway, ratedAscending))
    }

    // El orden va antes de la paginación: la página 1 son los últimos de toda la lista, no de la lista sin ordenar.
    @Test
    fun `the order is applied before paging`() = runTest {
        val courses = (0 until 25).map { dated("c${it.toString().padStart(2, '0')}", "2026-01-01T00:00:00Z") }
        val ratings = (0 until 25).associate { "c${it.toString().padStart(2, '0')}" to CourseRating(3.0 + it * 0.05, 10) }
        val gateway = FakeCourseGateway(courses, ratings)

        assertEquals("c24", ids(gateway, rated, page = 0).first())
        assertEquals(listOf("c04", "c03", "c02", "c01", "c00"), ids(gateway, rated, page = 1))
    }

    @Test
    fun `a given search answer takes precedence over the sort`() = runTest {
        val custom = FakeCourseGateway(
            courses = listOf(dated("one", null), dated("many", null)),
            ratings = mapOf("one" to CourseRating(5.0, 1), "many" to CourseRating(4.7, 20)),
            searchAnswer = { _, _ -> SearchOutcome.Unreachable },
        )
        assertIs<SearchOutcome.Unreachable>(custom.search(rated, 0))
    }

    private fun found(outcome: SearchOutcome): List<CourseSummary> {
        assertIs<SearchOutcome.Found>(outcome)
        return outcome.page.items
    }
}
