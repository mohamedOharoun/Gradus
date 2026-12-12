package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.opinion.StarRating

// Qué tarjeta se pinta sobre la lista (D1 y D5). Tipo suma: solo una a la vez.
sealed interface ReviewCard {
    // Sin tarjeta: no puede valorar (sin sesión, autor o no inscrito) o no hay datos (tras un 401).
    data object None : ReviewCard

    data object Loading : ReviewCard

    // «¿Qué te está pareciendo el curso?»: cinco estrellas tocables.
    data object Rate : ReviewCard

    // «Tu valoración»: mis estrellas (con medias), mi texto si lo hay y «Editar».
    data class Mine(val rating: StarRating, val opinion: OwnOpinion?) : ReviewCard
}

// Función pura: decide la tarjeta a partir de los permisos y de mi valoración, sin Compose.
// - `Failed` no tiene reintento propio: se ofrece la tarjeta de valorar vacía (el refresh lo vuelve a leer).
// - Una opinión sin nota (`Loaded(null, _)`) tampoco es «mi valoración»: vuelve a pedir las estrellas.
fun reviewCard(eligibility: ReviewEligibility, mine: MyReview): ReviewCard = when {
    !eligibility.canReview -> ReviewCard.None
    else -> when (mine) {
        MyReview.NotApplicable -> ReviewCard.None
        MyReview.Loading -> ReviewCard.Loading
        MyReview.Failed -> ReviewCard.Rate
        is MyReview.Loaded -> mine.rating?.let { ReviewCard.Mine(it, mine.opinion) } ?: ReviewCard.Rate
    }
}
