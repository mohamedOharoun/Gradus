package es.ulpgc.pamn.dominio.ui.components

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.text.StringResolver
import es.ulpgc.pamn.dominio.ui.text.UiText
import es.ulpgc.pamn.dominio.ui.text.resolve
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

// Los textos de las valoraciones y opiniones (funciones puras, sin Compose). Unos tests comparan el
// UiText (qué texto y con qué datos) y otros lo resuelven con plantillas falsas en español.
class OpinionTextsTest {

    // Plantillas como las de values/strings.xml; `Locale.US` para que `%.1f` dé «4.5» en cualquier equipo.
    private val resolver = object : StringResolver {
        override fun string(id: Int, args: List<Any>): String {
            val template = when (id) {
                R.string.opinion_age_today -> "hoy"
                R.string.opinion_average_value -> "%1\$.1f"
                R.string.opinion_stars_description -> "%1\$.1f de 5 estrellas"
                R.string.opinion_stars_description_whole -> "%1\$d de 5 estrellas"
                R.string.opinion_no_ratings -> "Sin valoraciones todavía"
                R.string.opinion_bar_description -> "%1\$s: %2\$s"
                else -> error("id desconocido $id")
            }
            return String.format(Locale.US, template, *args.toTypedArray())
        }

        override fun plural(id: Int, count: Int, args: List<Any>): String {
            val (one, other) = when (id) {
                R.plurals.opinion_age_days -> "hace %1\$d día" to "hace %1\$d días"
                R.plurals.opinion_age_weeks -> "hace %1\$d semana" to "hace %1\$d semanas"
                R.plurals.opinion_age_months -> "hace %1\$d mes" to "hace %1\$d meses"
                R.plurals.opinion_age_years -> "hace %1\$d año" to "hace %1\$d años"
                R.plurals.opinion_ratings_count -> "%1\$d valoración" to "%1\$d valoraciones"
                R.plurals.opinion_bar_stars -> "%1\$d estrella" to "%1\$d estrellas"
                R.plurals.opinion_bar_votes -> "%1\$d voto" to "%1\$d votos"
                else -> error("id desconocido $id")
            }
            return String.format(Locale.US, if (count == 1) one else other, *args.toTypedArray())
        }
    }

    private fun UiText.es(): String = resolve(resolver)

    private fun average(value: Double) = VisibleAverage.of(value)!!

    // --- Antigüedad ---

    @Test
    fun `today is its own text without a number`() {
        val expected = UiText.of(R.string.opinion_age_today)
        assertEquals(expected, RelativeAge.Today.text())
        assertEquals("hoy", RelativeAge.Today.text().es())
    }

    @Test
    fun `days use the days plural with the count`() {
        assertEquals(UiText.plural(R.plurals.opinion_age_days, 1), RelativeAge.Days(1).text())
        assertEquals("hace 1 día", RelativeAge.Days(1).text().es())
        assertEquals("hace 3 días", RelativeAge.Days(3).text().es())
    }

    @Test
    fun `weeks use the weeks plural with the count`() {
        assertEquals(UiText.plural(R.plurals.opinion_age_weeks, 2), RelativeAge.Weeks(2).text())
        assertEquals("hace 1 semana", RelativeAge.Weeks(1).text().es())
        assertEquals("hace 2 semanas", RelativeAge.Weeks(2).text().es())
    }

    @Test
    fun `months use the months plural with the count`() {
        assertEquals(UiText.plural(R.plurals.opinion_age_months, 5), RelativeAge.Months(5).text())
        assertEquals("hace 1 mes", RelativeAge.Months(1).text().es())
        assertEquals("hace 5 meses", RelativeAge.Months(5).text().es())
    }

    @Test
    fun `years use the years plural with the count`() {
        assertEquals(UiText.plural(R.plurals.opinion_age_years, 2), RelativeAge.Years(2).text())
        assertEquals("hace 1 año", RelativeAge.Years(1).text().es())
        assertEquals("hace 2 años", RelativeAge.Years(2).text().es())
    }

    // --- Media ---

    // El argumento es un Double (décimas / 10.0): así la cadena `%1$.1f` pone la coma o el punto del idioma.
    @Test
    fun `the average value is passed as a Double in tenths divided by ten`() {
        assertEquals(UiText.of(R.string.opinion_average_value, 4.5), average(4.5).valueText())
        assertEquals(UiText.of(R.string.opinion_average_value, 0.5), average(0.5).valueText())
        assertEquals(UiText.of(R.string.opinion_average_value, 5.0), average(5.0).valueText())
        assertEquals(UiText.of(R.string.opinion_average_value, 4.3), average(4.3).valueText())
    }

