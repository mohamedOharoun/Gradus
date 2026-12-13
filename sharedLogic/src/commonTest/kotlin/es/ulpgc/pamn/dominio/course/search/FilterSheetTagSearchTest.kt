package es.ulpgc.pamn.dominio.course.search

import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Paso 9b de mejora-busqueda-filtros.md: el campo «#» de la hoja de filtros y «Tus etiquetas» (D4, D5 y D6).
class FilterSheetTagSearchTest {

    private val applied = CourseQuery(text = "red", sort = CourseSort.RATING, direction = SortDirection.ASC)

    private fun opened() = FilterSheetState.open(applied, emptyList())

    private fun found(vararg names: String) =
        TagSuggestionsOutcome.Found(names.mapIndexed { index, name -> TagOption(name, 10 - index) })

    // La hoja con el texto «gr» ya respondido con esas etiquetas.
    private fun loadedWith(vararg names: String) =
        opened().withTagText("gr").startTagSearch().receiveTags("gr", found(*names))

    private fun names(sheet: FilterSheetState) = sheet.visibleSuggestions.map { it.name }

    // ── Delegación en TagSearch ──

    @Test
    fun `a sheet opens with an empty tag field`() {
        assertEquals(TagSearch(), opened().tagSearch)
    }

    @Test
    fun `writing in the tag field changes its text`() {
        val sheet = opened().withTagText("gr")
        assertEquals("gr", sheet.tagSearch.text)
        assertTrue(sheet.tagSearchNeeded)
    }

    @Test
    fun `starting the tag search exposes the pending fragment`() {
        val sheet = opened().withTagText(" #Gr").startTagSearch()
        assertEquals("gr", sheet.pendingTagFragment)
        assertFalse(sheet.tagSearchNeeded)
    }

    @Test
    fun `the pending fragment is null when nothing is loading`() {
        assertNull(opened().pendingTagFragment)
        assertNull(loadedWith("grafos").pendingTagFragment)
    }

    @Test
    fun `a response from the server fills the suggestions`() {
        assertEquals(listOf("grafos", "grupos"), names(loadedWith("grafos", "grupos")))
    }

    @Test
    fun `a late response for another fragment changes nothing`() {
        val sheet = opened().withTagText("gr").startTagSearch()
        assertEquals(sheet, sheet.receiveTags("g", found("grafos")))
    }

    @Test
    fun `a failed search can be retried`() {
        val failed = opened().withTagText("gr").startTagSearch().receiveTags("gr", TagSuggestionsOutcome.Unreachable)
        assertEquals(TagSearchStatus.Failed("gr"), failed.tagSearch.status)
        assertEquals("gr", failed.retryTagSearch().pendingTagFragment)
    }

    @Test
    fun `cancelling the tag search stops loading and asks again`() {
        val cancelled = opened().withTagText("gr").startTagSearch().cancelTagSearch("gr")
        assertNull(cancelled.pendingTagFragment)
        assertTrue(cancelled.tagSearchNeeded)
    }

    @Test
    fun `cancelling an old fragment does not touch the loading of the new one`() {
        val sheet = opened().withTagText("datos").startTagSearch()
        assertEquals(sheet, sheet.cancelTagSearch("dat"))
        assertEquals("datos", sheet.cancelTagSearch("dat").pendingTagFragment)
    }

    // ── visibleSuggestions y noMatches ──

    @Test
    fun `a chosen tag is hidden from the suggestions ignoring capitals`() {
        val sheet = loadedWith("grafos", "grupos").toggle("Grafos")
        assertEquals(listOf("grupos"), names(sheet))
    }

    @Test
    fun `the suggestions keep the order of the server`() {
        assertEquals(listOf("zeta", "alfa", "media"), names(loadedWith("zeta", "alfa", "media")))
    }

    @Test
    fun `a removed tag is suggested again`() {
        val sheet = loadedWith("grafos", "grupos").toggle("grafos").toggle("grafos")
        assertEquals(listOf("grafos", "grupos"), names(sheet))
    }

    @Test
    fun `there are no suggestions while idle loading or failed`() {
        val idle = opened()
        val loading = opened().withTagText("gr").startTagSearch()
        val failed = loading.receiveTags("gr", TagSuggestionsOutcome.ServerFailure)
        assertEquals(emptyList(), idle.visibleSuggestions)
        assertEquals(emptyList(), loading.visibleSuggestions)
        assertEquals(emptyList(), failed.visibleSuggestions)
    }

