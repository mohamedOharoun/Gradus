package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.deviceReminderDateFormat
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import kotlin.time.Instant

// «Continúa donde lo dejaste» (docs/tareas/inicio.md, paso 4c), con el curso de ejemplo del Figma
// (HomePreviewData: Estructuras de datos de Ana Ruiz, 12 de 20, siguiente «Módulo 13»).
// Se ejecuta en el emulador: ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class ContinueCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val course: HomeCourse = checkNotNull(HomePreviewData.summary.continueWith)
    private val spoken = "Estructuras de datos, Ana Ruiz, 12 de 20 conceptos dominados, Siguiente: Módulo 13"

    private fun showInSpanish(onContinue: () -> Unit = {}) =
        composeRule.setContentInSpanish { GradusTheme { ContinueSection(course, onContinue) } }

    @Test
    fun the_section_title_is_a_heading() {
        showInSpanish()
        composeRule.onNodeWithText("Continúa donde lo dejaste").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun the_card_shows_the_course_the_progress_and_what_comes_next() {
        showInSpanish()
        composeRule.onNodeWithText("Estructuras de datos", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ana Ruiz", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("12 de 20 conceptos dominados", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Siguiente: Módulo 13", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Continuar", useUnmergedTree = true).assertIsDisplayed()
    }

    // Toda la tarjeta es un solo botón: no hay otro «Continuar» aparte que tocar.
    @Test
    fun the_whole_card_is_one_button() {
        showInSpanish()
        composeRule.onAllNodes(hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun talkback_reads_the_card_with_the_continue_action() {
        showInSpanish()
        composeRule.onNodeWithContentDescription(spoken)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher("su acción se llama «Continuar»") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Continuar" })
    }

    @Test
    fun tapping_the_card_continues() {
        var continued = 0
        showInSpanish(onContinue = { continued++ })

        composeRule.onNodeWithContentDescription(spoken).performClick()

        assertEquals(1, continued)
    }

    // Un curso sin autor (de ejemplo): no se queda un hueco en lo que lee TalkBack.
    @Test
    fun without_an_author_talkback_skips_it() {
        val withoutAuthor = course.copy(course = course.course.copy(publication = null))
        composeRule.setContentInSpanish { GradusTheme { ContinueCard(withoutAuthor, onContinue = {}) } }

        composeRule.onNodeWithContentDescription("Estructuras de datos, 12 de 20 conceptos dominados, Siguiente: Módulo 13").assertExists()
    }

    @Test
    fun the_card_in_english() {
        composeRule.setContentInEnglish { GradusTheme { ContinueSection(course, onContinue = {}) } }

        composeRule.onNodeWithText("Pick up where you left off").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Módulo 13", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Estructuras de datos, Ana Ruiz, 12 of 20 concepts mastered, Next: Módulo 13").assertExists()
    }

    // ── Recordatorio en la tarjeta (mejoras-recordatorios.md, paso 2) ──

    private val reminderNow = Instant.parse("2026-12-15T10:00:00Z")
    private val utc = ZoneId.of("UTC")

    @Test
    fun with_next_reminder_today_shows_label_and_talkback_without_symbols() {
        val reminder = ContinueReminder(CourseReminderStatus.Next(Instant.parse("2026-12-15T19:00:00Z")), reminderNow)
        composeRule.setContentInSpanish {
            GradusTheme {
                ContinueSection(
                    course = course,
                    onContinue = {},
                    reminder = reminder,
                    dateFormat = deviceReminderDateFormat().copy(zone = utc, is24Hour = true),
                )
            }
        }

        composeRule.onNodeWithText("Hoy · 19:00", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("$spoken, próximo recordatorio hoy a las 19:00").assertExists()
    }

    @Test
    fun with_next_reminder_tomorrow_shows_label_and_talkback() {
        val reminder = ContinueReminder(CourseReminderStatus.Next(Instant.parse("2026-12-16T19:00:00Z")), reminderNow)
        composeRule.setContentInSpanish {
            GradusTheme {
                ContinueSection(
                    course = course,
                    onContinue = {},
                    reminder = reminder,
                    dateFormat = deviceReminderDateFormat().copy(zone = utc, is24Hour = true),
                )
            }
        }

        composeRule.onNodeWithText("Mañana · 19:00", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("$spoken, próximo recordatorio mañana a las 19:00").assertExists()
    }

    @Test
    fun with_due_reminder_shows_due_label_and_talkback() {
        val reminder = ContinueReminder(CourseReminderStatus.Due, reminderNow)
        composeRule.setContentInSpanish {
            GradusTheme { ContinueSection(course, onContinue = {}, reminder = reminder) }
        }

        composeRule.onNodeWithText("Toca hoy", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("$spoken, toca repasar hoy").assertExists()
    }

    @Test
    fun without_reminder_no_reminder_label_appears() {
        showInSpanish()

        composeRule.onNodeWithText("Toca hoy", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Hoy", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(spoken).assertExists()
    }

    @Test
    fun with_off_or_muted_reminder_no_reminder_label_appears() {
        val muted = ContinueReminder(CourseReminderStatus.Muted, reminderNow)
        composeRule.setContentInSpanish {
            GradusTheme { ContinueCard(course, onContinue = {}, reminder = muted) }
        }

        composeRule.onNodeWithText("Toca hoy", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(spoken).assertExists()
    }

    @Test
    fun the_card_with_next_reminder_in_english() {
        val reminder = ContinueReminder(CourseReminderStatus.Next(Instant.parse("2026-12-16T19:00:00Z")), reminderNow)
        composeRule.setContentInEnglish {
            GradusTheme {
                ContinueSection(
                    course = course,
                    onContinue = {},
                    reminder = reminder,
                    dateFormat = deviceReminderDateFormat().copy(zone = utc, is24Hour = false),
                )
            }
        }

        composeRule.onNodeWithText("Tomorrow · 7:00 PM", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Estructuras de datos, Ana Ruiz, 12 of 20 concepts mastered, Next: Módulo 13, next reminder tomorrow at 7:00 PM",
        ).assertExists()
    }

    @Test
    fun the_card_with_due_reminder_in_english() {
        val reminder = ContinueReminder(CourseReminderStatus.Due, reminderNow)
        composeRule.setContentInEnglish {
            GradusTheme { ContinueSection(course, onContinue = {}, reminder = reminder) }
        }

        composeRule.onNodeWithText("Due today", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Estructuras de datos, Ana Ruiz, 12 of 20 concepts mastered, Next: Módulo 13, due for review today",
        ).assertExists()
    }

    @Test
    fun with_large_font_and_long_date_both_progress_and_reminder_stay_visible() {
        val reminder = ContinueReminder(CourseReminderStatus.Next(Instant.parse("2027-09-28T19:00:00Z")), reminderNow)
        composeRule.setContentInEnglish {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                GradusTheme {
                    ContinueSection(
                        course = course,
                        onContinue = {},
                        reminder = reminder,
                        dateFormat = deviceReminderDateFormat().copy(zone = utc, is24Hour = false),
                    )
                }
            }
        }

        composeRule.onNodeWithText("12 of 20 concepts mastered", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("September 28, 2027 · 7:00 PM", useUnmergedTree = true).assertIsDisplayed()
    }
}
