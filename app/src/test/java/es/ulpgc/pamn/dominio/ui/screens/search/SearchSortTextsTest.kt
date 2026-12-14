package es.ulpgc.pamn.dominio.ui.screens.search

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.CourseSort.DATE
import es.ulpgc.pamn.dominio.course.search.CourseSort.RATING
import es.ulpgc.pamn.dominio.course.search.SortDirection.ASC
import es.ulpgc.pamn.dominio.course.search.SortDirection.DESC
import es.ulpgc.pamn.dominio.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

// Los textos del orden de los resultados (Paso 7 de mejora-busqueda-filtros.md): qué recurso va con
// cada criterio y dirección. Las palabras de cada idioma están en strings.xml.
class SearchSortTextsTest {

    @Test
    fun `each sort has its label`() {
        assertEquals(UiText.of(R.string.search_sort_date), sortLabel(DATE))
        assertEquals(UiText.of(R.string.search_sort_rating), sortLabel(RATING))
    }

    @Test
    fun `the sort button says the current sort`() {
        assertEquals(UiText.of(R.string.search_sort_button, sortLabel(DATE)), sortButtonText(DATE))
        assertEquals(UiText.of(R.string.search_sort_button, sortLabel(RATING)), sortButtonText(RATING))
    }

    @Test
    fun `the menu button is described with the current sort`() {
        assertEquals(UiText.of(R.string.search_sort_menu_description, sortLabel(DATE)), sortMenuDescription(DATE))
        assertEquals(UiText.of(R.string.search_sort_menu_description, sortLabel(RATING)), sortMenuDescription(RATING))
    }

    @Test
    fun `date descending reads newest first`() {
        assertEquals(UiText.of(R.string.search_sort_date_desc), sortOrderDescription(DATE, DESC))
    }

    @Test
    fun `date ascending reads oldest first`() {
        assertEquals(UiText.of(R.string.search_sort_date_asc), sortOrderDescription(DATE, ASC))
    }

    @Test
    fun `rating descending reads highest rated first`() {
        assertEquals(UiText.of(R.string.search_sort_rating_desc), sortOrderDescription(RATING, DESC))
    }

    @Test
    fun `rating ascending reads lowest rated first`() {
        assertEquals(UiText.of(R.string.search_sort_rating_asc), sortOrderDescription(RATING, ASC))
    }

    @Test
    fun `the direction button action is reverse order`() {
        assertEquals(UiText.of(R.string.search_sort_reverse), REVERSE_ORDER_LABEL)
    }
}
