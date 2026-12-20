package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Bloque «Completado» de la ficha (mejoras-recordatorios.md, paso 4a): cuando todos los módulos están
// dominados sustituye la barra de progreso y «100 %», mantiene «Ir al curso» y se lee en una frase.
@RunWith(AndroidJUnit4::class)
class CourseDetailCompletedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val course = Course(
        id = "g",
        title = "Introducción a los grafos",
        modules = listOf(
            Module("repr", "Representar un grafo"),
            Module("bfs", "Recorrido en anchura (BFS)", requires = listOf("repr")),
        ),
        description = "Cómo se guarda un grafo en memoria y cómo se recorre en anchura.",
        tags = listOf("grafos"),
        publication = Publication(Author("u1", "Ana Ruiz"), version = 2, publishedAt = "2026-11-18T08:35:00Z"),
    )

    private val isProgressBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun showInSpanish(state: CourseDetailState.Ready) =
        composeRule.setContentInSpanish { DetailScreen(state) }

    private fun showInEnglish(state: CourseDetailState.Ready) =
        composeRule.setContentInEnglish { DetailScreen(state) }

    @Composable
    private fun DetailScreen(state: CourseDetailState.Ready) {
        GradusTheme {
            ScreenCourseDetail(
                state = state,
                actions = CourseDetailActions(),
                selectedTab = DetailTab.ABOUT,
                onSelectTab = {},
                opinions = CourseOpinionsState(),
                opinionsActions = CourseOpinionsActions.Empty,
                reminder = null,
                reminderActions = CourseReminderActions.Empty,
            )
        }
    }

    @Test
    fun completed_course_shows_badge_hides_progress_bar_and_keeps_go_to_course() {
        showInSpanish(CourseDetailState.Ready(course, mastered = setOf("repr", "bfs"), enrolled = true))

        val spoken = "Completado. 2 de 2 módulos dominados"
        composeRule.onNodeWithText("Completado").assertIsDisplayed()
        composeRule.onNodeWithText("2 de 2 módulos dominados").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(spoken)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spoken)))
        composeRule.onNodeWithText("Tu progreso").assertDoesNotExist()
        composeRule.onNodeWithText("100 %").assertDoesNotExist()
        composeRule.onNode(isProgressBar).assertDoesNotExist()
        composeRule.onNodeWithText("Ir al curso").assertIsDisplayed()
    }

    @Test
    fun partial_course_keeps_the_progress_bar_and_hides_completed() {
        showInSpanish(CourseDetailState.Ready(course, mastered = setOf("repr"), enrolled = true))

        composeRule.onNodeWithText("Tu progreso").assertIsDisplayed()
        composeRule.onNodeWithText("50 %").assertIsDisplayed()
        composeRule.onNode(isProgressBar).assertIsDisplayed()
        composeRule.onNodeWithText("1 de 2 módulos dominados").assertIsDisplayed()
        composeRule.onNodeWithText("Completado").assertDoesNotExist()
    }

    @Test
    fun empty_course_with_zero_modules_is_not_shown_as_completed() {
        val emptyCourse = course.copy(modules = emptyList())
        showInSpanish(CourseDetailState.Ready(emptyCourse, mastered = emptySet(), enrolled = true))

        composeRule.onNodeWithText("Tu progreso").assertIsDisplayed()
        composeRule.onNodeWithText("0 %").assertIsDisplayed()
        composeRule.onNodeWithText("Completado").assertDoesNotExist()
    }

    @Test
    fun completed_course_in_english_shows_completed_keeps_go_to_course_and_merges_talkback() {
        showInEnglish(CourseDetailState.Ready(course, mastered = setOf("repr", "bfs"), enrolled = true))

        val spoken = "Completed. 2 of 2 modules mastered"
        composeRule.onNodeWithText("Completed").assertIsDisplayed()
        composeRule.onNodeWithText("2 of 2 modules mastered").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(spoken)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spoken)))
        composeRule.onNodeWithText("Your progress").assertDoesNotExist()
        composeRule.onNodeWithText("100%").assertDoesNotExist()
        composeRule.onNode(isProgressBar).assertDoesNotExist()
        composeRule.onNodeWithText("Go to course").assertIsDisplayed()
    }
}
