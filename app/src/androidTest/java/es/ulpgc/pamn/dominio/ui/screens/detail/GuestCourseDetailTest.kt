package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.MyReview
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.OpinionRow
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.OpinionsContent
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.testing.setContentInEnglish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Ficha de un curso en modo invitado (docs/tareas/explorar-sin-cuenta.md, Paso 2).
@RunWith(AndroidJUnit4::class)
class GuestCourseDetailTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val course = Course(
        id = "g",
        title = "Introducción a los grafos",
        modules = listOf(
            Module("bfs", "Recorrido en anchura (BFS)", requires = listOf("repr")),
            Module("repr", "Representar un grafo"),
        ),
        description = "Cómo se guarda un grafo en memoria y cómo se recorre en anchura.",
        tags = listOf("grafos", "algoritmos"),
        publication = Publication(Author("u1", "Ana Ruiz"), version = 2, publishedAt = "2026-11-18T08:35:00Z"),
    )

    private fun sampleOpinions(): CourseOpinionsState {
        val now = Instant.parse("2026-11-20T10:00:00Z")
        val summary = RatingSummary.of(average = 5.0, count = 1, distribution = mapOf(5 to 1))
        val text = (OpinionText.parse("Muy claro y bien estructurado.") as OpinionTextParse.Valid).text
        val opinion = CourseOpinion(
            authorId = "u2",
            authorName = "Luis Pérez",
            stars = StarRating.of(5.0),
            text = text,
            createdAt = now,
            updatedAt = now,
        )
        return CourseOpinionsState(
            content = OpinionsContent.Ready(
                summary = summary,
                average = VisibleAverage.of(summary.average),
                bars = listOf(1f, 0f, 0f, 0f, 0f),
                rows = listOf(OpinionRow(opinion, RelativeAge.Days(2))),
                total = 1,
                hasMore = false,
                page = 1,
            ),
            eligibility = ReviewEligibility.NO_SESSION,
            mine = MyReview.NotApplicable,
        )
    }

    private fun showInSpanish(
        state: CourseDetailState = CourseDetailState.Ready(course, enrolled = false),
        actions: CourseDetailActions = CourseDetailActions(),
        opinions: CourseOpinionsState = CourseOpinionsState(),
    ) = composeRule.setContentInSpanish {
        var selectedTab by remember { mutableStateOf(DetailTab.ABOUT) }
        GradusTheme {
            ScreenCourseDetail(
                state = state,
                actions = actions,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                opinions = opinions,
                opinionsActions = CourseOpinionsActions.Empty,
                reminder = null,
                reminderActions = CourseReminderActions.Empty,
                isGuest = true,
            )
        }
    }

    @Test
    fun guest_shows_login_to_enroll_cta_in_spanish() {
        showInSpanish()

        composeRule.onNodeWithText("Introducción a los grafos").assertIsDisplayed()
        composeRule.onNodeWithText("Inicia sesión para inscribirte").assertIsDisplayed()
    }

    @Test
    fun guest_shows_login_to_enroll_cta_in_english() {
        composeRule.setContentInEnglish {
            GradusTheme {
                ScreenCourseDetail(
                    state = CourseDetailState.Ready(course, enrolled = false),
                    actions = CourseDetailActions(),
                    selectedTab = DetailTab.ABOUT,
                    onSelectTab = {},
                    opinions = CourseOpinionsState(),
                    opinionsActions = CourseOpinionsActions.Empty,
                    reminder = null,
                    reminderActions = CourseReminderActions.Empty,
                    isGuest = true,
                )
            }
        }

        composeRule.onNodeWithText("Introducción a los grafos").assertIsDisplayed()
        composeRule.onNodeWithText("Log in to enroll").assertIsDisplayed()
    }

    @Test
    fun guest_cta_is_enabled_big_enough_and_reports_enroll_tap() {
        var enrolls = 0
        var starts = 0
        showInSpanish(actions = CourseDetailActions(onEnroll = { enrolls++ }, onStart = { starts++ }))

        composeRule.onNodeWithText("Inicia sesión para inscribirte")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, enrolls)
        assertEquals(0, starts)
    }

    @Test
    fun guest_cta_stays_enabled_and_calls_onEnroll_even_if_enrolling_or_enrolled() {
        var enrolls = 0
        var starts = 0
        val state = mutableStateOf(CourseDetailState.Ready(course, enrolled = false, enrolling = true))

        composeRule.setContentInSpanish {
            GradusTheme {
                ScreenCourseDetail(
                    state = state.value,
                    actions = CourseDetailActions(onEnroll = { enrolls++ }, onStart = { starts++ }),
                    selectedTab = DetailTab.ABOUT,
                    onSelectTab = {},
                    opinions = CourseOpinionsState(),
                    opinionsActions = CourseOpinionsActions.Empty,
                    reminder = null,
                    reminderActions = CourseReminderActions.Empty,
                    isGuest = true,
                )
            }
        }

        composeRule.onNodeWithText("Inicia sesión para inscribirte")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertEquals(1, enrolls)
        assertEquals(0, starts)

        state.value = CourseDetailState.Ready(course, enrolled = true, enrolling = false)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Inicia sesión para inscribirte")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertEquals(2, enrolls)
        assertEquals(0, starts)
    }

    @Test
    fun guest_hides_options_menu_and_reminder_when_course_is_loaded() {
        showInSpanish()

        composeRule.onNodeWithText("Introducción a los grafos").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Más opciones").assertDoesNotExist()
        composeRule.onNodeWithText("Recordarme este curso").assertDoesNotExist()
        composeRule.onNodeWithText("Tu progreso").assertDoesNotExist()
    }

    @Test
    fun guest_can_open_opinions_tab_and_sees_reviews_without_rate_card() {
        showInSpanish(opinions = sampleOpinions())

        composeRule.onNodeWithText("Introducción a los grafos").assertIsDisplayed()
        composeRule.onNodeWithText("Opiniones (1)").performClick()

        composeRule.onNodeWithText("Luis Pérez").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Muy claro y bien estructurado.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("¿Qué te está pareciendo el curso?").assertDoesNotExist()
        composeRule.onNodeWithText("Toca una estrella para valorarlo").assertDoesNotExist()
        composeRule.onNodeWithText("Tu valoración").assertDoesNotExist()
    }
}
