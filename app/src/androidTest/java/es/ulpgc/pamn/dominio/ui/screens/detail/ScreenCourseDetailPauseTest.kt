package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.data.demoCourse
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// «Pausar curso» / «Reanudar curso» y el badge «Pausado» en la ficha (recordatorios.md, paso 6b): el menú de
// la cabecera, el de la barra compacta (que sale al hacer scroll) y los textos en español e inglés.
// Se ejecuta en el emulador: ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class ScreenCourseDetailPauseTest {

    @get:Rule
    val composeRule = createComposeRule()

    // Una descripción larga: sin ella el contenido cabe en pantalla y la lista no puede desplazarse lo
    // bastante para que la cabecera salga y aparezca la barra compacta.
    private val course = demoCourse.copy(description = "Una descripción muy larga del curso. ".repeat(120))

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun show(state: CourseDetailState, actions: CourseDetailActions = CourseDetailActions()) =
        composeRule.setContentInSpanish { DetailScreen(state, actions) }

    private fun showInEnglish(state: CourseDetailState, actions: CourseDetailActions = CourseDetailActions()) =
        composeRule.setContentInEnglish { DetailScreen(state, actions) }

    @Composable
    private fun DetailScreen(state: CourseDetailState, actions: CourseDetailActions) {
        GradusTheme {
            ScreenCourseDetail(
                state, actions,
                selectedTab = DetailTab.ABOUT,
                onSelectTab = {},
                opinions = CourseOpinionsState(),
                opinionsActions = CourseOpinionsActions.Empty,
                reminder = null,
                reminderActions = CourseReminderActions.Empty,
            )
        }
    }

    // Desplaza la lista hasta que la cabecera sale y aparece la barra compacta, y lo comprueba: el título está
    // una sola vez y no es el de la cabecera (que es un encabezado), y solo queda un «Más opciones».
    private fun scrollToCompactBar() {
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(2)

        composeRule.onAllNodesWithText(course.title).assertCountEquals(1)
        composeRule.onNodeWithText(course.title).assertIsDisplayed()
        composeRule.onNode(hasText(course.title) and isHeading).assertDoesNotExist()
        composeRule.onAllNodesWithContentDescription("Más opciones").assertCountEquals(1)
    }

    // ── Cabecera ──

    @Test
    fun unpaused_menu_offers_pause_and_there_is_no_badge() {
        show(CourseDetailState.Ready(course, enrolled = true, paused = false))

        composeRule.onNodeWithText("Pausado").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Más opciones").performClick()

        composeRule.onNodeWithText("Pausar curso").assertIsDisplayed()
        composeRule.onNodeWithText("Reanudar curso").assertDoesNotExist()
        composeRule.onNodeWithText("Pausado").assertDoesNotExist()
    }

    @Test
    fun paused_menu_offers_resume_and_the_badge_is_shown() {
        show(CourseDetailState.Ready(course, enrolled = true, paused = true))

        composeRule.onNodeWithText("Pausado").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Más opciones").performClick()

        composeRule.onNodeWithText("Reanudar curso").assertIsDisplayed()
        composeRule.onNodeWithText("Pausar curso").assertDoesNotExist()
    }

    @Test
    fun tapping_the_option_reports_once_closes_the_menu_and_does_not_open_the_unenroll_dialog() {
        var toggles = 0
        var openedDialog = 0
        show(
            CourseDetailState.Ready(course, enrolled = true),
            CourseDetailActions(onTogglePause = { toggles++ }, onOpenUnenrollDialog = { openedDialog++ }),
        )

        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Pausar curso").performClick()

        composeRule.onNodeWithText("Pausar curso").assertDoesNotExist()
        composeRule.onNodeWithText("Darse de baja").assertDoesNotExist()
        assertEquals(1, toggles)
        assertEquals(0, openedDialog)
    }

    @Test
    fun tapping_resume_reports_once_and_closes_the_menu() {
        var toggles = 0
        show(
            CourseDetailState.Ready(course, enrolled = true, paused = true),
            CourseDetailActions(onTogglePause = { toggles++ }),
        )

        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Reanudar curso").performClick()

        composeRule.onNodeWithText("Reanudar curso").assertDoesNotExist()
        assertEquals(1, toggles)
    }

    // ── Barra compacta (tras hacer scroll) ──

    @Test
    fun compact_bar_menu_offers_pause_and_reports_once() {
        var toggles = 0
        var openedDialog = 0
        show(
            CourseDetailState.Ready(course, enrolled = true, paused = false),
            CourseDetailActions(onTogglePause = { toggles++ }, onOpenUnenrollDialog = { openedDialog++ }),
        )
        scrollToCompactBar()

        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Reanudar curso").assertDoesNotExist()
        composeRule.onNodeWithText("Pausar curso").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Pausar curso").assertDoesNotExist()
        assertEquals(1, toggles)
        assertEquals(0, openedDialog)
    }

    @Test
    fun compact_bar_menu_offers_resume_and_reports_once() {
        var toggles = 0
        show(
            CourseDetailState.Ready(course, enrolled = true, paused = true),
            CourseDetailActions(onTogglePause = { toggles++ }),
        )
        scrollToCompactBar()

        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Pausar curso").assertDoesNotExist()
        composeRule.onNodeWithText("Reanudar curso").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Reanudar curso").assertDoesNotExist()
        assertEquals(1, toggles)
    }

    // ── Sin inscribir ──

    @Test
    fun without_enrollment_there_is_no_badge_even_if_paused_is_true() {
        show(CourseDetailState.Ready(course, enrolled = false, paused = true))

        composeRule.onNodeWithText("Pausado").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Más opciones").assertDoesNotExist()
    }

    // ── Inglés ──

    @Test
    fun in_english_it_says_resume_course_and_paused() {
        showInEnglish(CourseDetailState.Ready(course, enrolled = true, paused = true))

        composeRule.onNodeWithText("Paused").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").performClick()

        composeRule.onNodeWithText("Resume course").assertIsDisplayed()
        composeRule.onNodeWithText("Pause course").assertDoesNotExist()
    }
}
