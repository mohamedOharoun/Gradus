package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.data.demoSearchState
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Comportamiento de ScreenSearch en modo invitado: botón atrás opcional y ocultación de etiquetas preferidas.
@RunWith(AndroidJUnit4::class)
class ScreenSearchGuestTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun with_onBack_the_back_button_is_shown_is_at_least_48dp_and_calls_callback_once() {
        var backs = 0
        composeRule.showSearch(demoSearchState(), onBack = { backs++ })

        composeRule.onNodeWithText("Buscar cursos").assertIsDisplayed()
        val back = composeRule.onNodeWithContentDescription("Volver")
        back.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        back.performClick()

        assertEquals(1, backs)
    }

    @Test
    fun without_onBack_the_back_button_is_not_shown() {
        composeRule.showSearch(demoSearchState())

        composeRule.onNodeWithText("Buscar cursos").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Volver").assertDoesNotExist()
    }

    @Test
    fun with_onBack_in_english_the_back_button_is_found_by_back_description() {
        var backs = 0
        composeRule.setContentInEnglish {
            GradusTheme {
                ScreenSearch(
                    text = "",
                    search = demoSearchState(),
                    filters = null,
                    actions = SearchActions(),
                    onBack = { backs++ },
                )
            }
        }

        composeRule.onNodeWithText("Search courses").assertIsDisplayed()
        val back = composeRule.onNodeWithContentDescription("Back")
        back.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        back.performClick()

        assertEquals(1, backs)
    }

    @Test
    fun with_showPreferredTags_false_the_filter_sheet_hides_preferred_tags() {
        composeRule.showSearch(
            search = demoSearchState(),
            filters = FilterSheetState.open(CourseQuery.EMPTY),
            preferredTags = listOf("algoritmos", "kotlin"),
            showPreferredTags = false,
        )

        composeRule.onNode(hasSetTextAction() and hasContentDescription("Buscar etiquetas")).assertIsDisplayed()
        composeRule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Añadir etiqueta algoritmos").assertDoesNotExist()
        composeRule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()
    }
}
