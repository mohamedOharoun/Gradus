package es.ulpgc.pamn.dominio.ui.screens.mycourses

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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
import androidx.test.platform.app.InstrumentationRegistry
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Tests instrumentados de la pantalla «Guía para crear cursos con IA» (ES/EN, headings,
// fusión semántica de pasos, copiado del prompt al portapapeles y zona táctil ≥ 48 dp).
@RunWith(AndroidJUnit4::class)
class ScreenCourseGuideTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val liveRegionPolite = SemanticsMatcher.expectValue(
        SemanticsProperties.LiveRegion,
        LiveRegionMode.Polite,
    )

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

        composeRule.onNodeWithText("Prompt para la IA")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(isHeading())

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
    fun copy_prompt_button_in_spanish_copies_full_prompt_and_announces_copied() {
        val fakeClipboard = FakeClipboard()
        composeRule.setContentInSpanish {
            CompositionLocalProvider(LocalClipboard provides fakeClipboard) {
                GradusTheme {
                    ScreenCourseGuide(onBack = {})
                }
            }
        }

        composeRule.onNodeWithText("Copiar prompt")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithText("Prompt copiado")
            .assertIsDisplayed()
            .assert(liveRegionPolite)

        val expected = expectedPromptForLocale("es-ES")
        val copied = fakeClipboard.copiedText.orEmpty()
        assertEquals(expected, copied)
        assertFalse(copied.contains("%1\$s"))
        assertTrue(copied.contains("[TEMA]"))
        assertTrue(copied.contains("\"formatVersion\": 1"))
        assertTrue(copied.contains("\"type\": \"matching\""))
        assertTrue(copied.contains("\"type\": \"photo\""))
    }

    @Test
    fun guide_shows_headings_merged_steps_rules_and_copies_prompt_in_english() {
        val fakeClipboard = FakeClipboard()
        composeRule.setContentInEnglish {
            CompositionLocalProvider(LocalClipboard provides fakeClipboard) {
                GradusTheme {
                    ScreenCourseGuide(onBack = {})
                }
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

        composeRule.onNodeWithText("AI prompt")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("Copy prompt")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithText("Prompt copied")
            .assertIsDisplayed()
            .assert(liveRegionPolite)

        val expected = expectedPromptForLocale("en-US")
        val copied = fakeClipboard.copiedText.orEmpty()
        assertEquals(expected, copied)
        assertFalse(copied.contains("%1\$s"))
        assertTrue(copied.contains("[TOPIC]"))
        assertTrue(copied.contains("\"formatVersion\": 1"))
        assertTrue(copied.contains("\"type\": \"multipleChoice\""))

        composeRule.onNodeWithText("Key v1 format rules")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(isHeading())

        composeRule.onNodeWithText("Every exercise requires explanation.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun expectedPromptForLocale(languageTag: String): String {
        val context = localizedContext(languageTag)
        return context.getString(
            R.string.course_guide_prompt,
            context.getString(R.string.course_guide_prompt_example),
        )
    }

    private fun localizedContext(languageTag: String): Context {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(languageTag))
        }
        return base.createConfigurationContext(configuration)
    }
}

private class FakeClipboard : Clipboard {
    private var lastEntry: ClipEntry? = null

    val copiedText: String?
        get() = lastEntry?.clipData?.getItemAt(0)?.text?.toString()

    override suspend fun getClipEntry(): ClipEntry? = lastEntry

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        lastEntry = clipEntry
    }

    override val nativeClipboard: NativeClipboard
        get() = error("FakeClipboard does not expose nativeClipboard")
}
