package es.ulpgc.pamn.dominio.ui.navigation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.toRoute

// Lo que comparten los tests instrumentados del NavHost (GradusNavHostStartTest y
// GradusNavHostPendingCourseTest): leer la pila y comprobar que Inicio es la pestaña activa.

// La pila de pantallas, de la más antigua a la actual (sin los grafos: Main es un grafo).
// El camino de un curso lleva su id: «Course(algebra)».
internal fun ComposeTestRule.navStack(navController: NavHostController): List<String> = runOnIdle {
    navController.currentBackStack.value.filter { it.destination !is NavGraph }.map(::stackLabel)
}

private fun stackLabel(entry: NavBackStackEntry): String {
    val destination = entry.destination
    return when {
        destination.hasRoute<Route.Welcome>() -> "Welcome"
        destination.hasRoute<Route.Register>() -> "Register"
        destination.hasRoute<Route.Login>() -> "Login"
        destination.hasRoute<Route.Home>() -> "Home"
        destination.hasRoute<Route.Search>() -> "Search"
        destination.hasRoute<Route.MyCourses>() -> "MyCourses"
        destination.hasRoute<Route.CourseGuide>() -> "CourseGuide"
        destination.hasRoute<Route.Settings>() -> "Settings"
        destination.hasRoute<Route.Course>() -> "Course(${entry.toRoute<Route.Course>().courseId})"
        else -> destination.route.orEmpty()
    }
}

// Inicio está en pantalla: la pestaña «Inicio» (en español, con InSpanish) se ve y está seleccionada.
// No depende de la sesión real ni de la red, a diferencia del contenido de Inicio.
internal fun ComposeTestRule.assertHomeTabSelected() {
    onNode(hasText("Inicio") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        .assertIsDisplayed()
        .assertIsSelected()
}
