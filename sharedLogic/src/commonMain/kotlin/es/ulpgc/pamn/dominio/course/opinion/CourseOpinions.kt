package es.ulpgc.pamn.dominio.course.opinion

// Lo que devuelve el listado de opiniones: la valoración del curso (media e histograma) y una página
// de opiniones con texto.
data class CourseOpinions(
    val summary: RatingSummary,
    val page: OpinionPage,
)
