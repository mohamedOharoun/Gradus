package es.ulpgc.pamn.dominio.ui.screens.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.testing.InSpanish
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Elegir la hora preferida (recordatorios.md, paso 5). Se ejecuta en el emulador:
// ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class ReminderTimeDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val saved = mutableListOf<ReminderTime>()
    private var dismissed = 0

    private fun show(initial: ReminderTime = ReminderTime(19, 30)) = composeRule.setContentInSpanish {
        GradusTheme { ReminderTimeDialog(initial, is24Hour = true, onSave = { saved += it }, onDismiss = { dismissed++ }) }
    }

    private fun switchToKeyboard() = composeRule.onNodeWithText("Escribir la hora").performClick()

    // En modo teclado, el primer campo es la hora y el segundo los minutos.
    private fun field(index: Int) = composeRule.onAllNodes(hasSetTextAction())[index]

    @Test
    fun it_opens_on_the_clock_with_the_title_the_note_and_the_mode_button() {
        show()

        composeRule.onNodeWithText("Hora preferida").assertIsDisplayed()
        composeRule.onNodeWithText("Te avisaremos hacia esta hora", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Escribir la hora").assertIsDisplayed()
    }

    @Test
    fun save_returns_the_time_shown() {
        show(ReminderTime(19, 30))
        composeRule.onNodeWithText("Guardar").performClick()
        assertEquals(listOf(ReminderTime(19, 30)), saved)
    }

    @Test
    fun save_returns_the_time_typed() {
        show()
        switchToKeyboard()
        field(0).performTextReplacement("8")
        field(1).performTextReplacement("15")

        composeRule.onNodeWithText("Guardar").performClick()

        assertEquals(listOf(ReminderTime(8, 15)), saved)
    }

    @Test
    fun cancel_closes_without_saving() {
        show()
        composeRule.onNodeWithText("Cancelar").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, dismissed)
        assertEquals(emptyList<ReminderTime>(), saved)
    }

    // Cambiar a teclado (y volver) no pierde la hora que se estaba eligiendo.
    @Test
    fun switching_to_the_keyboard_keeps_the_time() {
        show(ReminderTime(7, 45))
        switchToKeyboard()
        composeRule.onNodeWithText("Guardar").performClick()
        assertEquals(listOf(ReminderTime(7, 45)), saved)
    }

    @Test
    fun switching_back_to_the_clock_keeps_the_time() {
        show(ReminderTime(7, 45))
        switchToKeyboard()
        field(0).performTextReplacement("8")
        field(1).performTextReplacement("15")
        composeRule.onNodeWithText("Elegir en el reloj").performClick()
        composeRule.onNodeWithText("Guardar").performClick()
        assertEquals(listOf(ReminderTime(8, 15)), saved)
    }

    // Girar el móvil: el modo (teclado) y la hora a medio elegir sobreviven.
    @Test
    fun rotating_keeps_the_keyboard_mode_and_the_time_being_typed() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            InSpanish {
                GradusTheme { ReminderTimeDialog(ReminderTime(19, 30), is24Hour = true, onSave = { saved += it }, onDismiss = {}) }
            }
        }
        switchToKeyboard()
        field(0).performTextReplacement("8")
        field(1).performTextReplacement("15")

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Elegir en el reloj").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar").performClick()
        assertEquals(listOf(ReminderTime(8, 15)), saved)
    }

    // Con el reloj de 12 h, escribir solo la hora respeta AM/PM: 19:30 sigue siendo por la tarde.
    @Test
    fun with_a_12_hour_clock_typing_the_hour_keeps_pm() {
        composeRule.setContentInSpanish {
            GradusTheme { ReminderTimeDialog(ReminderTime(19, 30), is24Hour = false, onSave = { saved += it }, onDismiss = {}) }
        }
        switchToKeyboard()
        field(0).performTextReplacement("8")

        composeRule.onNodeWithText("Guardar").performClick()

        assertEquals(listOf(ReminderTime(20, 30)), saved)
    }

    @Test
    fun the_mode_button_says_what_it_will_do_and_is_at_least_48dp_high() {
        show()
        composeRule.onNodeWithText("Escribir la hora").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Elegir en el reloj").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
        composeRule.onAllNodesWithText("Escribir la hora").assertCountEquals(0)
    }

    @Test
    fun save_and_cancel_are_at_least_48dp_high() {
        show()
        composeRule.onNodeWithText("Guardar").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Cancelar").assertHeightIsAtLeast(48.dp)
    }

    // ── Una hora mal escrita no puede llegar a ReminderTime (que lanzaría una excepción) ──

    // En la 1.4.0, TimeInput ignora los valores fuera de rango.
    @Test
    fun typing_99_as_the_hour_and_saving_does_not_fail_and_returns_a_valid_time() {
        show(ReminderTime(19, 30))
        switchToKeyboard()
        field(0).performTextReplacement("99")

        composeRule.onNodeWithText("Guardar").performClick()

        assertEquals(1, saved.size)
        assertTrue(saved.single().hour in 0..23)
        assertTrue(saved.single().minute in 0..59)
    }

    // Un campo vacío cuenta como 0.
    @Test
    fun clearing_the_minutes_and_saving_returns_minutes_at_0() {
        show(ReminderTime(19, 30))
        switchToKeyboard()
        field(1).performTextReplacement("")

        composeRule.onNodeWithText("Guardar").performClick()

        assertEquals(listOf(ReminderTime(19, 0)), saved)
    }

    @Test
    fun in_english_it_is_translated() {
        composeRule.setContentInEnglish {
            GradusTheme { ReminderTimeDialog(ReminderTime(19, 0), is24Hour = true, onSave = {}, onDismiss = {}) }
        }
        composeRule.onNodeWithText("Preferred time").assertIsDisplayed()
        composeRule.onNodeWithText("Type the time").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Pick on the clock").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
    }
}
