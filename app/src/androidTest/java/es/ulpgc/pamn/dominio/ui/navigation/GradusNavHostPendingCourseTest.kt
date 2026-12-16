package es.ulpgc.pamn.dominio.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.FakeAccountGateway
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.ui.testing.InSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// El curso del aviso de un recordatorio (recordatorios.md, D9) de punta a punta: el PendingCourseViewModel de
// verdad guarda el curso, GradusNavHost lo abre (o lo descarta) y avisa con onPendingCourseHandled, que lo borra.
// Se comprueba la pila y el id, no el contenido del camino (depende de la red). Como en GradusNavHostStartTest,
// la cuenta y la sesión que recibe el NavHost son fakes y no se abre MainActivity: no se crea nada en el servidor.
// El camino de un curso con un id inventado solo hace una lectura (GET) que falla sin consecuencias.
@RunWith(AndroidJUnit4::class)
class GradusNavHostPendingCourseTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tester = StateRestorationTester(rule)
    private var start by mutableStateOf<StartState>(StartState.Loading)
    private var resetToLoadingOnDispose = false
    private lateinit var navController: NavHostController

    // En la app vive con la Activity: aquí es un campo del test, que sobrevive a emulateSavedInstanceStateRestore.
    private val pending = PendingCourseViewModel()

    // Cuántas veces ha avisado el NavHost de que atendió el curso pendiente.
    private var handledCalls = 0

    private fun launch() {
        tester.setContent {
            // Al emular la muerte del proceso, el StartViewModel nuevo empieza en Loading.
            DisposableEffect(Unit) {
                onDispose {
                    if (resetToLoadingOnDispose) {
                        resetToLoadingOnDispose = false
                        start = StartState.Loading
                    }
                }
            }
            InSpanish {
                GradusTheme {
                    navController = rememberNavController()
                    GradusNavHost(
                        start = start,
                        accountGateway = FakeAccountGateway(),
                        sessionStore = InMemorySessionStore(),
                        progressSync = { },
                        pendingCourseId = pending.courseId,
                        onPendingCourseHandled = {
                            handledCalls++
                            pending.onHandled()
                        },
                        navController = navController,
                    )
                }
            }
        }
    }

    private fun emitStart(state: StartState) {
        rule.runOnIdle { start = state }
        rule.waitForIdle()
    }

    // Llega un aviso: lo que hace MainActivity en onCreate y onNewIntent.
    private fun receiveReminder(courseId: String) {
        rule.runOnIdle { pending.open(courseId) }
        rule.waitForIdle()
    }

    private fun stack(): List<String> = rule.navStack(navController)

    private fun goToCourseGuide() {
        rule.runOnIdle { navController.navigate(Route.CourseGuide) }
        rule.waitForIdle()
    }

    private fun pressSystemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    // Guarda el estado con la pantalla actual montada, desmonta y restaura con start en Loading.
    private fun recreateWhileLoading() {
        resetToLoadingOnDispose = true
        tester.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
    }

    // Desde Bienvenida: «Iniciar sesión», rellena el formulario y pulsa «Entrar».
    private fun logInFromWelcome() {
        rule.onNodeWithText("Iniciar sesión").performClick()
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("ana@example.com")
        fields[1].performTextInput("secreta")
        rule.onNodeWithText("Entrar").performClick()
        rule.waitForIdle()
    }

    // Un aviso que llega mientras se lee la sesión (Loading) se conserva y se abre al llegar SignedIn.
    @Test
    fun a_pending_course_during_loading_is_kept_and_opened_when_signed_in() {
        launch()
        receiveReminder("algebra")
        assertEquals("algebra", pending.courseId)
        assertEquals(emptyList<String>(), stack())
        assertEquals(0, handledCalls)

        emitStart(StartState.SignedIn)

        assertEquals(listOf("Home", "Course(algebra)"), stack())
        assertNull(pending.courseId)
        assertEquals(1, handledCalls)
    }

    // Dos avisos antes de que se lea la sesión: gana el último, y solo se abre uno.
    @Test
    fun two_reminders_during_loading_open_only_the_last_course() {
        launch()
        receiveReminder("algebra")
        receiveReminder("kotlin")

        emitStart(StartState.SignedIn)

        assertEquals(listOf("Home", "Course(kotlin)"), stack())
        assertEquals(1, handledCalls)
    }

    // Con la app abierta en otra pantalla se cierra lo de encima de Inicio. Y si ya estaba abierto el camino de
    // ese mismo curso, no queda duplicado.
    @Test
    fun with_the_app_open_on_another_screen_the_stack_is_home_and_course_and_the_same_course_is_not_duplicated() {
        launch()
        emitStart(StartState.SignedIn)
        goToCourseGuide()
        assertEquals(listOf("Home", "CourseGuide"), stack())

        receiveReminder("algebra")
        assertEquals(listOf("Home", "Course(algebra)"), stack())

        receiveReminder("algebra")
        assertEquals(listOf("Home", "Course(algebra)"), stack())
        assertEquals(2, handledCalls)
    }

    @Test
    fun back_from_the_course_opened_by_a_reminder_returns_to_home() {
        launch()
        emitStart(StartState.SignedIn)
        receiveReminder("algebra")

        pressSystemBack()

        assertEquals(listOf("Home"), stack())
        rule.assertHomeTabSelected()
    }

    // Un segundo aviso de otro curso sustituye al primero (no se apila).
    @Test
    fun a_second_reminder_for_another_course_replaces_the_first() {
        launch()
        emitStart(StartState.SignedIn)
        receiveReminder("algebra")
        receiveReminder("kotlin")

        assertEquals(listOf("Home", "Course(kotlin)"), stack())
        assertEquals(2, handledCalls)
    }

    // Sin sesión se descarta: no se salta el inicio de sesión, y al iniciar sesión después no se abre.
    @Test
    fun signed_out_discards_the_pending_course_and_a_later_login_stays_in_home() {
        launch()
        emitStart(StartState.SignedOut())
        receiveReminder("algebra")

        assertNull(pending.courseId)
        assertEquals(1, handledCalls)
        assertEquals(listOf("Welcome"), stack())

        logInFromWelcome()
        emitStart(StartState.SignedIn)

        assertEquals(listOf("Home"), stack())
        assertEquals(1, handledCalls)
    }

    // SignedIn pero sin haber entrado en Main (aún en Bienvenida): espera. Al completar el login, se abre.
    @Test
    fun with_a_session_outside_main_the_pending_course_waits_until_the_login_completes() {
        launch()
        emitStart(StartState.SignedOut())
        emitStart(StartState.SignedIn)
        receiveReminder("algebra")

        assertEquals(listOf("Welcome"), stack())
        assertEquals("algebra", pending.courseId)
        assertEquals(0, handledCalls)

        logInFromWelcome()

        assertEquals(listOf("Home", "Course(algebra)"), stack())
        assertNull(pending.courseId)
        assertEquals(1, handledCalls)
    }

    // Android restaura la app dentro de Main y la sesión ha caducado: llega un aviso y después SignedOut.
    // Se va a Login (con Welcome debajo) y el curso se descarta, sin saltarse el inicio de sesión.
    @Test
    fun restored_inside_main_with_an_expired_session_discards_the_pending_course() {
        launch()
        emitStart(StartState.SignedIn)
        goToCourseGuide()
        recreateWhileLoading()
        assertEquals(StartState.Loading, start)
        receiveReminder("algebra")
        assertEquals("algebra", pending.courseId)

        emitStart(StartState.SignedOut(MainExit.ToLogin))

        assertEquals(listOf("Welcome", "Login"), stack())
        assertNull(pending.courseId)
        assertEquals(1, handledCalls)
    }

    // Recrear mientras se lee la sesión no pierde el curso pendiente: se abre al llegar SignedIn.
    @Test
    fun recreating_during_loading_keeps_the_pending_course_and_opens_it_when_signed_in() {
        launch()
        receiveReminder("algebra")

        recreateWhileLoading()
        assertEquals("algebra", pending.courseId)
        assertEquals(0, handledCalls)

        emitStart(StartState.SignedIn)

        assertEquals(listOf("Home", "Course(algebra)"), stack())
        assertNull(pending.courseId)
        assertEquals(1, handledCalls)
    }

    // Recrear la Activity ni lo duplica ni lo reabre: el aviso ya está atendido y la pila se restaura sola.
    @Test
    fun recreating_does_not_duplicate_the_course_and_does_not_reopen_it_after_going_back_to_home() {
        launch()
        emitStart(StartState.SignedIn)
        receiveReminder("algebra")
        assertEquals(1, handledCalls)

        recreateWhileLoading()
        assertEquals(StartState.Loading, start)
        emitStart(StartState.SignedIn)
        assertEquals(listOf("Home", "Course(algebra)"), stack())

        pressSystemBack()
        assertEquals(listOf("Home"), stack())

        recreateWhileLoading()
        emitStart(StartState.SignedIn)

        assertEquals(listOf("Home"), stack())
        assertEquals(1, handledCalls)
    }
}
