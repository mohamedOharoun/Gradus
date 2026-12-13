package es.ulpgc.pamn.dominio.ui.components

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.text.UiText

// Los textos de las valoraciones y opiniones, como funciones puras que devuelven UiText (se prueban en
// OpinionTextsTest). Los componentes los resuelven al pintar. La media va como Double (décimas / 10.0):
// la cadena `%1$.1f` la escribe «4,5» o «4.5» según el idioma, sin fijar ningún Locale.

// «hoy», «hace 1 día», «hace 3 semanas»… `when` exhaustivo: una edad nueva obliga a traducirla.
fun RelativeAge.text(): UiText = when (this) {
    RelativeAge.Today -> UiText.of(R.string.opinion_age_today)
    is RelativeAge.Days -> UiText.plural(R.plurals.opinion_age_days, count)
    is RelativeAge.Weeks -> UiText.plural(R.plurals.opinion_age_weeks, count)
    is RelativeAge.Months -> UiText.plural(R.plurals.opinion_age_months, count)
    is RelativeAge.Years -> UiText.plural(R.plurals.opinion_age_years, count)
}

// El número grande de la cabecera («4,5»).
fun VisibleAverage.valueText(): UiText =
    UiText.of(R.string.opinion_average_value, tenths / TENTHS_PER_STAR.toDouble())

// Descripción hablada de las estrellas: «4,5 de 5 estrellas», y «5 de 5 estrellas» (sin «coma cero»)
// cuando la nota es entera. Se decide con los datos que ya hay, sin redondear.
fun VisibleAverage.starsDescription(): UiText =
    if (tenths % TENTHS_PER_STAR == 0) {
        wholeStarsDescription(tenths / TENTHS_PER_STAR)
    } else {
        decimalStarsDescription(tenths / TENTHS_PER_STAR.toDouble())
    }

fun StarRating.starsDescription(): UiText =
    if (halves % HALVES_PER_STAR == 0) {
        wholeStarsDescription(halves / HALVES_PER_STAR)
    } else {
        decimalStarsDescription(value)
    }

private fun wholeStarsDescription(stars: Int): UiText = UiText.of(R.string.opinion_stars_description_whole, stars)

private fun decimalStarsDescription(stars: Double): UiText = UiText.of(R.string.opinion_stars_description, stars)

// «18 valoraciones» / «1 valoración».
fun ratingsCountText(count: Int): UiText = UiText.plural(R.plurals.opinion_ratings_count, count)

fun noRatingsText(): UiText = UiText.of(R.string.opinion_no_ratings)

// Cada barra del histograma como una frase: «5 estrellas: 12 votos», «1 estrella: 1 voto».
fun histogramBarDescription(stars: Int, votes: Int): UiText = UiText.of(
    R.string.opinion_bar_description,
    UiText.plural(R.plurals.opinion_bar_stars, stars),
    UiText.plural(R.plurals.opinion_bar_votes, votes),
)

private const val TENTHS_PER_STAR = 10
private const val HALVES_PER_STAR = 2
