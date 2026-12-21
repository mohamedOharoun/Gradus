package es.ulpgc.pamn.dominio.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.FakeAccountGateway
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinions
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.tag.FakeCourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.ui.testing.InSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Flujo completo de «Explorar cursos sin cuenta» (docs/tareas/explorar-sin-cuenta.md, Paso 3):
// Bienvenida → Buscar invitado → Ficha invitado (y Opiniones) → Login / Registro / Main.
// Sustituye toda la red inyectando un GuestCatalog falso en GradusNavHost, sin tocar AppContainer.
@RunWith(AndroidJUnit4::class)
class GradusNavHostGuestTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var start by mutableStateOf<StartState>(StartState.SignedOut())
    private lateinit var navController: NavHostController
    private var progressSyncCalls = 0
    private var savedSessions = 0

    private val course = Course(
        id = "g",
        title = "Introducción a los grafos",
        modules = listOf(
            Module("repr", "Representar un grafo"),
            Module("bfs", "Recorrido en anchura (BFS)", requires = listOf("repr")),
        ),
        description = "Cómo se guarda un grafo en memoria y cómo se recorre en anchura.",
        tags = listOf("grafos", "algoritmos"),
        publication = Publication(Author("u1", "Ana Ruiz"), version = 2, publishedAt = "2026-11-18T08:35:00Z"),
    )

    private val opinionBody = "Muy claro y bien estructurado."
    private val opinionAuthor = "Luis Pérez"

    private lateinit var courseGateway: FakeCourseGateway
    private lateinit var opinionGateway: FakeCourseOpinionGateway

    private inner class SessionStoreThatSignsIn(
        private val delegate: SessionStore = InMemorySessionStore(),
    ) : SessionStore by delegate {
        override suspend fun save(session: Session) {
            savedSessions++
            delegate.save(session)
            start = StartState.SignedIn
        }
    }

    private fun launch(initialStart: StartState = StartState.SignedOut()) {
        start = initialStart
        progressSyncCalls = 0
        savedSessions = 0
        courseGateway = FakeCourseGateway(listOf(course))
        val tagGateway = FakeCourseTagGateway(listOf(TagOption("grafos", 1)))
        opinionGateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, page -> sampleOpinionsOutcome(page) },
        )
        val ratingUpdates = CourseRatingUpdates()
        val guestCatalog = object : GuestCatalog {
            override val courseGateway = this@GradusNavHostGuestTest.courseGateway
            override val courseTagGateway = tagGateway
            override val courseOpinionGateway = opinionGateway
            override val courseRatingUpdates = ratingUpdates
        }
        val sessions = SessionStoreThatSignsIn()
        rule.setContent {
            InSpanish {
                GradusTheme {
                    navController = rememberNavController()
                    GradusNavHost(
                        start = start,
                        accountGateway = FakeAccountGateway(),
                        sessionStore = sessions,
                        progressSync = { progressSyncCalls++ },
                        pendingCourseId = null,
                        onPendingCourseHandled = { },
                        navController = navController,
                        guestCatalog = guestCatalog,
                    )
                }
            }
        }
    }

    private fun sampleOpinionsOutcome(page: Int): OpinionsOutcome {
        val now = Instant.parse("2026-11-20T10:00:00Z")
        val summary = RatingSummary.of(average = 5.0, count = 1, distribution = mapOf(5 to 1))
        val text = (OpinionText.parse(opinionBody) as OpinionTextParse.Valid).text
        val opinion = CourseOpinion(
            authorId = "u2",
            authorName = opinionAuthor,
            stars = StarRating.of(5.0),
            text = text,
            createdAt = now,
            updatedAt = now,
        )
        return OpinionsOutcome.Found(
            CourseOpinions(
                summary = summary,
                page = OpinionPage(
                    items = if (page == 0) listOf(opinion) else emptyList(),
                    page = page,
                    size = OpinionPage.DEFAULT_SIZE,
                    total = 1,
                ),
            ),
        )
    }

    private fun emitStart(state: StartState) {
        rule.runOnIdle { start = state }
        rule.waitForIdle()
    }

    private fun pressSystemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun waitForText(text: String) {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForCourseCard() {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithContentDescription(course.title, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun courseCard() = rule.onNodeWithContentDescription(course.title, substring = true)

    private fun openGuestSearch() {
        rule.onNodeWithText("Explorar cursos sin cuenta").performClick()
        waitForCourseCard()
    }

    private fun openGuestDetail() {
        openGuestSearch()
        courseCard().performClick()
        waitForText("Inicia sesión para inscribirte")
    }

    private fun fillAndSubmitLogin() {
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("ana@example.com")
        fields[1].performTextInput("secreta")
        rule.onNodeWithText("Entrar").performClick()
        rule.waitForIdle()
    }

    private fun stack(): List<String> = rule.runOnIdle {
        navController.currentBackStack.value.filter { it.destination !is NavGraph }.map(::guestStackLabel)
    }

    private fun guestStackLabel(entry: NavBackStackEntry): String {
        val destination = entry.destination
        return when {
            destination.hasRoute<Route.Welcome>() -> "Welcome"
            destination.hasRoute<Route.Register>() -> "Register"
            destination.hasRoute<Route.Login>() -> "Login"
            destination.hasRoute<Route.GuestSearch>() -> "GuestSearch"
            destination.hasRoute<Route.GuestCourseDetail>() ->
                "GuestCourseDetail(${entry.toRoute<Route.GuestCourseDetail>().courseId})"
            destination.hasRoute<Route.Home>() -> "Home"
            destination.hasRoute<Route.Search>() -> "Search"
            else -> destination.route.orEmpty()
        }
    }

    private fun navTab(label: String) =
        rule.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private val welcomeText = "Aprende paso a paso, sin saltarte la base."

    @Test
    fun welcome_explore_opens_guest_search_with_back_and_no_bottom_bar_and_back_returns_to_welcome() {
        launch()

        openGuestSearch()

        rule.onNodeWithText("Buscar cursos").assertIsDisplayed()
        courseCard().assertIsDisplayed()
        rule.onNodeWithContentDescription("Volver").assertIsDisplayed()
        navTab("Inicio").assertDoesNotExist()
        navTab("Mis cursos").assertDoesNotExist()
        navTab("Ajustes").assertDoesNotExist()
        assertEquals(listOf("Welcome", "GuestSearch"), stack())

        rule.onNodeWithContentDescription("Volver").performClick()
        rule.waitForIdle()

        rule.onNodeWithText(welcomeText).assertIsDisplayed()
        assertEquals(listOf("Welcome"), stack())
    }

    @Test
    fun guest_search_filters_show_tag_field_and_hide_preferred_tags_and_customize_link() {
        launch()
        openGuestSearch()

        rule.onNodeWithContentDescription("Filtros").performClick()
        val tagField = hasSetTextAction() and hasContentDescription("Buscar etiquetas")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(tagField).fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNode(tagField).assertIsDisplayed()
        rule.onNodeWithText("Tus etiquetas").assertDoesNotExist()
        rule.onNodeWithText("Personalizar mis etiquetas").assertDoesNotExist()
    }

    @Test
    fun clicking_a_course_opens_guest_detail_with_login_to_enroll_and_never_enrolled() {
        launch()

        openGuestDetail()

        rule.onNodeWithText(course.title).assertIsDisplayed()
        rule.onNodeWithText("Qué vas a aprender").assertIsDisplayed()
        rule.onNodeWithText("Inicia sesión para inscribirte").assertIsDisplayed()
        rule.onNodeWithText("Ir al curso").assertDoesNotExist()
        rule.onNodeWithText("Inscribirse al curso").assertDoesNotExist()
        rule.onNodeWithContentDescription("Más opciones").assertDoesNotExist()
        assertEquals(listOf("Welcome", "GuestSearch", "GuestCourseDetail(g)"), stack())
    }

    @Test
    fun back_from_guest_detail_returns_to_guest_search() {
        launch()
        openGuestDetail()

        rule.onNodeWithContentDescription("Volver").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Buscar cursos").assertIsDisplayed()
        courseCard().assertIsDisplayed()
        assertEquals(listOf("Welcome", "GuestSearch"), stack())
    }

    @Test
    fun guest_detail_opinions_tab_loads_public_opinions_without_session_requests() {
        launch()
        openGuestDetail()

        rule.onNodeWithText("Opiniones", substring = true).performClick()
        waitForText(opinionBody)

        rule.onNodeWithText(opinionBody).assertIsDisplayed()
        rule.onNodeWithText(opinionAuthor).assertIsDisplayed()
        rule.onNodeWithText("¿Qué te está pareciendo el curso?").assertDoesNotExist()
        rule.onNodeWithText("Tu valoración").assertDoesNotExist()
        assertTrue(opinionGateway.opinionRequests.isNotEmpty())
        assertEquals(emptyList<String>(), opinionGateway.myRatingRequests)
        assertEquals(emptyList<String>(), opinionGateway.myOpinionRequests)
        assertTrue(opinionGateway.rateRequests.isEmpty())
        assertTrue(opinionGateway.saveOpinionRequests.isEmpty())
    }

    @Test
    fun login_to_enroll_opens_login_without_enrolling_and_back_returns_to_detail() {
        launch()
        openGuestDetail()

        rule.onNodeWithText("Inicia sesión para inscribirte").performClick()
        waitForText("Hola de nuevo")

        rule.onNodeWithText("Hola de nuevo").assertIsDisplayed()
        assertEquals(listOf("Welcome", "GuestSearch", "GuestCourseDetail(g)", "Login"), stack())
        assertEquals(0, progressSyncCalls)
        assertEquals(0, savedSessions)

        pressSystemBack()

        rule.onNodeWithText(course.title).assertIsDisplayed()
        rule.onNodeWithText("Inicia sesión para inscribirte").assertIsDisplayed()
        assertEquals(listOf("Welcome", "GuestSearch", "GuestCourseDetail(g)"), stack())
    }

    @Test
    fun guest_detail_keeps_opinions_tab_after_returning_from_login() {
        launch()
        openGuestDetail()

        rule.onNodeWithText("Opiniones", substring = true).performClick()
        waitForText(opinionBody)

        rule.onNodeWithText("Inicia sesión para inscribirte").performClick()
        waitForText("Hola de nuevo")

        pressSystemBack()

        waitForText(opinionBody)
        rule.onNodeWithText(opinionBody).assertIsDisplayed()
        rule.onNodeWithText("Inicia sesión para inscribirte").assertIsDisplayed()
        rule.onNodeWithText("Qué vas a aprender").assertDoesNotExist()
        assertEquals(listOf("Welcome", "GuestSearch", "GuestCourseDetail(g)"), stack())
    }

    @Test
    fun logging_in_from_guest_detail_enters_main_and_clears_guest_stack() {
        launch()
        openGuestDetail()

        rule.onNodeWithText("Inicia sesión para inscribirte").performClick()
        waitForText("Hola de nuevo")
        fillAndSubmitLogin()

        rule.assertHomeTabSelected()
        assertEquals(listOf("Home"), stack())
    }

    @Test
    fun create_account_from_guest_login_leaves_welcome_and_register() {
        launch()
        openGuestDetail()

        rule.onNodeWithText("Inicia sesión para inscribirte").performClick()
        waitForText("Hola de nuevo")
        rule.onNodeWithText("Crear cuenta").performClick()
        waitForText("¿Cómo te llamas?")

        rule.onNodeWithText("¿Cómo te llamas?").assertIsDisplayed()
        assertEquals(listOf("Welcome", "Register"), stack())
    }

    @Test
    fun signed_out_state_in_guest_search_and_guest_detail_does_not_kick_to_welcome() {
        launch(initialStart = StartState.SignedOut(MainExit.ToWelcome))
        openGuestSearch()

        emitStart(StartState.SignedOut(MainExit.ToLogin))
        courseCard().assertIsDisplayed()
        assertEquals(listOf("Welcome", "GuestSearch"), stack())

        courseCard().performClick()
        waitForText("Inicia sesión para inscribirte")

        emitStart(StartState.SignedOut(MainExit.ToWelcome))
        emitStart(StartState.SignedOut(MainExit.ToLogin))
        rule.onNodeWithText(course.title).assertIsDisplayed()
        rule.onNodeWithText("Inicia sesión para inscribirte").assertIsDisplayed()
        assertEquals(listOf("Welcome", "GuestSearch", "GuestCourseDetail(g)"), stack())
    }
}
