package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.model.FailureReason

// Lo que pinta la pestaña «Opiniones». Todo es inmutable: el ViewModel lo sustituye entero con `copy`.
data class CourseOpinionsState(
    val sort: OpinionSort = OpinionSort.DEFAULT,
    val content: OpinionsContent = OpinionsContent.Loading,
    // Hasta saber quién es el usuario no hay tarjeta de valorar (NO_SESSION), así no aparece y desaparece.
    val eligibility: ReviewEligibility = ReviewEligibility.NO_SESSION,
    val mine: MyReview = MyReview.NotApplicable,
)

// La lista y la cabecera: tipo suma, no se puede estar cargando y con error a la vez.
sealed interface OpinionsContent {
    data object Loading : OpinionsContent

    // Sin red o fallo del servidor: se puede reintentar.
    data class Problem(val reason: FailureReason) : OpinionsContent

    // El curso no existe: reintentar no lo arregla, por eso no es un `Problem`.
    data object NotFound : OpinionsContent

    // `average`, `bars` y `rows` salen ya calculados (de `sharedLogic`): los componentes solo pintan.
    // `bars` va de la barra de 5 estrellas a la de 1. `total` son las opiniones con texto de todo el
    // curso (la pestaña); el recuento de la cabecera es `summary.count` (D4). `page` es el último
    // `OpinionPage.page` recibido: de ahí sale la página siguiente, no de contar filas.
    data class Ready(
        val summary: RatingSummary,
        val average: VisibleAverage?,
        val bars: List<Float>,
        val rows: List<OpinionRow>,
        val total: Int,
        val hasMore: Boolean,
        val page: Int,
        val loadingMore: Boolean = false,
        val loadMoreFailed: Boolean = false,
    ) : OpinionsContent
}

// Una opinión de la lista con su antigüedad ya calculada con el reloj del ViewModel al llegar la página.
data class OpinionRow(val opinion: CourseOpinion, val age: RelativeAge)

// La nota y la opinión del propio usuario (la tarjeta de D5 y el borrador de la hoja).
sealed interface MyReview {
    // No puede valorar (sin sesión, autor o no inscrito): no se pide nada.
    data object NotApplicable : MyReview
    data object Loading : MyReview
    data class Loaded(val rating: StarRating?, val opinion: OwnOpinion?) : MyReview

    // No se pudo leer. No tiene reintento propio: `refresh()` lo vuelve a pedir.
    data object Failed : MyReview
}
