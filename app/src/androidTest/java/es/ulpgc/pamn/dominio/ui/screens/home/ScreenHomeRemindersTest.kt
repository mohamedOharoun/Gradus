package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.home.HomeSummary
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.time.Instant

// «Recordatorios de hoy» y «Cursos pausados» en Inicio (docs/tareas/recordatorios.md, paso 7a), con los cursos
// de ejemplo de HomePreviewData. Se ejecuta en el emulador (adb shell am instrument; no connectedDebugAndroidTest).
@RunWith(AndroidJUnit4::class)
class ScreenHomeRemindersTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 10, 28)
    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private val kotlinRow = "Kotlin desde cero, Equipo PAMN, 7 de 20 conceptos dominados"
    private val redesRow = "Redes de computadores, Marta Gil, 2 de 18 conceptos dominados"

    private fun ready(
        summary: HomeSummary,
        due: List<HomeCourse> = emptyList(),
        continueReminder: ContinueReminder? = null,
    ) = HomeScreenState.Ready(
        HomeUiState("Ana", "AR", summary, dueCourses = due, continueReminder = continueReminder),
    )

    // Álgebra y Kotlin vencen y no salen en el resto de Inicio: cada uno solo está en «Recordatorios de hoy».
    private val onlyInReminders = ready(
        HomePreviewData.summary.let { summary ->
            val due = HomePreviewData.dueCourses.map { it.course.id }
            summary.copy(courses = summary.courses.filter { it.course.id !in due })
        },
        HomePreviewData.dueCourses,
    )

    // Estructuras (Continúa), Álgebra (vence y está en «Tus cursos») y Redes (pausado).
    private val everything = ready(HomePreviewData.compactSummary, HomePreviewData.compactDueCourses)

    private fun showInSpanish(state: HomeScreenState, actions: HomeActions = HomeActions()) =
        composeRule.setContentInSpanish { GradusTheme { ScreenHome(state, day, actions) } }

    // ── Recordatorios de hoy ──

    @Test
    fun reminders_show_the_title_the_count_and_a_row_per_course() {
        showInSpanish(onlyInReminders)

        composeRule.onNodeWithText("Recordatorios de hoy").assertIsDisplayed()
        composeRule.onNodeWithText("Te toca repasar 2 cursos.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(kotlinRow).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Álgebra lineal", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun a_single_due_course_uses_the_singular() {
        showInSpanish(ready(HomePreviewData.summary, HomePreviewData.dueCourses.take(1)))

        composeRule.onNodeWithText("Te toca repasar 1 curso.").assertIsDisplayed()
    }

    @Test
    fun tapping_a_reminder_opens_the_course_path() {
        var opened: String? = null
        var openedPaused: String? = null
        showInSpanish(onlyInReminders, HomeActions(onOpenCourse = { opened = it }, onOpenPausedCourse = { openedPaused = it }))

        composeRule.onNodeWithContentDescription(kotlinRow).performScrollTo().performClick()

        assertEquals("kotlin", opened)
        assertNull(openedPaused)
    }

    // Un curso vencido sale en «Recordatorios de hoy» y, además, en «Tus cursos»: dos filas del mismo curso.
    @Test
    fun a_due_course_is_also_in_your_courses() {
        showInSpanish(ready(HomePreviewData.summary, HomePreviewData.dueCourses.take(1)))

        composeRule.onAllNodesWithContentDescription("Álgebra lineal", substring = true).assertCountEquals(2)
        composeRule.onNodeWithText("Tus cursos").performScrollTo().assertIsDisplayed()
    }

    // ── Cursos pausados ──

    @Test
    fun paused_courses_show_the_title_and_a_row_of_at_least_48dp() {
        showInSpanish(everything)

        composeRule.onNodeWithText("Cursos pausados").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription(redesRow).performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun tapping_a_paused_course_opens_its_page_and_not_its_path() {
        var opened: String? = null
        var openedPaused: String? = null
        showInSpanish(everything, HomeActions(onOpenCourse = { opened = it }, onOpenPausedCourse = { openedPaused = it }))

        composeRule.onNodeWithContentDescription(redesRow).performScrollTo().performClick()

        assertEquals("redes", openedPaused)
        assertNull(opened)
    }

    // Todos pausados: no es «sin cursos» ni hay «Continúa» o «Tus cursos»; solo los pausados.
    @Test
    fun with_only_paused_courses_there_is_no_empty_notice() {
        showInSpanish(ready(HomePreviewData.allPausedSummary))

        composeRule.onNodeWithText("Cursos pausados").assertIsDisplayed()
        composeRule.onNodeWithText("Todavía no estás en ningún curso").assertDoesNotExist()
        composeRule.onNodeWithText("Continúa donde lo dejaste").assertDoesNotExist()
        composeRule.onNodeWithText("Tus cursos").assertDoesNotExist()
        composeRule.onNodeWithText("Recordatorios de hoy").assertDoesNotExist()
    }

    // ── Sin recordatorios ni pausados ──

    @Test
    fun without_reminders_or_paused_courses_neither_title_appears() {
        showInSpanish(ready(HomePreviewData.summary))

        composeRule.onNodeWithText("Recordatorios de hoy").assertDoesNotExist()
        composeRule.onNodeWithText("Cursos pausados").assertDoesNotExist()
    }

    // ── Orden, encabezados e inglés ──

    @Test
    fun the_sections_come_in_order() {
        showInSpanish(everything)

        fun top(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        val tops = listOf("Recordatorios de hoy", "Continúa donde lo dejaste", "Tus cursos", "Cursos pausados").map(::top)

        assertTrue("Las secciones no están en orden: $tops", tops.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun the_new_titles_are_headings() {
        showInSpanish(everything)

        composeRule.onNodeWithText("Recordatorios de hoy").assert(isHeading)
        composeRule.onNodeWithText("Cursos pausados").performScrollTo().assert(isHeading)
    }

    @Test
    fun the_new_sections_in_english() {
        composeRule.setContentInEnglish { GradusTheme { ScreenHome(everything, day, HomeActions()) } }

        composeRule.onNodeWithText("Today's reminders").assertIsDisplayed()
        composeRule.onNodeWithText("You have 1 course to review.").assertIsDisplayed()
        composeRule.onNodeWithText("Paused courses").performScrollTo().assertIsDisplayed()
    }

    // ── Recordatorio en «Continúa donde lo dejaste» (mejoras-recordatorios.md, paso 2) ──

    @Test
    fun continue_card_shows_its_reminder_when_present_in_home() {
        val state = ready(
            summary = HomePreviewData.summary,
            continueReminder = ContinueReminder(CourseReminderStatus.Due, Instant.parse("2026-10-28T10:00:00Z")),
        )
        showInSpanish(state)

        composeRule.onNodeWithText("Toca hoy", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Estructuras de datos, Ana Ruiz, 12 de 20 conceptos dominados, Siguiente: Módulo 13, toca repasar hoy",
        ).assertExists()
    }

    @Test
    fun continue_card_hides_reminder_when_absent_in_home() {
        showInSpanish(ready(HomePreviewData.summary))

        composeRule.onNodeWithText("Toca hoy", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun continue_card_reminder_in_english_on_home() {
        val state = ready(
            summary = HomePreviewData.summary,
            continueReminder = ContinueReminder(CourseReminderStatus.Due, Instant.parse("2026-10-28T10:00:00Z")),
        )
        composeRule.setContentInEnglish { GradusTheme { ScreenHome(state, day, HomeActions()) } }

        composeRule.onNodeWithText("Due today", useUnmergedTree = true).assertIsDisplayed()
    }
}
