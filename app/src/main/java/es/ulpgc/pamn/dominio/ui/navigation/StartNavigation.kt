package es.ulpgc.pamn.dominio.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy

// Reglas de arranque y salida de Main. Las puras (startRoute, mainExit, pendingCourseAction) se prueban en la
// JVM; las que tocan Navigation (isInMain, leaveToWelcome, leaveMain), en GradusNavHostStartTest, y
// openCourseOverHome, en GradusNavHostPendingCourseTest.

// Con qué ruta empieza el NavHost. Con Loading todavía no se sabe: null (solo se pinta el fondo).
internal fun StartState.startRoute(): Route? = when (this) {
    StartState.Loading -> null
    StartState.SignedIn -> Route.Main
    is StartState.SignedOut -> Route.Welcome
}

// La regla de «sin sesión en Main» se define sobre el ESTADO, no sobre el cambio: vale igual cuando la
// sesión se borra con la app abierta que cuando Android restaura la pila dentro de Main y la sesión ya
// no está. Con Loading no se sale: una Main restaurada no se abandona mientras aún se está leyendo.
// Devuelve null si no hay que salir, o el destino (ToWelcome / ToLogin) según el motivo.
internal fun StartState.mainExit(inMain: Boolean): MainExit? =
    if (this is StartState.SignedOut && inMain) exit else null

// Qué hacer con el curso pendiente del aviso. Se define sobre el ESTADO, como mainExit:
// - sin curso pendiente o con Loading → Keep (en Loading se conserva: aún no se sabe si hay sesión);
// - SignedOut → Discard (abrirlo no puede saltarse el inicio de sesión);
// - SignedIn fuera de Main → Keep (el NavHost aún no ha llegado a Inicio, o se está terminando el login);
// - SignedIn dentro de Main → Open.
internal fun StartState.pendingCourseAction(inMain: Boolean, pendingCourseId: String?): PendingCourseAction = when {
    pendingCourseId == null -> PendingCourseAction.Keep
    this is StartState.SignedOut -> PendingCourseAction.Discard
    this is StartState.SignedIn && inMain -> PendingCourseAction.Open(pendingCourseId)
    else -> PendingCourseAction.Keep
}

// Abre el camino del curso sobre Inicio: la pila queda siempre [Home, Course], aunque hubiera otra pestaña,
// otro curso o un ejercicio abierto, y «atrás» vuelve a Inicio. Si ya estaba abierto el camino de ese mismo
// curso, se cierra y se abre de nuevo: no queda duplicado.
internal fun NavController.openCourseOverHome(courseId: String) {
    navigate(Route.Course(courseId)) { popUpTo<Route.Home>() }
}

// ¿Está este destino dentro del grafo Main? Main es un grafo anidado: se mira el destino y sus padres.
internal fun NavDestination?.isInMain(): Boolean = this?.hierarchy?.any { it.hasRoute<Route.Main>() } == true

// Sale de Main hacia Bienvenida sin poder volver a Main: vacía la pila y deja [Welcome].
internal fun NavController.leaveToWelcome() {
    navigate(Route.Welcome) { popUpTo(graph.id) { inclusive = true } }
}

// Sale de Main hacia el inicio de sesión sin poder volver: vacía la pila y navega a Bienvenida y
// después a Login. Queda [Welcome, Login], como en el flujo normal: «atrás» lleva a Bienvenida.
internal fun NavController.leaveMain() {
    leaveToWelcome()
    navigate(Route.Login)
}
