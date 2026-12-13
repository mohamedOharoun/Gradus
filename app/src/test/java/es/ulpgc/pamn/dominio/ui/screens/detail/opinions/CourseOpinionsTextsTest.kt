package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.screens.detail.DetailTab
import es.ulpgc.pamn.dominio.ui.text.StringResolver
import es.ulpgc.pamn.dominio.ui.text.UiText
import es.ulpgc.pamn.dominio.ui.text.resolve
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

// Los textos de la pestaña «Opiniones» (funciones puras, sin Compose), resueltos con plantillas falsas
// en español. `Locale.US` para que `%.1f` dé «4.5» en cualquier equipo.
class CourseOpinionsTextsTest {

    private val resolver = object : StringResolver {
        override fun string(id: Int, args: List<Any>): String {
            val template = when (id) {
                R.string.detail_tab_about -> "Sobre el curso"
                R.string.detail_tab_opinions -> "Opiniones"
                R.string.detail_tab_opinions_count -> "Opiniones (%1\$d)"
                R.string.opinions_section_title -> "Opiniones"
                R.string.opinions_sort_recent -> "Más recientes"
                R.string.opinions_sort_highest -> "Mejor valoradas"
                R.string.opinions_sort_lowest -> "Peor valoradas"
                R.string.opinions_sort_description -> "Ordenar opiniones: %1\$s"
                R.string.opinions_empty_no_ratings_invite -> "Sé el primero en valorar este curso"
                R.string.opinions_empty_no_text -> "Nadie ha escrito una opinión todavía"
                R.string.opinions_not_found -> "Este curso ya no existe"
                R.string.opinions_load_more_failed -> "No se pudieron cargar más opiniones"
                R.string.rate_card_title -> "¿Qué te está pareciendo el curso?"
                R.string.rate_card_hint -> "Toca una estrella para valorarlo"
                R.string.my_review_title -> "Tu valoración"
                R.string.my_review_edit -> "Editar"
                R.string.detail_header_rating_count -> "(%1\$d)"
                R.string.detail_header_rating_published -> "  ·  %1\$s"
                R.string.detail_header_rating_description -> "%1\$s, %2\$s. Ver opiniones"
                R.string.opinion_stars_description -> "%1\$.1f de 5 estrellas"
                R.string.opinion_stars_description_whole -> "%1\$d de 5 estrellas"
                else -> error("id desconocido $id")
            }
            return String.format(Locale.US, template, *args.map { if (it is UiText) it.resolve(this) else it }.toTypedArray())
        }

        override fun plural(id: Int, count: Int, args: List<Any>): String {
            val (one, other) = when (id) {
                R.plurals.rate_star_description -> "Valorar con %1\$d estrella" to "Valorar con %1\$d estrellas"
                R.plurals.opinion_ratings_count -> "%1\$d valoración" to "%1\$d valoraciones"
                else -> error("id desconocido $id")
            }
            return String.format(Locale.US, if (count == 1) one else other, *args.toTypedArray())
        }
    }

    private fun UiText.es(): String = resolve(resolver)

    @Test
    fun tab_about_has_no_counter() {
        assertEquals("Sobre el curso", DetailTab.ABOUT.label(opinionsTotal = 18).es())
    }

    @Test
    fun tab_opinions_shows_the_total_of_opinions_with_text() {
        assertEquals("Opiniones (18)", DetailTab.OPINIONS.label(opinionsTotal = 18).es())
    }

    @Test
    fun tab_opinions_shows_zero_when_the_total_is_zero() {
        assertEquals("Opiniones (0)", DetailTab.OPINIONS.label(opinionsTotal = 0).es())
    }

    @Test
    fun tab_opinions_has_no_counter_when_the_total_is_unknown() {
        assertEquals("Opiniones", DetailTab.OPINIONS.label(opinionsTotal = null).es())
    }

    @Test
    fun the_three_sort_orders_have_their_own_label() {
        assertEquals("Más recientes", OpinionSort.RECENT.label().es())
        assertEquals("Mejor valoradas", OpinionSort.HIGHEST.label().es())
        assertEquals("Peor valoradas", OpinionSort.LOWEST.label().es())
    }

    @Test
    fun sort_button_is_described_with_the_current_order() {
        assertEquals("Ordenar opiniones: Peor valoradas", sortButtonDescription(OpinionSort.LOWEST).es())
    }

    @Test
    fun section_title_and_empty_states() {
        assertEquals("Opiniones", opinionsSectionTitle().es())
        assertEquals("Sé el primero en valorar este curso", noRatingsInviteText().es())
        assertEquals("Nadie ha escrito una opinión todavía", noOpinionsYetText().es())
        assertEquals("Este curso ya no existe", opinionsNotFoundText().es())
    }

    @Test
    fun load_more_failure_text() {
        assertEquals("No se pudieron cargar más opiniones", loadMoreFailedText().es())
    }

    @Test
    fun rate_card_texts() {
        assertEquals("¿Qué te está pareciendo el curso?", rateCardTitle().es())
        assertEquals("Toca una estrella para valorarlo", rateCardHint().es())
    }

    @Test
    fun rate_star_description_is_singular_for_one_and_plural_for_the_rest() {
        assertEquals("Valorar con 1 estrella", rateStarDescription(1).es())
        assertEquals("Valorar con 2 estrellas", rateStarDescription(2).es())
        assertEquals("Valorar con 5 estrellas", rateStarDescription(5).es())
    }

    @Test
    fun my_review_card_texts() {
        assertEquals("Tu valoración", myReviewTitle().es())
        assertEquals("Editar", myReviewEditText().es())
    }

    @Test
    fun header_rating_count_goes_in_brackets() {
        assertEquals("(18)", headerRatingCountText(18).es())
    }

    @Test
    fun published_text_after_the_rating_has_its_separator() {
        assertEquals("  ·  Publicado en sep 2026", publishedAfterRatingText(UiText.Raw("Publicado en sep 2026")).es())
    }

    @Test
    fun header_rating_description_joins_stars_and_count_and_invites_to_open_reviews() {
        val average = VisibleAverage.of(4.5)!!
        assertEquals(
            "4.5 de 5 estrellas, 18 valoraciones. Ver opiniones",
            headerRatingDescription(average, 18).es(),
        )
    }

    @Test
    fun header_rating_description_uses_the_singular_with_one_rating() {
        val average = VisibleAverage.of(5.0)!!
        assertEquals("5 de 5 estrellas, 1 valoración. Ver opiniones", headerRatingDescription(average, 1).es())
    }
}
