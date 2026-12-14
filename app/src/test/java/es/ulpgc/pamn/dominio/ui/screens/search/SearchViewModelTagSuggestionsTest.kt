package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.lifecycle.viewmodel.MutableCreationExtras
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.DraftCount
import es.ulpgc.pamn.dominio.course.search.SearchStatus
import es.ulpgc.pamn.dominio.course.search.TagSearchStatus
import es.ulpgc.pamn.dominio.course.tag.CourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.FakeCourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.catalog
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.draftCount
import es.ulpgc.pamn.dominio.ui.screens.search.SearchViewModel.Companion.TYPING_PAUSE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

// El campo «#» de la hoja de filtros en SearchViewModel (tarea 10a de mejora-busqueda-filtros.md): la
// pausa de 300 ms, la petición de sugerencias, su cancelación y «Tus etiquetas». Mismo reloj simulado
// que SearchViewModelFiltersTest: nada ocurre hasta runCurrent, advanceTimeBy o advanceUntilIdle.
// Con DelayedCourseTagGateway la petición espera a que el test la suelte: así se puede teclear, elegir
// o cerrar la hoja con una petición en camino.
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTagSuggestionsTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val grafos = TagOption("grafos", 3)
    private val datos = TagOption("datos", 2)
    private val redes = TagOption("redes", 2)
    private val options = listOf(grafos, datos, redes)

    private val SearchViewModel.tagStatus: TagSearchStatus? get() = filters?.tagSearch?.status

    // Buscar con el catálogo cargado y la hoja abierta.
    private fun TestScope.opened(
        tags: CourseTagGateway,
        courses: CourseGateway = FakeCourseGateway(searchAnswer = catalog()),
        preferred: Flow<List<String>> = emptyFlow(),
    ): SearchViewModel {
        val viewModel = SearchViewModel(courses, tagGateway = tags, preferredTagValues = preferred)
        advanceUntilIdle()
        viewModel.onOpenFilters()
        return viewModel
    }

    private fun TestScope.afterPause() {
        advanceTimeBy(TYPING_PAUSE)
        runCurrent()
    }

    private fun TestScope.partOfThePause() {
        advanceTimeBy(TYPING_PAUSE - 1.milliseconds)
        runCurrent()
    }

    // --- La pausa y la petición ---

    @Test
    fun `asks for nothing before the pause`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("datos")
        partOfThePause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `asks once after the pause with the cleaned fragment`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("  #Datos ")
        afterPause()
        assertEquals(listOf("datos"), tags.requests)
        assertEquals("  #Datos ", viewModel.filters?.tagSearch?.text)
    }

    @Test
    fun `typing fast asks only for the last text`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("d")
        advanceTimeBy(100.milliseconds)
        viewModel.onTagTextChange("da")
        advanceTimeBy(100.milliseconds)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(listOf("dat"), tags.requests)
    }

    @Test
    fun `a text left as a hash asks for nothing and keeps the list idle`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("#")
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `a text of spaces asks for nothing and keeps the list idle`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("   ")
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `erasing the text during the wait asks for nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        advanceTimeBy(100.milliseconds)
        viewModel.onTagTextChange("")
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `emptying the field with a request on its way stops it and leaves the list idle`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        viewModel.onTagTextChange("")
        runCurrent()
        assertEquals(listOf("dat"), tags.cancelled)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)

        tags.releaseAll()
        advanceUntilIdle()
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `typing in the field does not change the draft and does not count`() = runTest {
        val courses = FakeCourseGateway(searchAnswer = catalog())
        val viewModel = opened(FakeCourseTagGateway(options), courses)
        viewModel.onTagTextChange("gra")
        afterPause()
        advanceUntilIdle()
        assertEquals(CourseQuery.EMPTY, viewModel.filters?.draft)
        assertEquals(listOf(CourseQuery.EMPTY to 0), courses.searches)
    }

    // --- Lo que responde el servidor ---

    @Test
    fun `found suggestions are visible`() = runTest {
        val viewModel = opened(FakeCourseTagGateway(options))
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(listOf(datos), viewModel.filters?.visibleSuggestions)
        assertEquals(TagSearchStatus.Loaded("dat", listOf(datos)), viewModel.tagStatus)
    }

    @Test
    fun `an unreachable server leaves the list failed`() = runTest {
        val tags = FakeCourseTagGateway(answer = { TagSuggestionsOutcome.Unreachable })
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(TagSearchStatus.Failed("dat"), viewModel.tagStatus)
    }

    @Test
    fun `a server failure leaves the list failed`() = runTest {
        val tags = FakeCourseTagGateway(answer = { TagSuggestionsOutcome.ServerFailure })
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(TagSearchStatus.Failed("dat"), viewModel.tagStatus)
    }

    @Test
    fun `a failed fragment is not asked again by itself`() = runTest {
        val tags = FakeCourseTagGateway(answer = { TagSuggestionsOutcome.Unreachable })
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        viewModel.onTagTextChange("dat ")
        afterPause()
        assertEquals(listOf("dat"), tags.requests)
        assertEquals(TagSearchStatus.Failed("dat"), viewModel.tagStatus)
    }

    @Test
    fun `the same fragment again does not ask again`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("datos")
        afterPause()
        viewModel.onTagTextChange("datos ")
        afterPause()
        assertEquals(listOf("datos"), tags.requests)
    }

    // --- Escribir con una petición en camino ---

    @Test
    fun `typing during a request does not cancel it during the wait and its answer is accepted`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(TagSearchStatus.Loading("dat"), viewModel.tagStatus)

        viewModel.onTagTextChange("datos")
        partOfThePause()
        assertEquals(emptyList<String>(), tags.cancelled)
        tags.release("dat")
        runCurrent()
        // La lista de «dat» se ve con su fragmento mientras se espera a pedir «datos».
        assertEquals(TagSearchStatus.Loaded("dat", listOf(datos)), viewModel.tagStatus)
        assertEquals("datos", viewModel.filters?.tagSearch?.fragment)
    }

    @Test
    fun `the new request cancels the old one and its cancellation leaves the new load alone`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        viewModel.onTagTextChange("datos")
        afterPause()
        assertEquals(listOf("dat", "datos"), tags.requests)
        assertEquals(listOf("dat"), tags.cancelled)
        assertEquals(TagSearchStatus.Loading("datos"), viewModel.tagStatus)

        tags.releaseAll()
        runCurrent()
        assertEquals(TagSearchStatus.Loaded("datos", listOf(datos)), viewModel.tagStatus)
    }

    // --- Reintentar ---

    @Test
    fun `retry asks at once without the pause for the fragment that failed`() = runTest {
        var failures = 1
        val tags = FakeCourseTagGateway(options, answer = { query ->
            if (failures-- > 0) TagSuggestionsOutcome.Unreachable else TagSuggestionsOutcome.Found(options.filter { query in it.name })
        })
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(TagSearchStatus.Failed("dat"), viewModel.tagStatus)

        viewModel.onRetryTagSearch()
        runCurrent()
        assertEquals(listOf("dat", "dat"), tags.requests)
        assertEquals(TagSearchStatus.Loaded("dat", listOf(datos)), viewModel.tagStatus)
    }

    @Test
    fun `retry without a failure asks for nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onRetryTagSearch()
        runCurrent()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `retry during the load does not cancel the request nor ask again and accepts its answer`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(TagSearchStatus.Loading("dat"), viewModel.tagStatus)

        viewModel.onRetryTagSearch()
        runCurrent()
        assertEquals(listOf("dat"), tags.requests)
        assertEquals(emptyList<String>(), tags.cancelled)

        tags.releaseAll()
        runCurrent()
        assertEquals(TagSearchStatus.Loaded("dat", listOf(datos)), viewModel.tagStatus)
    }

    @Test
    fun `retry while the wait for another text runs never leaves the old load hanging`() = runTest {
        val tags = DelayedCourseTagGateway(
            FakeCourseTagGateway(options, answer = { query ->
                if (query == "dat") TagSuggestionsOutcome.Unreachable else TagSuggestionsOutcome.Found(listOf(datos))
            }),
        )
        val viewModel = opened(tags)
        viewModel.onTagTextChange("dat")
        afterPause()
        tags.release("dat")
        runCurrent()
        assertEquals(TagSearchStatus.Failed("dat"), viewModel.tagStatus)

        viewModel.onTagTextChange("datos")
        viewModel.onRetryTagSearch()
        partOfThePause()
        assertEquals(TagSearchStatus.Loading("dat"), viewModel.tagStatus)

        // Vence la pausa: se pide «datos» y la petición de «dat» que seguía en camino se cancela.
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(listOf("dat", "dat", "datos"), tags.requests)
        assertEquals(listOf("dat"), tags.cancelled)
        assertEquals(TagSearchStatus.Loading("datos"), viewModel.tagStatus)

        tags.releaseAll()
        runCurrent()
        assertEquals(TagSearchStatus.Loaded("datos", listOf(datos)), viewModel.tagStatus)
    }

    // --- Elegir una sugerencia ---

    @Test
    fun `choosing a suggestion adds the tag, empties the field and counts the draft`() = runTest {
        val courses = FakeCourseGateway(searchAnswer = catalog())
        val viewModel = opened(FakeCourseTagGateway(options), courses)
        viewModel.onTagTextChange("gra")
        afterPause()
        viewModel.onChooseSuggestion("grafos")
        assertTrue(viewModel.filters!!.isSelected("grafos"))
        assertEquals("", viewModel.filters?.tagSearch?.text)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)

        afterPause()
        advanceUntilIdle()
        assertEquals(DraftCount.Known(3), viewModel.draftCount())
    }

    @Test
    fun `a late answer after choosing a suggestion changes nothing`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        afterPause()
        viewModel.onChooseSuggestion("grafos")
        tags.releaseAll()
        advanceUntilIdle()
        assertEquals(listOf("gra"), tags.cancelled)
        assertEquals("", viewModel.filters?.tagSearch?.text)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
        assertTrue(viewModel.filters!!.isSelected("grafos"))
    }

    @Test
    fun `choosing a suggestion during the wait cancels the wait`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        advanceTimeBy(100.milliseconds)
        viewModel.onChooseSuggestion("grafos")
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    // --- Elegir una preferida ---

    @Test
    fun `choosing a preferred tag adds it and leaves the field alone`() = runTest {
        val courses = FakeCourseGateway(searchAnswer = catalog())
        val viewModel = opened(FakeCourseTagGateway(options), courses)
        viewModel.onTagTextChange("red")
        afterPause()
        viewModel.onChoosePreferred("grafos")
        assertTrue(viewModel.filters!!.isSelected("grafos"))
        assertEquals("red", viewModel.filters?.tagSearch?.text)
        assertEquals(TagSearchStatus.Loaded("red", listOf(redes)), viewModel.tagStatus)

        afterPause()
        advanceUntilIdle()
        assertEquals(DraftCount.Known(3), viewModel.draftCount())
    }

    @Test
    fun `choosing a preferred tag does not stop a request on its way`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("red")
        afterPause()
        viewModel.onChoosePreferred("grafos")
        tags.releaseAll()
        runCurrent()
        assertEquals(emptyList<String>(), tags.cancelled)
        assertEquals(TagSearchStatus.Loaded("red", listOf(redes)), viewModel.tagStatus)
    }

    // --- Restablecer, aplicar y cerrar ---

    @Test
    fun `resetting empties the field and stops the request`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        afterPause()
        viewModel.onResetFilters()
        assertEquals("", viewModel.filters?.tagSearch?.text)
        tags.releaseAll()
        advanceUntilIdle()
        assertEquals(listOf("gra"), tags.cancelled)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `resetting during the wait asks for nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        advanceTimeBy(100.milliseconds)
        viewModel.onResetFilters()
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
    }

    @Test
    fun `applying the filters stops the tag request`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        afterPause()
        viewModel.onApplyFilters()
        runCurrent()
        assertNull(viewModel.filters)
        assertEquals(listOf("gra"), tags.cancelled)
    }

    @Test
    fun `applying the filters during the wait asks for nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        advanceTimeBy(100.milliseconds)
        viewModel.onApplyFilters()
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
    }

    @Test
    fun `closing the sheet stops the request and reopening shows an empty field`() = runTest {
        val tags = DelayedCourseTagGateway(FakeCourseTagGateway(options))
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        afterPause()
        viewModel.onCloseFilters()
        assertNull(viewModel.filters)
        tags.releaseAll()
        runCurrent()
        assertEquals(listOf("gra"), tags.cancelled)

        viewModel.onOpenFilters()
        advanceUntilIdle()
        assertEquals("", viewModel.filters?.tagSearch?.text)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `closing the sheet during the wait asks for nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = opened(tags)
        viewModel.onTagTextChange("gra")
        advanceTimeBy(100.milliseconds)
        viewModel.onCloseFilters()
        viewModel.onOpenFilters()
        afterPause()
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(TagSearchStatus.Idle, viewModel.tagStatus)
    }

    @Test
    fun `with the sheet closed typing in the field does nothing`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), tagGateway = tags)
        advanceUntilIdle()
        viewModel.onTagTextChange("gra")
        afterPause()
        assertNull(viewModel.filters)
        assertEquals(emptyList<String>(), tags.requests)
        assertEquals(SearchStatus.Ready, viewModel.search.status)
    }

    // --- «Tus etiquetas» ---

    @Test
    fun `without a flow the preferred tags are empty`() = runTest {
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()))
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.preferredTags)
    }

    @Test
    fun `the preferred tags follow the flow live`() = runTest {
        val preferred = MutableStateFlow(listOf("grafos"))
        val viewModel = opened(FakeCourseTagGateway(options), preferred = preferred)
        runCurrent()
        assertEquals(listOf("grafos"), viewModel.preferredTags)

        preferred.value = listOf("redes", "grafos")
        runCurrent()
        assertEquals(listOf("redes", "grafos"), viewModel.preferredTags)
    }

    @Test
    fun `the factory connects the tag gateway and the preferred tags`() = runTest {
        val tags = FakeCourseTagGateway(options)
        val preferred = MutableStateFlow(listOf("grafos"))
        val viewModel = SearchViewModel.factory(
            FakeCourseGateway(searchAnswer = catalog()), EnrolledCourses.NONE, CourseRatingUpdates(), tags, preferred,
        ).create(SearchViewModel::class.java, MutableCreationExtras())
        advanceUntilIdle()
        assertEquals(listOf("grafos"), viewModel.preferredTags)
        preferred.value = listOf("redes")
        runCurrent()
        assertEquals(listOf("redes"), viewModel.preferredTags)

        viewModel.onOpenFilters()
        viewModel.onTagTextChange("dat")
        afterPause()
        assertEquals(listOf("dat"), tags.requests)
        assertEquals(listOf(datos), viewModel.filters?.visibleSuggestions)
    }

    @Test
    fun `a flow that fails does not take the search down`() = runTest {
        val broken = flow<List<String>> {
            emit(listOf("grafos"))
            throw IOException("settings unreadable")
        }
        val viewModel = opened(FakeCourseTagGateway(options), preferred = broken)
        advanceUntilIdle()
        assertEquals(listOf("grafos"), viewModel.preferredTags)
        assertEquals(SearchStatus.Ready, viewModel.search.status)
    }
}
