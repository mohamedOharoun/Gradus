package es.ulpgc.pamn.dominio.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import es.ulpgc.pamn.dominio.data.AppContainer
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailActions
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailState
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.ScreenCourseDetail
import es.ulpgc.pamn.dominio.ui.screens.detail.initialDetailTab
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.MyReview
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetActions
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetHost
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetViewModel

// La ficha de un curso, dentro del grafo Main y sin barra (como el camino). Va en su propio fichero
// para que MainNavGraph.kt, que también edita el compañero, solo tenga una línea más
// (`courseDetailDestination(navController)`) y no haya conflictos al fusionar.
// Se llega desde Buscar (Route.CourseDetail(id)): permite inscribirse, abrir el camino («Ir al
// curso»), darse de baja en línea y volver a donde se estaba.
internal fun NavGraphBuilder.courseDetailDestination(
    navController: NavController,
    onOpenSettingsTab: () -> Unit,
) {
    composable<Route.CourseDetail> { entry ->
        val route = entry.toRoute<Route.CourseDetail>()
        val detailViewModel: CourseDetailViewModel = viewModel(
            factory = CourseDetailViewModel.factory(
                courseId = route.courseId,
                gateway = AppContainer.courseGateway,
                enrollment = AppContainer.enrollmentStore,
                progress = AppContainer.progressStore,
                progressSync = AppContainer.progressSync,
                courseCopy = AppContainer.courseCopy,
                unenroll = AppContainer.unenrollFromCourse,
                reminderSync = AppContainer.reminderSync,
                pauses = AppContainer.coursePauseStore,
                togglePause = AppContainer.toggleCoursePause,
            ),
        )
        // La pestaña elegida sobrevive a girar la pantalla (rememberSaveable); la pantalla no guarda estado.
        var selectedTab by rememberSaveable { mutableStateOf(initialDetailTab(route.openOpinions)) }
        // El ViewModel de las opiniones necesita el autor, que viene del curso ya descargado: solo se crea con
        // la ficha en `Ready`. La `key` por curso hace que cambiar de pestaña no lo recree ni repita la carga
        // (se carga al crearse, aunque se esté en «Sobre el curso», para que la pestaña tenga su número).
        val detailState = detailViewModel.state
        val opinionsViewModel = (detailState as? CourseDetailState.Ready)?.let { ready ->
            viewModel<CourseOpinionsViewModel>(
                key = "opinions-${route.courseId}",
                factory = CourseOpinionsViewModel.factory(
                    courseId = route.courseId,
                    authorId = ready.course.publication?.author?.id,
                    gateway = AppContainer.courseOpinionGateway,
                    enrollment = AppContainer.enrollmentStore,
                    sessions = AppContainer.sessionStore,
                    ratingUpdates = AppContainer.courseRatingUpdates,
                ),
            )
        }
        // La hoja «Valora el curso» tiene su propio ViewModel (no el de las opiniones), con `key` por curso.
        val reviewViewModel: CourseReviewSheetViewModel = viewModel(
            key = "review-${route.courseId}",
            factory = CourseReviewSheetViewModel.factory(
                courseId = route.courseId,
                gateway = AppContainer.courseOpinionGateway,
                sessions = AppContainer.sessionStore,
                progressSync = AppContainer.progressSync,
            ),
        )
        // El recordatorio del curso (recordatorios.md, paso 6c) también tiene su propio ViewModel. El permiso de
        // notificaciones y los ajustes del móvil están en CourseReminderPermission.kt.
        val reminderViewModel: CourseReminderViewModel = viewModel(
            key = "reminder-${route.courseId}",
            factory = CourseReminderViewModel.factory(
                courseId = route.courseId,
                reminders = AppContainer.reminderStore,
                toggle = AppContainer.toggleCourseReminder,
            ),
        )
        val reminderActions = rememberCourseReminderActions(
            viewModel = reminderViewModel,
            onOpenSettingsTab = dropUnlessResumed { onOpenSettingsTab() },
        )
        // remember: las lambdas no se crean de nuevo en cada recomposición.
        val opinionsActions = remember(opinionsViewModel, reviewViewModel) {
            opinionsViewModel?.let { viewModel ->
                CourseOpinionsActions(
                    onSortChange = viewModel::onSortChange,
                    onLoadMore = viewModel::onLoadMore,
                    onRetry = viewModel::onRetry,
                    // `stars` es la estrella tocada en la tarjeta; null es «Editar» (se abre con lo guardado).
                    // Mi nota y mi opinión se leen al tocar, no al crear la lambda, para no usar un valor viejo.
                    onReview = { stars ->
                        val mine = viewModel.state.mine as? MyReview.Loaded
                        reviewViewModel.open(rating = mine?.rating, opinion = mine?.opinion, preselected = stars)
                    },
                )
            } ?: CourseOpinionsActions.Empty
        }
        // Tras publicar (nota guardada) o eliminar (algo cambió) se recarga la pestaña; la lambda usa el
        // ViewModel, no la Activity.
        val reviewActions = remember(opinionsViewModel, reviewViewModel) {
            CourseReviewSheetActions(
                onStars = reviewViewModel::onStars,
                onText = reviewViewModel::onText,
                onPublish = { reviewViewModel.onPublish { opinionsViewModel?.refresh() } },
                onCancel = reviewViewModel::close,
                onRemoveRequest = reviewViewModel::onRemoveRequest,
                onRemoveDismiss = reviewViewModel::onRemoveDismiss,
                onRemoveConfirm = { reviewViewModel.onRemoveConfirm { opinionsViewModel?.refresh() } },
            )
        }
        ScreenCourseDetail(
            state = detailState,
            actions = CourseDetailActions(
                onEnroll = detailViewModel::onEnroll,
                // dropUnlessResumed: dos toques rápidos no abren el camino dos veces.
                onStart = dropUnlessResumed { navController.navigate(Route.Course(route.courseId)) },
                onOpenUnenrollDialog = detailViewModel::onOpenUnenrollDialog,
                onTogglePause = detailViewModel::onTogglePause,
                onConfirmUnenroll = detailViewModel::onConfirmUnenroll,
                onDismissUnenrollDialog = detailViewModel::onDismissUnenrollDialog,
                onRetry = detailViewModel::onRetry,
                onBack = dropUnlessResumed { navController.popBackStack() },
            ),
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            opinions = opinionsViewModel?.state ?: CourseOpinionsState(),
            opinionsActions = opinionsActions,
            reminder = reminderViewModel.state,
            reminderActions = reminderActions,
        )
        CourseReviewSheetHost(
            courseTitle = (detailState as? CourseDetailState.Ready)?.course?.title.orEmpty(),
            state = reviewViewModel.state,
            actions = reviewActions,
        )
    }
}
