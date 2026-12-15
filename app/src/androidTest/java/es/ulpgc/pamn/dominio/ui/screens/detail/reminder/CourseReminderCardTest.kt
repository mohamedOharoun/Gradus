package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailActions
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailState
import es.ulpgc.pamn.dominio.ui.screens.detail.DetailTab
import es.ulpgc.pamn.dominio.ui.screens.detail.ScreenCourseDetail
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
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

// La tarjeta «Recordarme este curso» (recordatorios.md, paso 6c): cada estado, el interruptor para TalkBack,
// los botones del aviso de permiso y cuándo sale en la ficha. Se ejecuta en el emulador:
// ./gradlew :app:connectedDebugAndroidTest
@RunWith(AndroidJUnit4::class)
class CourseReminderCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    // Martes 15 de diciembre de 2026, 11:00 en Madrid; el aviso, mañana a las 19:00.
    private val now = Instant.parse("2026-12-15T10:00:00Z")
    private val tomorrow = Instant.parse("2026-12-16T18:00:00Z")
    private val madrid = ZoneId.of("Europe/Madrid")
    private val spanish = ReminderDateFormat(madrid, true, Locale.forLanguageTag("es-ES"), "EEEE, d 'de' MMMM", "d 'de' MMMM 'de' yyyy")
    private val english = ReminderDateFormat(madrid, false, Locale.forLanguageTag("en-US"), "EEEE, MMMM d", "MMMM d, yyyy")

    private val off = CourseReminderState(enabled = false, nextDueAt = null, now = now)
    private val on = CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now)
    private val ask = on.copy(notifications = NotificationAccess.REQUESTABLE)
    private val settings = on.copy(notifications = NotificationAccess.SETTINGS_ONLY)

    private val label = "Recordarme este curso"

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun showInSpanish(
        state: CourseReminderState,
        paused: Boolean = false,
        actions: CourseReminderActions = CourseReminderActions.Empty,
    ) = composeRule.setContentInSpanish {
        GradusTheme { CourseReminderCard(state, paused, actions, format = spanish) }
    }

    // ── Cada estado, en español ──

    @Test
    fun off_shows_the_help_text_and_the_switch_off() {
        showInSpanish(off)

        composeRule.onNodeWithText("Actívalo y te avisaremos cuando toque repasar.").assertIsDisplayed()
        composeRule.onNode(hasRole(Role.Switch)).assertIsOff()
    }

    @Test
    fun on_shows_the_next_reminder() {
        showInSpanish(on)

        composeRule.onNodeWithText("Próximo recordatorio: mañana · 19:00").assertIsDisplayed()
        composeRule.onNode(hasRole(Role.Switch)).assertIsOn()
    }

    @Test
    fun on_for_another_day_shows_the_date_in_lower_case() {
        showInSpanish(on.copy(nextDueAt = Instant.parse("2026-12-22T18:00:00Z")))

        composeRule.onNodeWithText("Próximo recordatorio: martes, 22 de diciembre · 19:00").assertIsDisplayed()
    }

    @Test
    fun due_says_it_is_time_to_practice() {
        showInSpanish(on.copy(nextDueAt = Instant.parse("2026-12-14T18:00:00Z")))

        composeRule.onNodeWithText("Ya toca practicar este curso.").assertIsDisplayed()
    }

    @Test
    fun paused_is_muted_and_hides_the_permission_notice() {
        showInSpanish(ask, paused = true)

        composeRule.onNodeWithText("Silenciado mientras el curso esté pausado.").assertIsDisplayed()
        composeRule.onNodeWithText("Permitir notificaciones").assertDoesNotExist()
    }

    @Test
    fun without_permission_it_offers_to_ask_again() {
        showInSpanish(ask)

        composeRule.onNodeWithText(
            "Sin permiso no podemos enviarte el aviso. El recordatorio sigue activo: cuando toque, lo verás en Inicio.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Permitir notificaciones").assertIsDisplayed()
        composeRule.onNodeWithText("Abrir ajustes").assertDoesNotExist()
    }

    @Test
    fun denied_for_good_it_offers_the_settings() {
        showInSpanish(settings)

        composeRule.onNodeWithText(
            "Las notificaciones de Gradus están desactivadas. Actívalas en los ajustes del móvil para recibir el aviso. " +
                "Mientras tanto, lo verás en Inicio.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Abrir ajustes").assertIsDisplayed()
        composeRule.onNodeWithText("Permitir notificaciones").assertDoesNotExist()
    }

    @Test
    fun with_permission_there_is_no_notice() {
        showInSpanish(on)

        composeRule.onNodeWithText("Permitir notificaciones").assertDoesNotExist()
        composeRule.onNodeWithText("Abrir ajustes").assertDoesNotExist()
    }

    // ── En inglés ──

    @Test
    fun in_english_with_the_notice_and_a_12_hour_clock() {
        composeRule.setContentInEnglish {
            GradusTheme { CourseReminderCard(ask, paused = false, actions = CourseReminderActions.Empty, format = english) }
        }

        composeRule.onNodeWithText("Remind me about this course").assertIsDisplayed()
        composeRule.onNodeWithText("Next reminder: tomorrow · 7:00 PM").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Without permission we can't notify you. The reminder stays on: you'll see it on Home when it's time.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Allow notifications").assertIsDisplayed()
    }

    // ── El interruptor ──

    @Test
    fun the_switch_is_read_as_a_switch_with_its_label() {
        showInSpanish(on)

        composeRule.onNode(hasRole(Role.Switch)).assert(hasText(label)).assertIsOn()
    }

    @Test
    fun touching_the_switch_off_asks_to_turn_it_on() {
        val requested = mutableListOf<Boolean>()
        showInSpanish(off, actions = CourseReminderActions.Empty.copy(onToggle = { requested += it }))

        composeRule.onNode(hasRole(Role.Switch)).performClick()

        assertEquals(listOf(true), requested)
    }

    @Test
    fun touching_the_switch_on_asks_to_turn_it_off() {
        val requested = mutableListOf<Boolean>()
        showInSpanish(on, actions = CourseReminderActions.Empty.copy(onToggle = { requested += it }))

        composeRule.onNode(hasRole(Role.Switch)).performClick()

        assertEquals(listOf(false), requested)
    }

    @Test
    fun the_switch_row_is_at_least_48dp_tall() {
        showInSpanish(on)

        composeRule.onNode(hasRole(Role.Switch)).assertHeightIsAtLeast(48.dp)
    }

    // ── Los botones del aviso ──

    @Test
    fun allow_notifications_calls_its_action() {
        var clicks = 0
        showInSpanish(ask, actions = CourseReminderActions.Empty.copy(onAllowNotifications = { clicks++ }))

        composeRule.onNodeWithText("Permitir notificaciones").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun open_settings_calls_its_action() {
        var clicks = 0
        showInSpanish(settings, actions = CourseReminderActions.Empty.copy(onOpenSettings = { clicks++ }))

        composeRule.onNodeWithText("Abrir ajustes").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun allow_notifications_is_at_least_48dp_tall() {
        showInSpanish(ask)

        composeRule.onNodeWithText("Permitir notificaciones").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun open_settings_is_at_least_48dp_tall() {
        showInSpanish(settings)

        composeRule.onNodeWithText("Abrir ajustes").assertHeightIsAtLeast(48.dp)
    }

    // ── En la ficha ──

    private val course = Course(
        id = "g",
        title = "Introducción a los grafos",
        modules = listOf(Module("repr", "Representar un grafo")),
        description = "Cómo se guarda un grafo en memoria.",
    )

    private fun showDetail(enrolled: Boolean, reminder: CourseReminderState?) = composeRule.setContentInSpanish {
        GradusTheme {
            ScreenCourseDetail(
                state = CourseDetailState.Ready(course, enrolled = enrolled),
                actions = CourseDetailActions(),
                selectedTab = DetailTab.ABOUT,
                onSelectTab = {},
                opinions = CourseOpinionsState(),
                opinionsActions = CourseOpinionsActions.Empty,
                reminder = reminder,
                reminderActions = CourseReminderActions.Empty,
            )
        }
    }

    @Test
    fun the_detail_shows_the_card_when_enrolled() {
        showDetail(enrolled = true, reminder = on)

        composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun the_detail_has_no_card_without_enrollment() {
        showDetail(enrolled = false, reminder = on)

        composeRule.onNodeWithText("Qué vas a aprender").performScrollTo()
        composeRule.onNodeWithText(label).assertDoesNotExist()
    }

    // Mientras el almacén no ha emitido (reminder = null) no se pinta: así el interruptor no parpadea.
    @Test
    fun the_detail_has_no_card_until_the_store_emits() {
        showDetail(enrolled = true, reminder = null)

        composeRule.onNodeWithText("Qué vas a aprender").performScrollTo()
        composeRule.onNodeWithText(label).assertDoesNotExist()
    }
}
