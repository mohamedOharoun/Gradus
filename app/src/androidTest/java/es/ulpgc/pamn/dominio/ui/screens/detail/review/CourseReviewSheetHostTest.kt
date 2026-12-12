package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// El anfitrión de la hoja: al pasar a `Closed` (publicación correcta o sesión caducada) la hoja baja y se
// quita; no desaparece de golpe y tampoco se queda bloqueada por seguir con `sending = true`.
@RunWith(AndroidJUnit4::class)
class CourseReviewSheetHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        const val SHEET_TITLE = "Valora el curso"
    }

    private var state: CourseReviewSheetState by mutableStateOf(
        CourseReviewSheetState.Open(ReviewDraft.start(null, null, preselected = 4).withText("Muy claro")),
    )

    private fun show() = composeRule.setContentInSpanish {
        GradusTheme {
            CourseReviewSheetHost(
                courseTitle = "Teoría de grafos",
                state = state,
                actions = CourseReviewSheetActions.Empty,
            )
        }
    }

    private fun awaitSheetGone() = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodesWithText(SHEET_TITLE).fetchSemanticsNodes().isEmpty()
    }

    @Test
    fun the_sheet_is_shown_while_the_state_is_open() {
        show()

        composeRule.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
    }

    @Test
    fun the_sheet_is_removed_after_the_state_becomes_closed() {
        show()

        composeRule.runOnIdle { state = CourseReviewSheetState.Closed }

        awaitSheetGone()
    }

    // El caso de publicar: el ViewModel cierra con `sending = true` todavía en el último `Open`.
    @Test
    fun the_sheet_is_removed_when_closed_by_the_view_model_even_if_it_was_sending() {
        show()
        composeRule.runOnIdle { state = (state as CourseReviewSheetState.Open).copy(sending = true) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { state = CourseReviewSheetState.Closed }

        awaitSheetGone()
    }

    @Test
    fun the_sheet_can_be_opened_again_after_closing() {
        show()
        composeRule.runOnIdle { state = CourseReviewSheetState.Closed }
        awaitSheetGone()

        composeRule.runOnIdle { state = CourseReviewSheetState.Open(ReviewDraft.start(null, null, null)) }

        composeRule.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
    }
}
