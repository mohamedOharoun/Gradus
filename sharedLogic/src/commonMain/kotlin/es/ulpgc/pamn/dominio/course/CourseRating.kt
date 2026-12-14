package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage

// La valoración de un curso tal como llega en cada resultado de la búsqueda: media y número de valoraciones.
// No se usa RatingSummary porque GET /api/courses no manda `distribution`.
// La media se guarda tal cual llega, sin redondear: el redondeo es solo para mostrarla (`visibleAverage`).
data class CourseRating(val average: Double?, val count: Int) {
    init {
        require(count >= 0) { "count no puede ser negativo: $count" }
    }

    // null si no hay valoraciones (count == 0) o la media no sirve (null, NaN, infinito).
    val visibleAverage: VisibleAverage? get() = if (count == 0) null else VisibleAverage.of(average)

    val isRated: Boolean get() = visibleAverage != null

    companion object {
        val NONE = CourseRating(average = null, count = 0)
    }
}
