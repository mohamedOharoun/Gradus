package es.ulpgc.pamn.dominio.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import es.ulpgc.pamn.dominio.ui.screens.ScreenSearch
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailActions
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailState
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.ScreenCourseDetail
import es.ulpgc.pamn.dominio.ui.screens.detail.initialDetailTab
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.screens.search.SearchViewModel
import es.ulpgc.pamn.dominio.ui.screens.search.actions

// Rutas de exploración sin cuenta, fuera de Route.Main (docs/tareas/explorar-sin-cuenta.md, D1–D4).
// Viven en su propio fichero para mantener GradusNavHost pequeño y separar el cableado de pantalla de
// la creación de dependencias sin sesión (GuestDependencies.kt).
internal fun NavGraphBuilder.guestDestinations(
    navController: NavController,
    catalog: GuestCatalog = AppGuestCatalog,
) {
    guestSearchDestination(navController, catalog)
    guestCourseDetailDestination(navController, catalog)
}

private fun NavGraphBuilder.guestSearchDestination(
    navController: NavController,
    catalog: GuestCatalog,
) {
    composable<Route.GuestSearch> {
        val searchViewModel: SearchViewModel = viewModel(factory = guestSearchFactory(catalog))
        val lifecycleOwner = LocalLifecycleOwner.current
        val openCourse = remember(lifecycleOwner, navController) {
            lifecycleOwner.onlyWhenResumed { id: String -> navController.navigate(Route.GuestCourseDetail(id)) }
        }
        ScreenSearch(
            text = searchViewModel.text,
            search = searchViewModel.search,
            filters = searchViewModel.filters,
            actions = searchViewModel.actions(onCourseClick = openCourse),
            enrolledIds = searchViewModel.enrolledIds,
            preferredTags = searchViewModel.preferredTags,
            onBack = dropUnlessResumed { navController.popBackStack() },
            showPreferredTags = false,
        )
    }
}

private fun NavGraphBuilder.guestCourseDetailDestination(
    navController: NavController,
    catalog: GuestCatalog,
) {
    composable<Route.GuestCourseDetail> { entry ->
        val route = entry.toRoute<Route.GuestCourseDetail>()
        val detailViewModel: CourseDetailViewModel = viewModel(
            factory = guestCourseDetailFactory(route.courseId, catalog),
        )
        var selectedTab by rememberSaveable { mutableStateOf(initialDetailTab(openOpinions = false)) }
        val detailState = detailViewModel.state
        val opinionsViewModel = (detailState as? CourseDetailState.Ready)?.let { ready ->
            viewModel<CourseOpinionsViewModel>(
                key = "guest-opinions-${route.courseId}",
                factory = guestCourseOpinionsFactory(
                    courseId = route.courseId,
                    authorId = ready.course.publication?.author?.id,
                    catalog = catalog,
                ),
            )
        }
        val opinionsActions = remember(opinionsViewModel) {
            opinionsViewModel?.let { viewModel ->
                CourseOpinionsActions(
                    onSortChange = viewModel::onSortChange,
                    onLoadMore = viewModel::onLoadMore,
                    onRetry = viewModel::onRetry,
                    onReview = {},
                )
            } ?: CourseOpinionsActions.Empty
        }
        ScreenCourseDetail(
            state = detailState,
            actions = CourseDetailActions(
                // En modo invitado nunca se llama a detailViewModel.onEnroll(): lleva directo a Login.
                onEnroll = dropUnlessResumed { navController.navigate(Route.Login) },
                onStart = {},
                onRetry = detailViewModel::onRetry,
                onBack = dropUnlessResumed { navController.popBackStack() },
            ),
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            opinions = opinionsViewModel?.state ?: CourseOpinionsState(),
            opinionsActions = opinionsActions,
            reminder = null,
            reminderActions = CourseReminderActions.Empty,
            isGuest = true,
        )
    }
}