    @Test
    fun `the average value keeps one decimal also when it is whole`() {
        assertEquals("5.0", average(5.0).valueText().es())
        assertEquals("0.5", average(0.5).valueText().es())
    }

    @Test
    fun `the average is rounded to a tenth before it is written`() {
        // 4,26 se ve como 4,3 (VisibleAverage): el texto no vuelve a redondear.
        assertEquals("4.3", average(4.26).valueText().es())
    }

    // --- Descripción de las estrellas ---

    // Las descripciones habladas no dicen «5,0» (se oiría «cinco coma cero»): las notas enteras usan la
    // cadena con un Int y las que tienen media estrella, la del decimal. No se redondea nada.
    @Test
    fun `the stars description of an average says the value out of five`() {
        assertEquals(UiText.of(R.string.opinion_stars_description, 4.3), average(4.3).starsDescription())
        assertEquals("4.3 de 5 estrellas", average(4.3).starsDescription().es())
    }

    @Test
    fun `a whole average is described with an Int and no decimal`() {
        assertEquals(UiText.of(R.string.opinion_stars_description_whole, 5), average(5.0).starsDescription())
        assertEquals(UiText.of(R.string.opinion_stars_description_whole, 1), average(1.0).starsDescription())
        assertEquals("5 de 5 estrellas", average(5.0).starsDescription().es())
        assertEquals("1 de 5 estrellas", average(1.0).starsDescription().es())
    }

    @Test
    fun `an average with half a star keeps the decimal description`() {
        assertEquals(UiText.of(R.string.opinion_stars_description, 4.5), average(4.5).starsDescription())
        assertEquals(UiText.of(R.string.opinion_stars_description, 0.5), average(0.5).starsDescription())
        assertEquals("4.5 de 5 estrellas", average(4.5).starsDescription().es())
    }

    @Test
    fun `a whole opinion rating is described with an Int and no decimal`() {
        val whole = StarRating.fromWhole(5)!!
        assertEquals(UiText.of(R.string.opinion_stars_description_whole, 5), whole.starsDescription())
        assertEquals("5 de 5 estrellas", whole.starsDescription().es())
    }

    @Test
    fun `an opinion rating with half a star keeps the decimal description`() {
        val half = StarRating.of(4.5)!!
        val low = StarRating.of(0.5)!!
        assertEquals(UiText.of(R.string.opinion_stars_description, 4.5), half.starsDescription())
        assertEquals(UiText.of(R.string.opinion_stars_description, 0.5), low.starsDescription())
        assertEquals("4.5 de 5 estrellas", half.starsDescription().es())
    }

    // --- Recuento y sin valoraciones ---

    @Test
    fun `the ratings count uses singular for one and plural for zero and many`() {
        assertEquals(UiText.plural(R.plurals.opinion_ratings_count, 18), ratingsCountText(18))
        assertEquals("1 valoración", ratingsCountText(1).es())
        assertEquals("18 valoraciones", ratingsCountText(18).es())
        assertEquals("0 valoraciones", ratingsCountText(0).es())
    }

    @Test
    fun `no ratings has its own text`() {
        assertEquals(UiText.of(R.string.opinion_no_ratings), noRatingsText())
        assertEquals("Sin valoraciones todavía", noRatingsText().es())
    }

    // --- Barras del histograma ---

    @Test
    fun `a histogram bar is read as stars and votes`() {
        assertEquals("5 estrellas: 12 votos", histogramBarDescription(stars = 5, votes = 12).es())
    }

    @Test
    fun `a histogram bar uses singular for one star and one vote`() {
        assertEquals("1 estrella: 1 voto", histogramBarDescription(stars = 1, votes = 1).es())
    }

    @Test
    fun `a histogram bar without votes says zero votes`() {
        assertEquals("1 estrella: 0 votos", histogramBarDescription(stars = 1, votes = 0).es())
    }

    @Test
    fun `a histogram bar builds its two parts as plurals`() {
        assertEquals(
            UiText.of(
                R.string.opinion_bar_description,
                UiText.plural(R.plurals.opinion_bar_stars, 4),
                UiText.plural(R.plurals.opinion_bar_votes, 4),
            ),
            histogramBarDescription(stars = 4, votes = 4),
        )
    }
}
