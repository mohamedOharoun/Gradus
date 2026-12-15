package es.ulpgc.pamn.dominio.ui.screens.settings

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

// La sección «Recordatorios» de Ajustes (recordatorios.md, paso 5). Se ejecuta en el emulador:
// ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class RemindersSectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = SettingsScreenState(
        name = "Ana Ruiz", email = "ana@ejemplo.com", darkMode = false,
        reminderAlgorithm = ReminderAlgorithm.FSRS, reminderTime = ReminderTime(19, 0),
    )
    private var algorithmTouches = 0
    private var timeTouches = 0
    private val actions = SettingsActions(
        onDarkModeChange = {}, onLogOut = {},
        onChooseReminderAlgorithm = { algorithmTouches++ }, onChooseReminderTime = { timeTouches++ },
    )

    private fun showInSpanish() = composeRule.setContentInSpanish {
        GradusTheme { RemindersSection(state, actions, is24Hour = true, locale = Locale.forLanguageTag("es-ES")) }
    }

    private fun row(text: String) = composeRule.onNode(hasClickAction() and hasText(text))

    @Test
    fun it_shows_the_section_with_the_current_algorithm_and_time_in_spanish() {
        showInSpanish()

        composeRule.onNode(isHeading() and hasText("RECORDATORIOS")).assertIsDisplayed()
        row("Algoritmo de repaso").assert(hasText("FSRS"))
        row("Hora preferida").assert(hasText("19:00"))
    }

    @Test
    fun it_shows_the_section_with_the_current_algorithm_and_time_in_english() {
        composeRule.setContentInEnglish {
            GradusTheme { RemindersSection(state.copy(reminderAlgorithm = ReminderAlgorithm.LEITNER), actions, is24Hour = true, locale = Locale.US) }
        }

        composeRule.onNode(isHeading() and hasText("REMINDERS")).assertIsDisplayed()
        row("Review algorithm").assert(hasText("Leitner"))
        row("Preferred time").assert(hasText("19:00"))
    }

    // Con el reloj de 12 h la fila lo escribe como el móvil.
    @Test
    fun with_a_12_hour_clock_the_row_shows_am_or_pm() {
        composeRule.setContentInEnglish {
            GradusTheme { RemindersSection(state, actions, is24Hour = false, locale = Locale.US) }
        }

        row("Preferred time").assert(hasText("PM", substring = true))
    }

    @Test
    fun touching_the_algorithm_row_asks_to_choose_the_algorithm() {
        showInSpanish()

        row("Algoritmo de repaso").performClick()

        assertEquals(1, algorithmTouches)
        assertEquals(0, timeTouches)
    }

    @Test
    fun touching_the_time_row_asks_to_choose_the_time() {
        showInSpanish()

        row("Hora preferida").performClick()

        assertEquals(1, timeTouches)
        assertEquals(0, algorithmTouches)
    }

    @Test
    fun the_rows_are_at_least_48dp_high() {
        showInSpanish()

        row("Algoritmo de repaso").assertHeightIsAtLeast(48.dp)
        row("Hora preferida").assertHeightIsAtLeast(48.dp)
    }
}
