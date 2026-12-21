package es.ulpgc.pamn.dominio.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import es.ulpgc.pamn.dominio.account.AccountGateway
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.data.progress.ProgressSyncRequester
import es.ulpgc.pamn.dominio.model.RegisterStep
import es.ulpgc.pamn.dominio.model.Submission
import es.ulpgc.pamn.dominio.ui.screens.ScreenLogin
import es.ulpgc.pamn.dominio.ui.screens.ScreenRegister
import es.ulpgc.pamn.dominio.ui.screens.ScreenWelcome
import es.ulpgc.pamn.dominio.ui.screens.login.LoginActions
import es.ulpgc.pamn.dominio.ui.screens.login.LoginViewModel
import es.ulpgc.pamn.dominio.ui.screens.register.RegisterActions
import es.ulpgc.pamn.dominio.ui.screens.register.RegisterViewModel

// Único sitio que sabe a dónde lleva cada botón: las pantallas solo avisan con lambdas.
// dropUnlessResumed ignora toques mientras la pantalla sale o entra (evita doble navegación).
// `start` lo decide StartViewModel (sesión guardada): con Loading solo se ve el fondo; después, el NavHost
// empieza en Inicio (con sesión) o en Bienvenida (sin ella).
// `pendingCourseId` es el curso que trae el aviso de un recordatorio (PendingCourseViewModel); este NavHost lo
// abre o lo descarta una sola vez y avisa con `onPendingCourseHandled`.
@Composable
fun GradusNavHost(
    start: StartState,
    accountGateway: AccountGateway,
    sessionStore: SessionStore,
    progressSync: ProgressSyncRequester,
    pendingCourseId: String?,
    onPendingCourseHandled: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    guestCatalog: GuestCatalog = AppGuestCatalog,
) {
    // El navController ya existe aquí (y ha restaurado su pila guardada) aunque el NavHost aún no: cuando
    // llegue el grafo, aplica esa pila y la ruta inicial no cuenta.
    // La ruta inicial se decide UNA vez, con el primer estado que no es Loading (la clave es «está
    // cargando»). Si cambiara después (la sesión se borra), NavHost recrearía el grafo y vaciaría la pila.
    val startRoute = remember(start == StartState.Loading) { start.startRoute() }
    if (startRoute == null) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    // Única fuente de navegación al perder la sesión estando en Main (app abierta o restaurada):
    // cierre voluntario / cuenta eliminada → [Welcome]; sesión caducada (401) o ausente → [Welcome, Login].
    val inMain = navController.currentBackStackEntryAsState().value?.destination.isInMain()
    val exit = start.mainExit(inMain)
    LaunchedEffect(exit) {
        when (exit) {
            MainExit.ToWelcome -> navController.leaveToWelcome()
            MainExit.ToLogin -> navController.leaveMain()
            null -> Unit
        }
    }

    // El curso del aviso (recordatorios.md, D9). Abrirlo cierra lo que hubiera encima de Inicio (otra pestaña,
    // otro curso, también un ejercicio a medias): D9 pide que «atrás» vuelva a Inicio, así que la pila queda
    // [Home, Course]. Se avisa justo después de navegar o descartar, y la clave es la acción: con Keep no hace
    // nada, y con Open/Discard el aviso borra el pendiente, así que no se reabre al recomponer ni al girar.
    val pendingAction = start.pendingCourseAction(inMain, pendingCourseId)
    LaunchedEffect(pendingAction) {
        when (pendingAction) {
            is PendingCourseAction.Open -> {
                navController.openCourseOverHome(pendingAction.courseId)
                onPendingCourseHandled()
            }
            PendingCourseAction.Discard -> onPendingCourseHandled()
            PendingCourseAction.Keep -> Unit
        }
    }

    NavHost(navController = navController, startDestination = startRoute, modifier = modifier) {
        composable<Route.Welcome> {
            ScreenWelcome(
                onCreateAccount = dropUnlessResumed { navController.navigate(Route.Register) },
                onLogin = dropUnlessResumed { navController.navigate(Route.Login) },
                onExploreCourses = dropUnlessResumed { navController.navigate(Route.GuestSearch) },
            )
        }
        composable<Route.Register> {
            val registerViewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.factory(accountGateway))
            // Atrás del sistema: mientras no estemos en el primer paso, retrocede un paso.
            BackHandler(enabled = registerViewModel.form.step != RegisterStep.NAME) {
                registerViewModel.onBack()
            }
            // Cuenta creada: a Inicio de sesión (el registro no da sesión). Se cambia Registro por
            // Login, así que atrás desde Login vuelve a Bienvenida y no al registro ya enviado.
            if (registerViewModel.form.submission == Submission.Succeeded) {
                LaunchedEffect(Unit) {
                    navController.navigate(Route.Login) { popUpTo<Route.Welcome>() }
                }
            }
            ScreenRegister(
                form = registerViewModel.form,
                actions = RegisterActions(
                    onNameChange = registerViewModel::onNameChange,
                    onEmailChange = registerViewModel::onEmailChange,
                    onPasswordChange = registerViewModel::onPasswordChange,
                    onConfirmationChange = registerViewModel::onConfirmationChange,
                    onTermsChange = registerViewModel::onTermsChange,
                    onNext = registerViewModel::onNext,
                    onRegister = dropUnlessResumed { registerViewModel.onRegister() },
                    onEdit = registerViewModel::onEdit,
                    // Retrocede un paso; desde el primero, sale del registro.
                    onBack = dropUnlessResumed { if (!registerViewModel.onBack()) navController.popBackStack() },
                    // Cambia Registro por Login: atrás desde Login vuelve a Bienvenida.
                    onLogin = dropUnlessResumed { navController.navigate(Route.Login) { popUpTo<Route.Welcome>() } },
                ),
            )
        }
        composable<Route.Login> {
            val loginViewModel: LoginViewModel = viewModel(factory = LoginViewModel.factory(accountGateway, sessionStore, progressSync))
            // Sesión iniciada (y ya guardada): a Inicio, sin poder volver atrás al formulario.
            // Se espera también a que `start` sea SignedIn: el Flow de DataStore llega a la interfaz por
            // otra corrutina y, si entráramos en Main un fotograma antes, la regla de «sin sesión en Main»
            // devolvería al usuario a Login.
            if (loginViewModel.form.submission == Submission.Succeeded && start == StartState.SignedIn) {
                LaunchedEffect(Unit) { navController.enterHome() }
            }
            ScreenLogin(
                form = loginViewModel.form,
                actions = LoginActions(
                    onEmailChange = loginViewModel::onEmailChange,
                    onPasswordChange = loginViewModel::onPasswordChange,
                    onSubmit = dropUnlessResumed { loginViewModel.onSubmit() },
                    onBack = dropUnlessResumed { navController.popBackStack() },
                    // Cambia Login por Registro: atrás desde el registro vuelve a Bienvenida.
                    onCreateAccount = dropUnlessResumed { navController.navigate(Route.Register) { popUpTo<Route.Welcome>() } },
                ),
            )
        }
        // Exploración de cursos sin cuenta (GuestDestinations.kt), fuera de Main.
        guestDestinations(navController, guestCatalog)
        // Inicio, Buscar, Mis cursos y Ajustes, con la barra de navegación (MainNavGraph.kt).
        mainGraph(navController)
    }
}

// Va a Inicio (con la barra de navegación) y borra Bienvenida, Registro e Inicio de sesión del
// historial: así el botón atrás desde Inicio cierra la app en vez de volver al registro.
private fun NavController.enterHome() {
    navigate(Route.Main) {
        popUpTo<Route.Welcome> { inclusive = true }
    }
}