    @Test
    fun `there are no matches when the server sends an empty list`() {
        assertTrue(loadedWith().noMatches)
    }

    @Test
    fun `there are no matches when all the tags are already chosen`() {
        assertTrue(loadedWith("grafos", "grupos").toggle("grafos").toggle("Grupos").noMatches)
    }

    @Test
    fun `there are matches when some tag is still offered`() {
        assertFalse(loadedWith("grafos", "grupos").toggle("grafos").noMatches)
    }

    @Test
    fun `there are no matches to show while idle loading or failed`() {
        val loading = opened().withTagText("gr").startTagSearch()
        val failed = loading.receiveTags("gr", TagSuggestionsOutcome.Unreachable)
        assertFalse(opened().noMatches)
        assertFalse(loading.noMatches)
        assertFalse(failed.noMatches)
    }

    // ── Elegir etiquetas ──

    @Test
    fun `choosing a suggestion adds the tag and empties the field`() {
        val sheet = loadedWith("grafos").chooseSuggestion("grafos")
        assertEquals(listOf("grafos"), sheet.draft.tags)
        assertEquals(TagSearch(), sheet.tagSearch)
    }

    @Test
    fun `choosing a suggestion that is already chosen does not remove it`() {
        val sheet = opened().toggle("Grafos").withTagText("gr").chooseSuggestion("grafos")
        assertEquals(listOf("Grafos"), sheet.draft.tags)
        assertEquals("", sheet.tagSearch.text)
    }

    @Test
    fun `choosing a suggestion ignores the late response of a search in progress`() {
        val sheet = loadedWith("grafos").withTagText("gra").startTagSearch().chooseSuggestion("grafos")
        val late = sheet.receiveTags("gra", found("grafos"))
        assertEquals(sheet, late)
        assertEquals(TagSearch(), late.tagSearch)
    }

    @Test
    fun `choosing a preferred tag adds it and keeps the field`() {
        val sheet = loadedWith("grafos").choosePreferred("redes")
        assertEquals(listOf("redes"), sheet.draft.tags)
        assertEquals(loadedWith("grafos").tagSearch, sheet.tagSearch)
    }

    @Test
    fun `choosing a preferred tag that is already chosen does not remove it`() {
        val sheet = opened().toggle("redes").choosePreferred("redes")
        assertEquals(listOf("redes"), sheet.draft.tags)
    }

    @Test
    fun `the cross of a chosen tag still removes it`() {
        val sheet = opened().choosePreferred("redes").toggle("redes")
        assertEquals(emptyList(), sheet.draft.tags)
    }

    // ── Tus etiquetas ──

    @Test
    fun `the preferred tags to offer hide the chosen ones and keep their order`() {
        val sheet = opened().toggle("Datos")
        assertEquals(listOf("grafos", "redes"), sheet.preferredToOffer(listOf("grafos", "datos", "redes")))
    }

    @Test
    fun `no preferred tags give an empty list`() {
        assertEquals(emptyList(), opened().preferredToOffer(emptyList()))
    }

    // ── Restablecer ──

    @Test
    fun `reset empties the tag field and keeps the text and the sort`() {
        val reset = loadedWith("grafos").toggle("redes").reset()
        assertEquals(TagSearch(), reset.tagSearch)
        assertEquals("red", reset.draft.text)
        assertEquals(CourseSort.RATING, reset.draft.sort)
        assertEquals(SortDirection.ASC, reset.draft.direction)
        assertEquals(emptyList(), reset.draft.tags)
    }

    @Test
    fun `reset ignores the late response of a search in progress`() {
        val reset = opened().withTagText("gr").startTagSearch().reset()
        val late = reset.receiveTags("gr", found("grafos"))
        assertEquals(reset, late)
        assertEquals(TagSearch(), late.tagSearch)
    }

    @Test
    fun `writing in the tag field does not enable reset`() {
        assertFalse(opened().withTagText("gr").canReset)
        assertFalse(loadedWith("grafos").canReset)
    }

    // ── Lo que no se toca ──

    @Test
    fun `the tag field functions do not touch the preview or the draft`() {
        val base = opened().toggle("redes").startPreview("red")
        val after = base.withTagText("gr").startTagSearch().receiveTags("gr", TagSuggestionsOutcome.Unreachable)
            .retryTagSearch().cancelTagSearch("gr").withTagText("gra")
        assertEquals(base.preview, after.preview)
        assertEquals(base.draft, after.draft)
        assertEquals(base.suggestions, after.suggestions)
    }
}
