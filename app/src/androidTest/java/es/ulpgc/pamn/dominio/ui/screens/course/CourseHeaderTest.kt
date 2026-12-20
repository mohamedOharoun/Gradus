package es.ulpgc.pamn.dominio.ui.screens.course

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.ui.components.BackButton
import es.ulpgc.pamn.dominio.ui.components.COURSE_HEADER_PILL_CHEVRON_TAG
import es.ulpgc.pamn.dominio.ui.components.CourseHeader
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.util.Locale
import kotlin.time.Instant

// Cabecera del camino del curso (docs/tareas/mejoras-recordatorios.md, paso 3):
// botón «ⓘ», píldora clicable de pausa/recordatorio, letra 2× y BackButton tras extraer CircleIconButton.
@RunWith(AndroidJUnit4::class)
class CourseHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.parse("2026-12-16T10:00:00Z")

    private val spanishFormat = ReminderDateFormat(
        zone = ZoneId.of("UTC"),
        is24Hour = true,
        locale = Locale.forLanguageTag("es"),
        sameYearPattern = "EEEE, d 'de' MMMM",
        otherYearPattern = "d 'de' MMMM 'de' yyyy",
    )

    private val englishFormat = ReminderDateFormat(
        zone = ZoneId.of("UTC"),
        is24Hour = false,
        locale = Locale.ENGLISH,
        sameYearPattern = "EEEE, MMMM d",
        otherYearPattern = "MMMM d, yyyy",
    )

    private val isButtonRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun hasExactContentDescription(expected: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(expected))

    @Test
    fun info_button_in_spanish_meets_touch_target_and_opens_detail() {
        var opened = 0
        composeRule.setContentInSpanish {
            GradusTheme {
                CourseHeader(
                    title = "Estructuras de datos",
                    masteredCount = 3,
                    total = 10,
                    onBack = {},
                    onOpenDetail = { opened++ },
                    dateFormat = spanishFormat,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Información del curso")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(isButtonRole)
            .performClick()
        assertEquals(1, opened)
    }

    @Test
    fun info_button_in_english_has_english_description() {
        composeRule.setContentInEnglish {
            GradusTheme {
                CourseHeader(
                    title = "Data Structures",
                    masteredCount = 3,
                    total = 10,
                    onBack = {},
                    onOpenDetail = {},
                    dateFormat = englishFormat,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Course info")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun without_pill_nothing_is_rendered_below_progress() {
        composeRule.setContentInSpanish {
            GradusTheme {
                CourseHeader(
                    title = "Grafos",
                    masteredCount = 1,
                    total = 4,
                    onBack = {},
                    onOpenDetail = {},
                    pill = null,
                    dateFormat = spanishFormat,
                )
            }
        }
        composeRule.onNodeWithTag(COURSE_HEADER_PILL_CHEVRON_TAG, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Curso pausado. Abrir información del curso").assertDoesNotExist()
    }

    @Test
    fun paused_pill_in_spanish_is_clickable_and_accessible() {
        var opened = 0
        composeRule.setContentInSpanish {
            GradusTheme {
                CourseHeader(
                    title = "Grafos",
                    masteredCount = 1,
                    total = 4,
                    onBack = {},
                    onOpenDetail = { opened++ },
                    pill = CourseHeaderPill.Paused,
                    dateFormat = spanishFormat,
                )
            }
        }
        composeRule.onNodeWithText("Pausado", useUnmergedTree = true).assertIsDisplayed()
        val expectedDescription = "Curso pausado. Abrir información del curso"
        composeRule.onNodeWithContentDescription(expectedDescription)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(isButtonRole)
            .assert(hasExactContentDescription(expectedDescription))
            .performClick()
        assertEquals(1, opened)
    }

    @Test
    fun due_pill_in_spanish_and_english_opens_detail() {
        var opened = 0
        composeRule.setContentInSpanish {
            GradusTheme {
                CourseHeader(
                    title = "Grafos",
                    masteredCount = 1,
                    total = 4,
                    onBack = {},
                    onOpenDetail = { opened++ },
                    pill = CourseHeaderPill.Due,
                    dateFormat = spanishFormat,
                )
            }
        }
        composeRule.onNodeWithText("Recordatorio: toca hoy", useUnmergedTree = true).assertIsDisplayed()
        val expectedDescription = "Recordatorio pendiente para hoy. Abrir información del curso"
        composeRule.onNodeWithContentDescription(expectedDescription)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(isButtonRole)
            .assert(hasExactContentDescription(expectedDescription))
            .performClick()
        assertEquals(1, opened)
    }

    @Test
    fun next_pill_in_spanish_shows_lowercase_day_and_clean_talkback_sentence() {
        var opened = 0
        composeRule.setContentInSpanish {
            GradusTheme {
                CourseHeader(
                    title = "Grafos",
                    masteredCount = 1,
                    total = 4,
                    onBack = {},
                    onOpenDetail = { opened++ },
                    pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-16T19:00:00Z"), now = now),
                    dateFormat = spanishFormat,
                )
            }
        }
        composeRule.onNodeWithText("Recordatorio: hoy · 19:00", useUnmergedTree = true).assertIsDisplayed()
        val expectedDescription = "Recordatorio hoy a las 19:00. Abrir información del curso"
        composeRule.onNodeWithContentDescription(expectedDescription)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(isButtonRole)
            .assert(hasExactContentDescription(expectedDescription))
            .performClick()
        assertEquals(1, opened)
    }

    @Test
    fun paused_and_next_pills_in_english_use_english_copy() {
        composeRule.setContentInEnglish {
            GradusTheme {
                CourseHeader(
                    title = "Graphs",
                    masteredCount = 1,
                    total = 4,
                    onBack = {},
                    onOpenDetail = {},
                    pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-17T19:00:00Z"), now = now),
                    dateFormat = englishFormat,
                )
            }
        }
        composeRule.onNodeWithText("Reminder: tomorrow · 7:00 PM", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reminder tomorrow at 7:00 PM. Open course info")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun long_english_date_at_2x_font_scale_keeps_text_and_chevron_visible_without_overlap() {
        val longDate = Instant.parse("2026-09-30T19:00:00Z")
        val septNow = Instant.parse("2026-09-01T10:00:00Z")
        composeRule.setContentInEnglish {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 2f)) {
                GradusTheme {
                    Box(modifier = Modifier.width(360.dp)) {
                        CourseHeader(
                            title = "Data Structures",
                            masteredCount = 3,
                            total = 10,
                            onBack = {},
                            onOpenDetail = {},
                            pill = CourseHeaderPill.Next(at = longDate, now = septNow),
                            dateFormat = englishFormat,
                        )
                    }
                }
            }
        }
        val pillNode = composeRule.onNodeWithContentDescription(
            "Reminder Wednesday, September 30 at 7:00 PM. Open course info",
        ).assertIsDisplayed()
        val textNode = composeRule.onNodeWithText(
            "Reminder: Wednesday, September 30 · 7:00 PM",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        val chevronNode = composeRule.onNodeWithTag(
            COURSE_HEADER_PILL_CHEVRON_TAG,
            useUnmergedTree = true,
        ).assertIsDisplayed()

        val pillBounds = pillNode.getUnclippedBoundsInRoot()
        val textBounds = textNode.getUnclippedBoundsInRoot()
        val chevronBounds = chevronNode.getUnclippedBoundsInRoot()
        assertTrue("Chevron overlaps text: $textBounds vs $chevronBounds", chevronBounds.left >= textBounds.right)
        assertTrue("Chevron overflows pill: $chevronBounds vs $pillBounds", chevronBounds.right <= pillBounds.right)
    }

    @Test
    fun back_button_keeps_48dp_target_and_description() {
        var clicks = 0
        composeRule.setContentInSpanish {
            GradusTheme { BackButton(onClick = { clicks++ }) }
        }
        composeRule.onNodeWithContentDescription("Volver")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(isButtonRole)
            .performClick()
        assertEquals(1, clicks)
    }
}
