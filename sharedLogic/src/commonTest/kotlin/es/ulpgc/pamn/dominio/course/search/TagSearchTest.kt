package es.ulpgc.pamn.dominio.course.search

import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Paso 9b de mejora-busqueda-filtros.md: el estado del campo «#» de la hoja de filtros (D4).
class TagSearchTest {

    private val graphs = TagOption("grafos", 4)
    private val found = TagSuggestionsOutcome.Found(listOf(graphs))

    private fun loading(text: String) = TagSearch().withText(text).start()

    private fun loaded(text: String) = loading(text).receive(text.tagKey(), found)

    private fun failed(text: String) = loading(text).receive(text.tagKey(), TagSuggestionsOutcome.Unreachable)

    // ── Estado inicial y fragmento ──

    @Test
    fun `a new tag search is empty and idle`() {
        val search = TagSearch()
        assertEquals("", search.text)
        assertEquals(TagSearchStatus.Idle, search.status)
    }

    @Test
    fun `the fragment drops the hash and the extra spaces`() {
        assertEquals("estructuras de", "  #Estructuras   DE ".tagKey())
        assertEquals("grafos", "#GRAFOS".tagKey())
    }

    @Test
    fun `the fragment is lowercase and keeps the accents`() {
        assertEquals("árbol", "#Árbol".tagKey())
    }

    @Test
    fun `a hash alone or spaces give an empty fragment`() {
        assertEquals("", "#".tagKey())
        assertEquals("", "  ".tagKey())
    }

    @Test
    fun `the fragment of the tag search follows its text`() {
        assertEquals("gr", TagSearch().withText(" #Gr ").fragment)
    }

    // ── withText ──

    @Test
    fun `a text with only a hash goes back to idle`() {
        val search = loaded("gr").withText("#")
        assertEquals(TagSearchStatus.Idle, search.status)
        assertEquals("#", search.text)
        assertFalse(search.searchNeeded)
    }

    @Test
    fun `a text with only spaces goes back to idle`() {
        val search = loaded("gr").withText("   ")
        assertEquals(TagSearchStatus.Idle, search.status)
        assertFalse(search.searchNeeded)
    }

    @Test
    fun `writing keeps the loaded list until the new one arrives`() {
        val search = loaded("gr").withText("gra")
        assertEquals(TagSearchStatus.Loaded("gr", listOf(graphs)), search.status)
        assertEquals("gra", search.text)
    }

    @Test
    fun `writing keeps the loading state`() {
        assertEquals(TagSearchStatus.Loading("gr"), loading("gr").withText("gra").status)
    }

    @Test
    fun `writing keeps the failed state`() {
        assertEquals(TagSearchStatus.Failed("gr"), failed("gr").withText("gra").status)
    }

    // ── searchNeeded ──

    @Test
    fun `a search is needed for a new text`() {
        assertTrue(TagSearch().withText("gr").searchNeeded)
    }

    @Test
    fun `no search is needed without text`() {
        assertFalse(TagSearch().searchNeeded)
        assertFalse(TagSearch().withText("#").searchNeeded)
    }

    @Test
    fun `no search is needed for the same fragment while loading`() {
        assertFalse(loading("gr").searchNeeded)
    }

    @Test
    fun `no search is needed for the same fragment once loaded`() {
        assertFalse(loaded("gr").searchNeeded)
    }

    @Test
    fun `a failed fragment is not asked again by itself`() {
        assertFalse(failed("gr").searchNeeded)
    }

    @Test
    fun `a search is needed again after changing to another fragment`() {
        assertTrue(loaded("gr").withText("gra").searchNeeded)
    }

    @Test
    fun `the same fragment written with a hash and capitals needs no search`() {
        assertFalse(loaded("gr").withText(" #GR ").searchNeeded)
    }

    // ── start y pending ──

    @Test
    fun `start loads the fragment and pending returns it`() {
        val search = TagSearch().withText(" #Gr ").start()
        assertEquals(TagSearchStatus.Loading("gr"), search.status)
        assertEquals("gr", search.pending)
    }

    @Test
    fun `start with an empty fragment changes nothing`() {
        val search = TagSearch().withText("#")
        assertEquals(search, search.start())
    }

    @Test
    fun `pending is null when nothing is loading`() {
        assertNull(TagSearch().pending)
        assertNull(loaded("gr").pending)
        assertNull(failed("gr").pending)
    }

    // ── receive ──

    @Test
    fun `a found response becomes loaded`() {
        assertEquals(TagSearchStatus.Loaded("gr", listOf(graphs)), loaded("gr").status)
    }

