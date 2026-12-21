package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.DraftCount
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.search.PublishedWithin
import es.ulpgc.pamn.dominio.course.search.TagSearch
import es.ulpgc.pamn.dominio.course.search.TagSearchStatus
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Hoja de filtros: qué enseña y cuándo avisa (secciones Etiquetas, Creador y Fecha de publicación).
// La lógica de estado se prueba en sharedLogic (FilterSheetStateTest); aquí solo lo que depende de
// Compose. Se ejecutan en el emulador: ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class FilterSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun state(
        selected: List<String> = emptyList(),
        author: String = "",
        published: PublishedWithin = PublishedWithin.ANY,
        tagSearch: TagSearch = TagSearch(),
    ) = FilterSheetState(
        draft = CourseQuery(tags = selected, author = author, published = published),
        tagSearch = tagSearch,
    )

    private fun show(
        state: FilterSheetState,
        actions: SearchActions = SearchActions(),
        count: DraftCount = DraftCount.Counting,
        preferredTags: List<String> = emptyList(),
        showPreferredTags: Boolean = true,
    ) = composeRule.setContentInSpanish {
        GradusTheme {
            FilterSheet(
                state = state,
                count = count,
                actions = actions,
                preferredTags = preferredTags,
                showPreferredTags = showPreferredTags,
            )
        }
    }

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
    private val politeLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val notClickable = SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick)
    private val noProgressInfo = SemanticsMatcher.keyNotDefined(SemanticsProperties.ProgressBarRangeInfo)

    // La zona táctil de 48 dp no se ve en los límites del nodo (ver FilterChipsTest): se toca fuera del dibujo.
    private fun SemanticsNodeInteraction.tapAbove(distance: Dp) =
        performTouchInput { click(Offset(center.x, center.y - distance.toPx())) }

    // Lo que tarda la hoja en esconderse: se espera a que se cumpla la condición en vez de dormir.
    private fun waitUntil(condition: () -> Boolean) = composeRule.waitUntil(timeoutMillis = 5_000, condition)

    private fun tagSearchField() = composeRule.onNode(hasSetTextAction() and hasContentDescription("Buscar etiquetas"))

    private fun creatorField() = composeRule.onNode(hasSetTextAction() and hasContentDescription("Creador"))

    // --- Títulos ---

    @Test
    fun the_title_is_a_heading_and_the_tags_section_has_no_hint() {
        show(state())

        composeRule.onNodeWithText("Filtros").assertIsDisplayed().assert(heading)
        composeRule.onNodeWithText("Etiquetas").assertIsDisplayed().assert(heading)
        composeRule.onNodeWithText("· elige una o varias").assertDoesNotExist()
    }

    // --- Chips de etiquetas elegidas (Paso 10b) ---

    @Test
    fun selected_tag_chips_remove_on_tap_and_have_talkback_description_and_48dp_target() {
        val toggled = mutableListOf<String>()
        show(state(selected = listOf("grafos")), SearchActions(onToggleTag = { toggled += it }))

        val chip = composeRule.onNodeWithContentDescription("Quitar filtro grafos")
        chip.assertIsDisplayed().assert(isButton)
        composeRule.onNodeWithText("#grafos").assertDoesNotExist()

        chip.tapAbove(22.dp)

        assertEquals(listOf("grafos"), toggled)
    }

    @Test
    fun without_selected_tags_no_remove_chip_is_shown() {
        show(state(selected = emptyList()), preferredTags = listOf("algoritmos"))

        composeRule.onNodeWithContentDescription("Quitar filtro algoritmos").assertDoesNotExist()
    }

    @Test
    fun selected_tag_chips_are_one_row_apart_with_no_extra_vertical_gap() {
        // Cada chip ya reserva 48 dp de alto para el toque, así que el FlowRow no añade hueco vertical.
        val long = listOf("etiqueta de prueba muy larga 1", "etiqueta de prueba muy larga 2", "etiqueta de prueba muy larga 3")
        show(state(selected = long))

        val centers = long.map { tag ->
            val bounds = composeRule.onNodeWithContentDescription("Quitar filtro $tag").getBoundsInRoot()
            (bounds.top + bounds.bottom) / 2
        }

        assertEquals(48f, (centers[1] - centers[0]).value, 0.5f)
        assertEquals(48f, (centers[2] - centers[1]).value, 0.5f)
    }

    // --- Campo «#» (Paso 10b) ---

    @Test
    fun tag_field_shows_hint_and_reports_typing_and_clear() {
        val typed = mutableListOf<String>()
        show(state(), SearchActions(onTagTextChange = { typed += it }))

        composeRule.onNodeWithText("Escribe una etiqueta").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Borrar etiqueta escrita").assertDoesNotExist()

        tagSearchField().performTextInput("dat")

        assertEquals(listOf("dat"), typed)
    }

    @Test
    fun tag_field_clear_button_clears_text_and_is_at_least_48dp() {
        val typed = mutableListOf<String>()
        show(
            state(tagSearch = TagSearch(text = "datos")),
            SearchActions(onTagTextChange = { typed += it }),
        )

        val clear = composeRule.onNodeWithContentDescription("Borrar etiqueta escrita")
        clear.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        clear.performClick()

        assertEquals(listOf(""), typed)
    }

    @Test
    fun pressing_done_on_tag_field_does_not_add_any_tag() {
        var added = 0
        show(
            state(tagSearch = TagSearch(text = "grafos")),
            SearchActions(
                onToggleTag = { added++ },
                onChooseSuggestion = { added++ },
                onChoosePreferred = { added++ },
            ),
        )

        tagSearchField().performImeAction()
        composeRule.waitForIdle()

        assertEquals(0, added)
    }

    // --- Desplegable de sugerencias (Paso 10b) ---

    @Test
    fun idle_tag_search_shows_no_dropdown_messages() {
        show(state(tagSearch = TagSearch(text = "", status = TagSearchStatus.Idle)))

        composeRule.onNodeWithText("Buscando etiquetas…").assertDoesNotExist()
        composeRule.onNodeWithText("No se pudieron cargar las etiquetas").assertDoesNotExist()
    }

    @Test
    fun suggestion_rows_report_chosen_name_have_talkback_description_and_are_48dp_tall() {
        val chosen = mutableListOf<String>()
        val suggestions = listOf(
            TagOption("grafos", 2),
            TagOption("estructuras de datos", 1),
            TagOption("bases de datos", 4),
        )
        show(
            state(
                selected = listOf("grafos"),
                tagSearch = TagSearch(text = "datos", status = TagSearchStatus.Loaded("datos", suggestions)),
            ),
            SearchActions(onChooseSuggestion = { chosen += it }),
        )

        // Las ya elegidas no aparecen en las sugerencias.
        composeRule.onNodeWithContentDescription("Añadir etiqueta grafos, 2 cursos").assertDoesNotExist()

        val first = composeRule.onNodeWithContentDescription("Añadir etiqueta estructuras de datos, 1 curso")
        val second = composeRule.onNodeWithContentDescription("Añadir etiqueta bases de datos, 4 cursos")
        first.assertIsDisplayed().assert(isButton).assertHeightIsAtLeast(48.dp)
        second.assertIsDisplayed().assert(isButton).assertHeightIsAtLeast(48.dp)

        first.performClick()

        assertEquals(listOf("estructuras de datos"), chosen)
    }

    @Test
    fun loading_row_shows_message_with_polite_live_region_and_no_progress_semantics() {
        show(state(tagSearch = TagSearch(text = "dat", status = TagSearchStatus.Loading("dat"))))

        composeRule.onNode(politeLiveRegion)
            .assertIsDisplayed()
            .assertTextEquals("Buscando etiquetas…")
            .assert(noProgressInfo)
    }

    @Test
    fun no_matches_row_uses_status_fragment_is_not_clickable_and_has_polite_live_region() {
        var chosen = 0
        // El texto del campo ya cambió a «rustacean», pero la respuesta es del fragmento «rust».
        show(
            state(
                tagSearch = TagSearch(
                    text = "rustacean",
                    status = TagSearchStatus.Loaded("rust", emptyList()),
                ),
            ),
            SearchActions(onChooseSuggestion = { chosen++ }),
        )

        val row = composeRule.onNodeWithText("Ninguna etiqueta coincide con «rust»")
        row.assertIsDisplayed().assert(politeLiveRegion).assert(notClickable)
        composeRule.onNodeWithText("Ninguna etiqueta coincide con «rustacean»").assertDoesNotExist()

        row.performClick()
        composeRule.waitForIdle()
        assertEquals(0, chosen)
    }

    @Test
    fun when_all_loaded_suggestions_are_already_selected_it_shows_no_matches_with_status_fragment() {
        val loaded = listOf(TagOption("estructuras de datos", 1), TagOption("bases de datos", 2))
        show(
            state(
                selected = listOf("estructuras de datos", "bases de datos"),
                tagSearch = TagSearch(text = "datos nuevos", status = TagSearchStatus.Loaded("datos", loaded)),
            ),
        )

        composeRule.onNodeWithText("Ninguna etiqueta coincide con «datos»")
            .assertIsDisplayed()
            .assert(politeLiveRegion)
            .assert(notClickable)
        composeRule.onNodeWithText("Ninguna etiqueta coincide con «datos nuevos»").assertDoesNotExist()
    }

    @Test
    fun failed_row_shows_error_with_polite_live_region_and_retry_button_of_48dp() {
        var retries = 0
        show(
            state(tagSearch = TagSearch(text = "dat", status = TagSearchStatus.Failed("dat"))),
            SearchActions(onRetryTagSearch = { retries++ }),
        )

        composeRule.onNodeWithText("No se pudieron cargar las etiquetas").assertIsDisplayed().assert(politeLiveRegion)
        val retry = composeRule.onNodeWithText("Reintentar")
        retry.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        retry.performClick()

        assertEquals(1, retries)
    }

    // --- «Tus etiquetas» y tarjeta vacía (Paso 10b) ---

    @Test
    fun preferred_tags_shows_only_unselected_chips_reports_tap_and_has_talkback_and_48dp_target() {
        val chosen = mutableListOf<String>()
        show(
            state(selected = listOf("grafos")),
            actions = SearchActions(onChoosePreferred = { chosen += it }),
            preferredTags = listOf("grafos", "algoritmos", "kotlin"),
        )

        composeRule.onNodeWithText("Tus etiquetas").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Añadir etiqueta grafos").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()

        val chip = composeRule.onNodeWithContentDescription("Añadir etiqueta algoritmos")
        chip.assertIsDisplayed().assert(isButton)
        composeRule.onNodeWithContentDescription("Añadir etiqueta kotlin").assertIsDisplayed()

        chip.tapAbove(22.dp)

        assertEquals(listOf("algoritmos"), chosen)
    }

    @Test
    fun preferred_tag_chips_are_one_row_apart_with_no_extra_vertical_gap() {
        val long = listOf("etiqueta preferida muy larga 1", "etiqueta preferida muy larga 2", "etiqueta preferida muy larga 3")
        show(state(), preferredTags = long)

        val centers = long.map { tag ->
            val bounds = composeRule.onNodeWithContentDescription("Añadir etiqueta $tag").getBoundsInRoot()
            (bounds.top + bounds.bottom) / 2
        }

        assertEquals(48f, (centers[1] - centers[0]).value, 0.5f)
        assertEquals(48f, (centers[2] - centers[1]).value, 0.5f)
    }

    @Test
    fun empty_preferred_tags_card_reports_onOpenPreferredTags_and_link_is_at_least_48dp() {
        var opened = 0
        show(
            state(),
            actions = SearchActions(onOpenPreferredTags = { opened++ }),
            preferredTags = emptyList(),
        )

        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Guarda las etiquetas que más te interesan y aparecerán aquí, a un toque.")
            .assertIsDisplayed()
        val link = composeRule.onNodeWithText("Personalizar mis etiquetas")
        link.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        link.performClick()

        assertEquals(1, opened)
    }

    @Test
    fun when_all_preferred_tags_are_selected_nothing_is_shown_below_the_field() {
        show(
            state(selected = listOf("grafos", "algoritmos")),
            preferredTags = listOf("grafos", "algoritmos"),
        )

        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Guarda las etiquetas que más te interesan y aparecerán aquí, a un toque.")
            .assertDoesNotExist()
    }

    @Test
    fun when_preferred_tags_are_hidden_your_tags_and_customize_card_do_not_appear_with_preferred_tags() {
        show(
            state(),
            preferredTags = listOf("algoritmos", "kotlin"),
            showPreferredTags = false,
        )

        tagSearchField().assertIsDisplayed()
        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Añadir etiqueta algoritmos").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Guarda las etiquetas que más te interesan y aparecerán aquí, a un toque.")
            .assertDoesNotExist()
    }

    @Test
    fun when_preferred_tags_are_hidden_customize_card_does_not_appear_with_empty_preferred_tags() {
        show(
            state(),
            preferredTags = emptyList(),
            showPreferredTags = false,
        )

        tagSearchField().assertIsDisplayed()
        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Guarda las etiquetas que más te interesan y aparecerán aquí, a un toque.")
            .assertDoesNotExist()
    }

    @Test
    fun when_preferred_tags_are_hidden_selected_chips_tag_field_and_suggestions_still_work() {
        val toggled = mutableListOf<String>()
        val typed = mutableListOf<String>()
        val chosen = mutableListOf<String>()
        val suggestions = listOf(TagOption("bases de datos", 4))
        var tagText by mutableStateOf("datos")
        composeRule.setContentInSpanish {
            GradusTheme {
                FilterSheet(
                    state = state(
                        selected = listOf("grafos"),
                        tagSearch = TagSearch(text = tagText, status = TagSearchStatus.Loaded("datos", suggestions)),
                    ),
                    count = DraftCount.Counting,
                    actions = SearchActions(
                        onToggleTag = { toggled += it },
                        onTagTextChange = {
                            tagText = it
                            typed += it
                        },
                        onChooseSuggestion = { chosen += it },
                    ),
                    preferredTags = listOf("algoritmos"),
                    showPreferredTags = false,
                )
            }
        }

        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Quitar filtro grafos").assertIsDisplayed().performClick()
        tagSearchField().assertIsDisplayed().performTextReplacement("kotlin")
        composeRule.onNodeWithContentDescription("Añadir etiqueta bases de datos, 4 cursos")
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf("grafos"), toggled)
        assertEquals(listOf("kotlin"), typed)
        assertEquals(listOf("bases de datos"), chosen)
    }

    // --- Restablecer ---

    @Test
    fun reset_is_disabled_without_selected_tags_and_does_not_report() {
        var resets = 0
        show(state(selected = emptyList()), SearchActions(onResetFilters = { resets++ }))

        composeRule.onNodeWithText("Restablecer").assertIsNotEnabled().performClick()

        assertEquals(0, resets)
    }

    @Test
    fun reset_is_enabled_with_selected_tags_and_reports() {
        var resets = 0
        show(state(selected = listOf("grafos")), SearchActions(onResetFilters = { resets++ }))

        composeRule.onNodeWithText("Restablecer").assertIsEnabled().performClick()

        assertEquals(1, resets)
    }

    @Test
    fun reset_is_at_least_48dp_high() {
        show(state(selected = listOf("grafos")))

        composeRule.onNodeWithText("Restablecer").assertHeightIsAtLeast(48.dp)
    }

    // --- El botón «Mostrar N cursos» (tarea 8b) ---

    @Test
    fun the_button_shows_the_number_of_courses_of_the_draft() {
        show(state(), count = DraftCount.Known(8))

        composeRule.onNodeWithText("Mostrar 8 cursos").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun the_button_is_singular_with_one_course() {
        show(state(), count = DraftCount.Known(1))

        composeRule.onNodeWithText("Mostrar 1 curso").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun the_button_has_no_number_while_counting_and_can_be_tapped() {
        show(state(), count = DraftCount.Counting)

        composeRule.onNodeWithText("Mostrar cursos").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun the_button_has_no_number_when_the_count_is_unknown_and_can_be_tapped() {
        show(state(), count = DraftCount.Unknown)

        composeRule.onNodeWithText("Mostrar cursos").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun with_no_courses_the_button_says_none_match_and_is_disabled() {
        show(state(), count = DraftCount.Known(0))

        composeRule.onNodeWithText("Ningún curso coincide").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Mostrar cursos").assertDoesNotExist()
    }

    @Test
    fun tapping_the_disabled_button_reports_nothing() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }), DraftCount.Known(0))

        composeRule.onNodeWithText("Ningún curso coincide").performClick()
        composeRule.waitForIdle()

        assertEquals(0, applied)
        assertEquals(0, closed)
    }

    @Test
    fun the_button_with_a_number_reports_onApplyFilters() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }), DraftCount.Known(8))

        composeRule.onNodeWithText("Mostrar 8 cursos").performClick()
        waitUntil { applied == 1 }

        assertEquals(1, applied)
        assertEquals(0, closed)
    }

    // Decisión C: con 0 resultados se puede seguir cambiando el borrador y cerrar la hoja.
    @Test
    fun with_no_courses_reset_still_works() {
        var resets = 0
        show(state(selected = listOf("grafos")), SearchActions(onResetFilters = { resets++ }), DraftCount.Known(0))

        composeRule.onNodeWithText("Restablecer").assertIsEnabled().performClick()

        assertEquals(1, resets)
    }

    @Test
    fun with_no_courses_a_selected_tag_can_still_be_removed() {
        val toggled = mutableListOf<String>()
        show(state(selected = listOf("grafos")), SearchActions(onToggleTag = { toggled += it }), DraftCount.Known(0))

        composeRule.onNodeWithContentDescription("Quitar filtro grafos").performClick()

        assertEquals(listOf("grafos"), toggled)
    }

    @Test
    fun with_no_courses_the_close_button_still_reports_onCloseFilters() {
        var closed = 0
        show(state(), SearchActions(onCloseFilters = { closed++ }), DraftCount.Known(0))

        composeRule.onNodeWithContentDescription("Cerrar filtros").performClick()
        waitUntil { closed == 1 }

        assertEquals(1, closed)
    }

    // --- Cerrar: ✕, «Mostrar cursos», «atrás» y deslizar ---

    @Test
    fun nothing_is_reported_just_by_showing_the_sheet() {
        var calls = 0
        show(
            state(),
            SearchActions(
                onApplyFilters = { calls++ }, onCloseFilters = { calls++ }, onToggleTag = { calls++ },
                onResetFilters = { calls++ }, onTagTextChange = { calls++ }, onChooseSuggestion = { calls++ },
                onChoosePreferred = { calls++ }, onRetryTagSearch = { calls++ }, onOpenPreferredTags = { calls++ },
            ),
        )

        composeRule.onNodeWithText("Etiquetas").assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(0, calls)
    }

    @Test
    fun show_courses_reports_onApplyFilters_and_not_onCloseFilters() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))

        composeRule.onNodeWithText("Mostrar cursos").performClick()
        waitUntil { applied == 1 }

        assertEquals(1, applied)
        assertEquals(0, closed)
    }

    @Test
    fun the_close_button_reports_onCloseFilters_and_not_onApplyFilters() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))

        composeRule.onNodeWithContentDescription("Cerrar filtros").performClick()
        waitUntil { closed == 1 }

        assertEquals(0, applied)
        assertEquals(1, closed)
    }

    @Test
    fun the_close_button_is_at_least_48dp() {
        show(state())

        composeRule.onNodeWithContentDescription("Cerrar filtros").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun show_courses_reports_only_after_the_hide_animation_not_at_once() {
        var applied = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }))
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText("Mostrar cursos").performClick()
        assertEquals("la hoja aún se está escondiendo", 0, applied)

        composeRule.mainClock.autoAdvance = true
        waitUntil { applied == 1 }
        assertEquals(1, applied)
    }

    @Test
    fun the_close_button_also_waits_for_the_hide_animation() {
        var closed = 0
        show(state(), SearchActions(onCloseFilters = { closed++ }))
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithContentDescription("Cerrar filtros").performClick()
        assertEquals("la hoja aún se está escondiendo", 0, closed)

        composeRule.mainClock.autoAdvance = true
        waitUntil { closed == 1 }
        assertEquals(1, closed)
    }

    @Test
    fun a_second_tap_on_show_courses_while_it_hides_does_not_report_again() {
        var applied = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }))
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText("Mostrar cursos").performClick()
        composeRule.onNodeWithText("Mostrar cursos").performClick()

        composeRule.mainClock.autoAdvance = true
        waitUntil { applied >= 1 }
        composeRule.waitForIdle()
        assertEquals(1, applied)
    }

    @Test
    fun once_it_is_hiding_a_tap_on_the_other_button_is_ignored() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithContentDescription("Cerrar filtros").performClick()
        composeRule.onNodeWithText("Mostrar cursos").performClick()

        composeRule.mainClock.autoAdvance = true
        waitUntil { closed >= 1 }
        composeRule.waitForIdle()
        assertEquals(1, closed)
        assertEquals(0, applied)
    }

    @Test
    fun back_while_the_sheet_is_hiding_after_show_courses_is_ignored() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText("Mostrar cursos").performClick()
        Espresso.pressBack()

        composeRule.mainClock.autoAdvance = true
        waitUntil { applied >= 1 }
        composeRule.waitForIdle()
        assertEquals(1, applied)
        assertEquals(0, closed)
    }

    @Test
    fun back_reports_onCloseFilters() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))
        composeRule.onNodeWithText("Etiquetas").assertIsDisplayed()

        Espresso.pressBack()
        waitUntil { closed == 1 }

        assertEquals(1, closed)
        assertEquals(0, applied)
    }

    @Test
    fun swiping_the_sheet_down_reports_onCloseFilters() {
        var applied = 0
        var closed = 0
        show(state(), SearchActions(onApplyFilters = { applied++ }, onCloseFilters = { closed++ }))

        composeRule.onNodeWithText("Filtros").performTouchInput { swipeDown() }
        waitUntil { closed == 1 }

        assertEquals(1, closed)
        assertEquals(0, applied)
    }

    // --- Creador y fecha de publicación (tarea 11d-1) ---

    private fun centerY(text: String): Dp {
        val bounds = composeRule.onNodeWithText(text).getBoundsInRoot()
        return (bounds.top + bounds.bottom) / 2
    }

    @Test
    fun the_creator_and_published_titles_are_headings() {
        show(state())

        composeRule.onNodeWithText("Creador").assertIsDisplayed().assert(heading)
        composeRule.onNodeWithText("Fecha de publicación").assertIsDisplayed().assert(heading)
    }

    @Test
    fun the_sections_go_in_order_tags_then_creator_then_published() {
        show(state())

        assertTrue(centerY("Etiquetas") < centerY("Creador"))
        assertTrue(centerY("Creador") < centerY("Fecha de publicación"))
    }

    @Test
    fun the_published_choices_are_the_three_of_the_design() {
        show(state())

        listOf("Cualquiera", "Último mes", "Último año").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun the_creator_field_shows_the_author_of_the_draft() {
        show(state(author = "Ana Ruiz"))

        creatorField().assertTextEquals("Ana Ruiz")
    }

    @Test
    fun the_creator_field_shows_its_hint_without_an_author() {
        show(state(author = ""))

        composeRule.onNodeWithText("Nombre del creador").assertIsDisplayed()
    }

    @Test
    fun typing_in_the_creator_field_reports_it_to_onAuthorChange() {
        val received = mutableListOf<String>()
        show(state(), SearchActions(onAuthorChange = { received += it }))

        creatorField().performTextInput("Ana")

        assertEquals(listOf("Ana"), received)
    }

    @Test
    fun the_clear_button_of_the_creator_field_reports_an_empty_author() {
        val received = mutableListOf<String>()
        show(state(author = "Ana"), SearchActions(onAuthorChange = { received += it }))

        composeRule.onNodeWithContentDescription("Borrar creador").performClick()

        assertEquals(listOf(""), received)
    }

    @Test
    fun the_published_of_the_draft_is_the_one_selected() {
        show(state(published = PublishedWithin.LAST_YEAR))

        composeRule.onNodeWithText("Último año").assertIsSelected()
        composeRule.onNodeWithText("Último mes").assertIsNotSelected()
        composeRule.onNodeWithText("Cualquiera").assertIsNotSelected()
    }

    @Test
    fun without_a_published_choice_any_is_the_one_selected() {
        show(state())

        composeRule.onNodeWithText("Cualquiera").assertIsSelected()
        composeRule.onNodeWithText("Último mes").assertIsNotSelected()
        composeRule.onNodeWithText("Último año").assertIsNotSelected()
    }

    @Test
    fun tapping_last_month_reports_it_to_onPublishedChange() {
        val received = mutableListOf<PublishedWithin>()
        show(state(), SearchActions(onPublishedChange = { received += it }))

        composeRule.onNodeWithText("Último mes").performClick()

        assertEquals(listOf(PublishedWithin.LAST_MONTH), received)
    }

    @Test
    fun tapping_the_other_choices_reports_them_too() {
        val received = mutableListOf<PublishedWithin>()
        show(state(published = PublishedWithin.LAST_MONTH), SearchActions(onPublishedChange = { received += it }))

        composeRule.onNodeWithText("Cualquiera").performClick()
        composeRule.onNodeWithText("Último año").performClick()

        assertEquals(listOf(PublishedWithin.ANY, PublishedWithin.LAST_YEAR), received)
    }

    @Test
    fun reset_is_enabled_with_only_an_author() {
        var resets = 0
        show(state(author = "Ana"), SearchActions(onResetFilters = { resets++ }))

        composeRule.onNodeWithText("Restablecer").assertIsEnabled().performClick()

        assertEquals(1, resets)
    }

    @Test
    fun reset_is_enabled_with_only_a_published_choice() {
        var resets = 0
        show(state(published = PublishedWithin.LAST_MONTH), SearchActions(onResetFilters = { resets++ }))

        composeRule.onNodeWithText("Restablecer").assertIsEnabled().performClick()

        assertEquals(1, resets)
    }

    @Test
    fun reset_is_disabled_when_the_draft_has_no_tags_no_author_and_any_date() {
        show(state())

        composeRule.onNodeWithText("Restablecer").assertIsNotEnabled()
    }

    @Test
    fun an_author_made_of_spaces_does_not_enable_reset() {
        // El borrador guarda el creador tal como se escribe, pero en blanco no filtra (decisión B).
        show(state(author = "   "))

        composeRule.onNodeWithText("Restablecer").assertIsNotEnabled()
    }

    @Test
    fun the_new_actions_are_not_reported_just_by_showing_the_sheet() {
        var calls = 0
        show(
            state(author = "Ana", published = PublishedWithin.LAST_YEAR),
            SearchActions(onAuthorChange = { calls++ }, onPublishedChange = { calls++ }),
        )

        composeRule.onNodeWithText("Creador").assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(0, calls)
    }

    // Decisión C: con 0 resultados se puede seguir cambiando el borrador.
    @Test
    fun with_no_courses_the_creator_can_still_be_typed() {
        val authors = mutableListOf<String>()
        show(state(), SearchActions(onAuthorChange = { authors += it }), DraftCount.Known(0))

        creatorField().performTextInput("Ana")

        assertEquals(listOf("Ana"), authors)
    }

    @Test
    fun with_no_courses_the_published_choice_can_still_be_changed() {
        val published = mutableListOf<PublishedWithin>()
        show(state(), SearchActions(onPublishedChange = { published += it }), DraftCount.Known(0))

        composeRule.onNodeWithText("Último año").performClick()

        assertEquals(listOf(PublishedWithin.LAST_YEAR), published)
    }

    @Test
    fun the_three_sections_scroll_together_while_the_button_stays_in_view() {
        // Tantas etiquetas largas que la hoja no cabe: el contenido se desplaza y el botón no.
        val many = (1..60).map { "etiqueta de prueba muy larga $it" }
        show(state(), count = DraftCount.Known(8), preferredTags = many)
        composeRule.onNodeWithText("Mostrar 8 cursos").assertIsDisplayed()
        composeRule.onNodeWithText("Último año").assertIsNotDisplayed()

        composeRule.onNodeWithText("Último año").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Mostrar 8 cursos").assertIsDisplayed()
    }

    // Las secciones aceptan un `modifier` (AGENTS.md) y lo aplican a la sección entera, no solo a un elemento.
    private fun showSection(section: @Composable (Modifier) -> Unit) =
        composeRule.setContentInSpanish { GradusTheme { section(Modifier.width(200.dp).testTag("section")) } }

    @Test
    fun the_tags_section_applies_the_modifier_it_receives() {
        showSection { TagFilterSection(state(), emptyList(), SearchActions(), it) }

        composeRule.onNodeWithTag("section").assertWidthIsEqualTo(200.dp)
    }

    @Test
    fun the_creator_section_applies_the_modifier_it_receives() {
        showSection { CreatorSection(state(), SearchActions(), it) }

        composeRule.onNodeWithTag("section").assertWidthIsEqualTo(200.dp)
    }

    @Test
    fun the_published_section_applies_the_modifier_it_receives() {
        showSection { PublishedSection(state(), SearchActions(), it) }

        composeRule.onNodeWithTag("section").assertWidthIsEqualTo(200.dp)
    }
}
