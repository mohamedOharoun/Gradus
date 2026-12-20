package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Tests instrumentados de la pantalla «Guía para crear cursos con IA» (ES/EN, headings,
// fusión semántica de pasos y zona táctil del botón atrás).
@RunWith(AndroidJUnit4::class)
class ScreenCourseGuideTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun guide_shows_headings_merged_steps_and_rules_in_spanish() {
        composeRule.setContentInSpanish {
            GradusTheme {
                ScreenCourseGuide(onBack = {})
            }
        }

        composeRule.onNodeWithText("Guía para crear cursos con IA")
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("Cómo funciona")
            .assertIsDisplayed()
            .assert(isHeading())

        // Cada paso fusiona número y texto en un solo nodo para que TalkBack no los lea aparte.
        composeRule.onNode(
            hasText("1.") and hasText("Pide el curso a tu asistente de IA", substring = true),
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("4.") and hasText("publícalo para que aparezca en el catálogo.", substring = true),
        ).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Reglas clave del formato v1")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("Fichero JSON UTF-8 de hasta 2 MiB", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Todo ejercicio necesita explanation.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun back_button_has_accessible_touch_target_and_triggers_on_back() {
        var backClicks = 0
        composeRule.setContentInSpanish {
            GradusTheme {
                ScreenCourseGuide(onBack = { backClicks++ })
            }
        }

        composeRule.onNodeWithContentDescription("Volver")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, backClicks)
    }

    @Test
    fun guide_shows_headings_merged_steps_and_rules_in_english() {
        composeRule.setContentInEnglish {
            GradusTheme {
                ScreenCourseGuide(onBack = {})
            }
        }

        composeRule.onNodeWithContentDescription("Back")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithText("Guide to create courses with AI")
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("How it works")
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNode(
            hasText("1.") and hasText("Ask your AI assistant for the course", substring = true),
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Key v1 format rules")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("Every exercise requires explanation.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