    @Test
    fun `an unreachable response becomes failed`() {
        assertEquals(TagSearchStatus.Failed("gr"), failed("gr").status)
    }

    @Test
    fun `a server failure becomes failed`() {
        val search = loading("gr").receive("gr", TagSuggestionsOutcome.ServerFailure)
        assertEquals(TagSearchStatus.Failed("gr"), search.status)
    }

    @Test
    fun `a late response from another fragment is ignored`() {
        val search = loading("gr")
        assertEquals(search, search.receive("g", found))
    }

    @Test
    fun `a response while idle is ignored`() {
        val search = TagSearch().withText("gr")
        assertEquals(search, search.receive("gr", found))
    }

    @Test
    fun `a response once loaded is ignored`() {
        val search = loaded("gr")
        assertEquals(search, search.receive("gr", TagSuggestionsOutcome.Unreachable))
    }

    @Test
    fun `a response once failed is ignored`() {
        val search = failed("gr")
        assertEquals(search, search.receive("gr", found))
    }

    @Test
    fun `going back to the same fragment accepts its response`() {
        val search = loading("gr").withText("gra").withText("gr")
        assertFalse(search.searchNeeded)
        assertEquals(TagSearchStatus.Loaded("gr", listOf(graphs)), search.receive("gr", found).status)
    }

    // Se sigue viendo la última lista mientras se escribe, marcada con su fragmento; `searchNeeded` pide el nuevo.
    @Test
    fun `a response for the old text is accepted while a longer one is typed`() {
        val search = loading("dat").withText("datos").receive("dat", found)
        assertEquals(TagSearchStatus.Loaded("dat", listOf(graphs)), search.status)
        assertEquals("datos", search.text)
        assertTrue(search.searchNeeded)
    }

    @Test
    fun `a failure for the old text does not stop asking for the new one`() {
        val search = loading("dat").withText("datos").receive("dat", TagSuggestionsOutcome.Unreachable)
        assertEquals(TagSearchStatus.Failed("dat"), search.status)
        assertTrue(search.searchNeeded)
    }

    @Test
    fun `a response after the text went empty is ignored`() {
        val search = loading("gr").withText("#")
        assertEquals(search, search.receive("gr", found))
    }

    // ── retry ──

    @Test
    fun `retry from failed loads the same fragment again`() {
        val search = failed("gr").retry()
        assertEquals(TagSearchStatus.Loading("gr"), search.status)
        assertEquals("gr", search.pending)
    }

    @Test
    fun `retry with a changed text retries the fragment that failed`() {
        val search = failed("gr").withText("gra").retry()
        assertEquals(TagSearchStatus.Loading("gr"), search.status)
        assertEquals("gra", search.text)
        assertTrue(search.searchNeeded)
    }

    @Test
    fun `retry is ignored while idle`() {
        val search = TagSearch().withText("gr")
        assertEquals(search, search.retry())
    }

    @Test
    fun `retry is ignored while loading`() {
        val search = loading("gr")
        assertEquals(search, search.retry())
    }

    @Test
    fun `retry is ignored once loaded`() {
        val search = loaded("gr")
        assertEquals(search, search.retry())
    }

    // ── cancel y cleared ──

    @Test
    fun `cancel stops loading and the search is asked again`() {
        val search = loading("gr").cancel("gr")
        assertEquals(TagSearchStatus.Idle, search.status)
        assertEquals("gr", search.text)
        assertNull(search.pending)
        assertTrue(search.searchNeeded)
    }

    @Test
    fun `a response after cancel is ignored`() {
        val search = loading("gr").cancel("gr")
        assertEquals(search, search.receive("gr", found))
    }

    @Test
    fun `cancel while idle changes nothing`() {
        val search = TagSearch().withText("gr")
        assertEquals(search, search.cancel("gr"))
    }

    @Test
    fun `cancel once loaded changes nothing`() {
        val search = loaded("gr")
        assertEquals(search, search.cancel("gr"))
    }

    @Test
    fun `cancel once failed changes nothing`() {
        val search = failed("gr")
        assertEquals(search, search.cancel("gr"))
    }

    // El ViewModel cancela la petición vieja cuando la nueva ya ha empezado: no debe borrar su carga.
    @Test
    fun `cancelling an old fragment does not touch the loading of the new one`() {
        val search = loading("datos")
        assertEquals(search, search.cancel("dat"))
    }

    @Test
    fun `cleared goes back to the empty tag search`() {
        assertEquals(TagSearch(), loaded("gr").cleared())
    }
}
