package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.OpinionSort

// Lo que la pestaña «Opiniones» avisa hacia fuera (objeto de parámetros, como CourseDetailActions).
// Sin valores por defecto: una lambda olvidada compilaría y no haría nada. Para «todavía no hay ViewModel»
// (la ficha aún no está lista) hay una instancia con nombre, `Empty`.
data class CourseOpinionsActions(
    val onSortChange: (OpinionSort) -> Unit,
    val onLoadMore: () -> Unit,
    val onRetry: () -> Unit,
    // `stars` es la estrella tocada (1 a 5); `null` es «Editar». La hoja del paso 9 se abrirá desde aquí.
    val onReview: (stars: Int?) -> Unit,
) {
    companion object {
        val Empty = CourseOpinionsActions(
            onSortChange = {},
            onLoadMore = {},
            onRetry = {},
            onReview = {},
        )
    }
}
