package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.util.Locale
import kotlin.time.Instant

// Enlace «Lo calcula tu método de repaso · Cambiar en Ajustes ›» de CourseReminderCard (paso 4b):
// visibilidad según estado, zona táctil ≥ 48 dp, acción onOpenSettingsTab, TalkBack, ES/EN y 2×.
@RunWith(AndroidJUnit4::class)
class CourseReminderSettingsLinkTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.parse("2026-12-15T10:00:00Z")
    private val tomorrow = Instant.parse("2026-12-16T18:00:00Z")
    private val yesterday = Instant.parse("2026-12-14T18:00:00Z")
    private val madrid = ZoneId.of("Europe/Madrid")
    private val spanish = ReminderDateFormat(
        madrid, true, Locale.forLanguageTag("es-ES"), "EEEE, d 'de' MMMM", "d 'de' MMMM 'de' yyyy",
    )
    private val english = ReminderDateFormat(
        madrid, false, Locale.forLanguageTag("en-US"), "EEEE, MMMM d", "MMMM d, yyyy",
    )

    private val next = CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now)
    private val due = CourseReminderState(enabled = true, nextDueAt = yesterday, now = now)
    private val off = CourseReminderState(enabled = false, nextDueAt = null, now = now)

    private val spanishDescription = "Lo calcula tu método de repaso. Cambiar en Ajustes"
    private val englishDescription = "Set by your review method. Change in Settings"

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun showInSpanish(
        state: CourseReminderState,
        paused: Boolean = false,
        actions: CourseReminderActions = CourseReminderActions.Empty,
    ) = composeRule.setContentInSpanish {
        GradusTheme { CourseReminderCard(state, paused, actions, format = spanish) }
    }

    private fun showInEnglish(
        state: CourseReminderState,
        paused: Boolean = false,
        actions: CourseReminderActions = CourseReminderActions.Empty,
        fontScale: Float = 1f,
    ) = composeRule.setContentInEnglish {
        val current = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = fontScale)) {
            GradusTheme { CourseReminderCard(state, paused, actions, format = english) }
        }
    }

    @Test
    fun next_shows_settings_link_with_48dp_target_talkback_and_click_action() {
        var settingsTabClicks = 0
        var systemSettingsClicks = 0
        showInSpanish(
            next,
            actions = CourseReminderActions.Empty.copy(
                onOpenSettings = { systemSettingsClicks++ },
                onOpenSettingsTab = { settingsTabClicks++ },
            ),
        )

        val link = composeRule.onNodeWithContentDescription(spanishDescription)
        link.assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasRole(Role.Button))
            .assert(hasClickAction())
            .assert(hasText("Cambiar en Ajustes ›", substring = true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spanishDescription)))
            .performClick()

        assertEquals(1, settingsTabClicks)
        assertEquals(0, systemSettingsClicks)
    }

    @Test
    fun due_shows_settings_link_and_triggers_onOpenSettingsTab() {
        var clicks = 0
        showInSpanish(due, actions = CourseReminderActions.Empty.copy(onOpenSettingsTab = { clicks++ }))

        composeRule.onNodeWithContentDescription(spanishDescription)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spanishDescription)))
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun off_does_not_show_settings_link() {
        showInSpanish(off)

        composeRule.onNodeWithContentDescription(spanishDescription).assertDoesNotExist()
        composeRule.onNode(hasText("Cambiar en Ajustes", substring = true)).assertDoesNotExist()
    }

    @Test
    fun muted_does_not_show_settings_link() {
        showInSpanish(next, paused = true)

        composeRule.onNodeWithContentDescription(spanishDescription).assertDoesNotExist()
        composeRule.onNode(hasText("Cambiar en Ajustes", substring = true)).assertDoesNotExist()
    }

    @Test
    fun in_english_shows_translated_link_and_clean_talkback_phrase() {
        var clicks = 0
        showInEnglish(next, actions = CourseReminderActions.Empty.copy(onOpenSettingsTab = { clicks++ }))

        composeRule.onNodeWithContentDescription(englishDescription)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasRole(Role.Button))
            .assert(hasText("Set by your review method · Change in Settings ›"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(englishDescription)))
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun at_2x_font_scale_in_english_the_action_stays_visible_and_clickable() {
        var clicks = 0
        showInEnglish(
            next,
            actions = CourseReminderActions.Empty.copy(onOpenSettingsTab = { clicks++ }),
            fontScale = 2f,
        )

        composeRule.onNodeWithContentDescription(englishDescription)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Change in Settings ›", substring = true))
            .performClick()

        assertEquals(1, clicks)
    }
}
