package es.ulpgc.pamn.dominio.ui.screens.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Elegir el algoritmo de repaso (recordatorios.md, paso 5). Se ejecuta en el emulador:
// ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class ReminderAlgorithmDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val chosen = mutableListOf<ReminderAlgorithm>()
    private var dismissed = 0

    private fun show(selected: ReminderAlgorithm = ReminderAlgorithm.SM2) = composeRule.setContentInSpanish {
        GradusTheme { ReminderAlgorithmDialog(selected, onChoose = { chosen += it }, onDismiss = { dismissed++ }) }
    }

    private val isRadio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun it_offers_the_three_algorithms_and_marks_the_current_one() {
        show(selected = ReminderAlgorithm.LEITNER)

        composeRule.onNodeWithText("Algoritmo de repaso").assertIsDisplayed()
        composeRule.onNodeWithText("SM-2").assert(isRadio).assertIsNotSelected()
        composeRule.onNodeWithText("Leitner").assert(isRadio).assertIsSelected()
        composeRule.onNodeWithText("FSRS").assert(isRadio).assertIsNotSelected()
    }

    @Test
    fun the_three_options_are_at_least_48dp_high() {
        show()

        listOf("SM-2", "Leitner", "FSRS").forEach { composeRule.onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun each_option_explains_how_it_works() {
        show()

        composeRule.onNodeWithText("La espera crece con cada aprobado", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Cinco cajas con esperas fijas", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Calcula cuánto recuerdas", substring = true).assertIsDisplayed()
    }

    @Test
    fun it_warns_that_already_scheduled_dates_do_not_move() {
        show()
        composeRule.onNodeWithText("las fechas ya programadas no se mueven", substring = true).assertIsDisplayed()
    }

    @Test
    fun touching_an_option_chooses_it() {
        show()
        composeRule.onNodeWithText("FSRS").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf(ReminderAlgorithm.FSRS), chosen)
    }

    @Test
    fun cancel_closes_without_choosing() {
        show()
        composeRule.onNodeWithText("Cancelar").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, dismissed)
        assertEquals(emptyList<ReminderAlgorithm>(), chosen)
    }

    @Test
    fun in_english_it_is_translated() {
        composeRule.setContentInEnglish {
            GradusTheme { ReminderAlgorithmDialog(ReminderAlgorithm.SM2, onChoose = {}, onDismiss = {}) }
        }
        composeRule.onNodeWithText("Review algorithm").assertIsDisplayed()
        composeRule.onNodeWithText("The wait grows each time you pass", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
    }
}
