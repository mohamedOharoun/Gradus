package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.components.ratingsCountText
import es.ulpgc.pamn.dominio.ui.components.starsDescription
import es.ulpgc.pamn.dominio.ui.screens.detail.DetailTab
import es.ulpgc.pamn.dominio.ui.text.UiText

// Los textos de las pestañas de la ficha y de la pestaña «Opiniones», como funciones puras que devuelven
// UiText (se prueban en CourseOpinionsTextsTest). Los componentes los resuelven al pintar.

// «Sobre el curso» y «Opiniones (18)». `opinionsTotal` es `Ready.total`; sin él (cargando, sin red…) la
// etiqueta es solo «Opiniones» (D4).
fun DetailTab.label(opinionsTotal: Int?): UiText = when (this) {
    DetailTab.ABOUT -> UiText.of(R.string.detail_tab_about)
    DetailTab.OPINIONS ->
        if (opinionsTotal == null) {
            UiText.of(R.string.detail_tab_opinions)
        } else {
            UiText.of(R.string.detail_tab_opinions_count, opinionsTotal)
        }
}

fun OpinionSort.label(): UiText = when (this) {
    OpinionSort.RECENT -> UiText.of(R.string.opinions_sort_recent)
    OpinionSort.HIGHEST -> UiText.of(R.string.opinions_sort_highest)
    OpinionSort.LOWEST -> UiText.of(R.string.opinions_sort_lowest)
}

// Lo que lee TalkBack en el botón del desplegable: «Ordenar opiniones: Más recientes».
fun sortButtonDescription(sort: OpinionSort): UiText = UiText.of(R.string.opinions_sort_description, sort.label())

fun opinionsSectionTitle(): UiText = UiText.of(R.string.opinions_section_title)

fun noRatingsInviteText(): UiText = UiText.of(R.string.opinions_empty_no_ratings_invite)

fun noOpinionsYetText(): UiText = UiText.of(R.string.opinions_empty_no_text)

fun opinionsNotFoundText(): UiText = UiText.of(R.string.opinions_not_found)

fun loadMoreFailedText(): UiText = UiText.of(R.string.opinions_load_more_failed)

fun rateCardTitle(): UiText = UiText.of(R.string.rate_card_title)

fun rateCardHint(): UiText = UiText.of(R.string.rate_card_hint)

// «Valorar con 1 estrella» / «Valorar con 3 estrellas»: descripción de cada estrella tocable.
fun rateStarDescription(stars: Int): UiText = UiText.plural(R.plurals.rate_star_description, stars, stars)

fun myReviewTitle(): UiText = UiText.of(R.string.my_review_title)

fun myReviewEditText(): UiText = UiText.of(R.string.my_review_edit)

// La línea «★ 4,5 (18)» de la cabecera de la ficha: el número entre paréntesis y la frase hablada.
fun headerRatingCountText(count: Int): UiText = UiText.of(R.string.detail_header_rating_count, count)

// «  ·  Publicado en sep 2026»: el texto de publicación pegado a la nota, con su separador.
fun publishedAfterRatingText(published: UiText): UiText =
    UiText.of(R.string.detail_header_rating_published, published)

fun headerRatingDescription(average: VisibleAverage, count: Int): UiText =
    UiText.of(R.string.detail_header_rating_description, average.starsDescription(), ratingsCountText(count))
