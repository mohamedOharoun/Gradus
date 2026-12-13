package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.course.search.SortDirection
import es.ulpgc.pamn.dominio.course.search.searchKey

// Gateway falso, sin red: para previews, tests de los ViewModel y probar la app sin backend.
// Por defecto busca y devuelve los cursos que recibe; también se le puede decir qué responder.
class FakeCourseGateway(
    private val courses: List<Course> = emptyList(),
    // Solo afecta a la búsqueda por defecto: si se pasa `searchAnswer`, la respuesta es la que diga ese lambda.
    private val ratings: Map<String, CourseRating> = emptyMap(),
    private val searchAnswer: (query: CourseQuery, page: Int) -> SearchOutcome = { query, page -> searchIn(courses, ratings, query, page) },
    private val courseAnswer: (id: String) -> CourseOutcome = { id ->
        courses.firstOrNull { it.id == id }?.let(CourseOutcome::Found) ?: CourseOutcome.NotFound
    },
) : CourseGateway {

    // Lo que le han pedido, en orden (para comprobarlo en los tests).
    val searches: List<Pair<CourseQuery, Int>> get() = searchRequests.toList()
    val requestedCourses: List<String> get() = courseRequests.toList()
    private val searchRequests = mutableListOf<Pair<CourseQuery, Int>>()
    private val courseRequests = mutableListOf<String>()

    override suspend fun search(query: CourseQuery, page: Int): SearchOutcome {
        searchRequests += query to page
        return searchAnswer(query, page)
    }

    override suspend fun course(id: String): CourseOutcome {
        courseRequests += id
        return courseAnswer(id)
    }
}

private const val FAKE_PAGE_SIZE = 20

// Todos los cursos del gateway falso son de este autor.
private const val FAKE_AUTHOR_NAME = "Autor de prueba"

// La fecha de publicación de los cursos que no traen `publication`.
private const val FAKE_PUBLISHED_AT = "2026-01-01T00:00:00Z"

// El prior de la media bayesiana: 5 votos de 3,5 estrellas, como en backend/docs/api-cursos.md. En
// producción ordena el servidor y la app no calcula la puntuación: esto solo imita su orden en el fake.
private const val PRIOR_VOTES = 5
private const val PRIOR_AVERAGE = 3.5

// Filtra por texto, etiquetas y creador y ordena (antes de paginar) como el servidor. La fecha de
// filtro (`query.published`) se ignora (decisión G): sin reloj en commonMain, filtrarla exigiría
// kotlinx-datetime, una dependencia nueva.
private fun searchIn(courses: List<Course>, ratings: Map<String, CourseRating>, query: CourseQuery, page: Int): SearchOutcome {
    val matches = courses
        .filter { it.matchesText(query) && it.hasAllTagsOf(query) && matchesAuthor(query) }
        .map { it.toFakeSummary(ratings[it.id] ?: CourseRating.NONE) }
        .sortedWith(query.fakeOrder())
    val items = matches.drop(page * FAKE_PAGE_SIZE).take(FAKE_PAGE_SIZE)
    return SearchOutcome.Found(CoursePage(items = items, page = page, size = FAKE_PAGE_SIZE, total = matches.size))
}

// El orden del contrato de la API. `publishedAt` es ISO-8601 en UTC con el mismo formato: se compara como texto.
// - `DATE`: por fecha en el sentido pedido y después por id ascendente.
// - `RATING`: por puntuación en el sentido pedido, con los no valorados siempre al final; a igual
//   puntuación (y entre los no valorados), el más reciente primero y después por id ascendente.
private fun CourseQuery.fakeOrder(): Comparator<CourseSummary> {
    val newestFirst = compareByDescending<CourseSummary> { it.publishedAt }.thenBy { it.id }
    return when (sort) {
        CourseSort.DATE -> when (direction) {
            SortDirection.DESC -> newestFirst
            SortDirection.ASC -> compareBy<CourseSummary> { it.publishedAt }.thenBy { it.id }
        }
        CourseSort.RATING -> Comparator<CourseSummary> { a, b ->
            val scoreA = a.fakeScore()
            val scoreB = b.fakeScore()
            when {
                scoreA == null && scoreB == null -> 0
                scoreA == null -> 1
                scoreB == null -> -1
                direction == SortDirection.DESC -> scoreB.compareTo(scoreA)
                else -> scoreA.compareTo(scoreB)
            }
        }.then(newestFirst)
    }
}

// (media · votos + prior) / (votos + prior votos); null si no está valorado (sin votos o sin media).
private fun CourseSummary.fakeScore(): Double? {
    val average = rating.average?.takeIf { rating.isRated } ?: return null
    return (average * rating.count + PRIOR_VOTES * PRIOR_AVERAGE) / (rating.count + PRIOR_VOTES)
}

private fun Course.matchesText(query: CourseQuery): Boolean {
    if (!query.hasText) return true
    val text = query.text.trim()
    return title.contains(text, ignoreCase = true) || description.contains(text, ignoreCase = true)
}

// Las etiquetas se comparan con la misma regla que CourseQuery (sin copiarla).
private fun Course.hasAllTagsOf(query: CourseQuery): Boolean {
    val own = tags.map { it.searchKey() }.toSet()
    return query.tags.all { it.searchKey() in own }
}

// El creador es una subcadena del nombre, con la misma regla que CourseQuery (sin mayúsculas ni espacios
// de sobra, sin quitar tildes). En blanco no filtra.
private fun matchesAuthor(query: CourseQuery): Boolean =
    !query.hasAuthor || FAKE_AUTHOR_NAME.searchKey().contains(query.author.searchKey())

private fun Course.toFakeSummary(rating: CourseRating) = CourseSummary(
    id = id,
    version = 1,
    author = Author(id = "fake-author", name = FAKE_AUTHOR_NAME),
    publishedAt = publication?.publishedAt ?: FAKE_PUBLISHED_AT,
    title = title,
    description = description,
    language = language,
    tags = tags,
    moduleCount = modules.size,
    rating = rating,
)
