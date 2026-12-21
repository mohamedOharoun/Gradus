package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.PrimaryButton
import es.ulpgc.pamn.dominio.ui.screens.course.CourseLoadingContent
import es.ulpgc.pamn.dominio.ui.screens.course.CourseProblemContent
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsActions
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsState
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.OpinionsContent
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.opinionsTabItems
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderState
import es.ulpgc.pamn.dominio.ui.text.asString

// La ficha de un curso (docs/tareas/ficha-curso-ui.md): de qué va, inscripción, progreso y baja, y las
// pestañas «Sobre el curso» / «Opiniones» (docs/tareas/valoraciones-app.md), con el recordatorio del curso
// (docs/tareas/recordatorios.md, paso 6c; `reminder` es null hasta que el almacén emite).
// Sin estado: pinta CourseDetailState, CourseOpinionsState y CourseReminderState y avisa con las acciones. La pestaña elegida la
// guarda el destino (`selectedTab` + `onSelectTab`). Sin valores por defecto: una lambda olvidada compilaría
// y no haría nada. Las previews están en ScreenCourseDetailPreviews.kt.
@Composable
fun ScreenCourseDetail(
    state: CourseDetailState,
    actions: CourseDetailActions,
    selectedTab: DetailTab,
    onSelectTab: (DetailTab) -> Unit,
    opinions: CourseOpinionsState,
    opinionsActions: CourseOpinionsActions,
    reminder: CourseReminderState?,
    reminderActions: CourseReminderActions,
    modifier: Modifier = Modifier,
    isGuest: Boolean = false,
) {
    when (state) {
        // Descargando y problemas: las mismas pantallas que el camino (descargan el mismo curso).
        CourseDetailState.Loading -> CourseLoadingContent(onBack = actions.onBack, modifier = modifier)
        is CourseDetailState.Problem ->
            CourseProblemContent(state.problem, onRetry = actions.onRetry, onBack = actions.onBack, modifier = modifier)
        is CourseDetailState.Ready -> ReadyContent(
            state, actions, selectedTab, onSelectTab, opinions, opinionsActions,
            reminder, reminderActions, modifier, isGuest,
        )
    }
}

// Una sola LazyColumn: cabecera, pestañas fijas (stickyHeader) y el contenido de la pestaña elegida. Una
// LazyColumn dentro de un contenedor con scroll vertical rompe en ejecución, por eso no hay dos.
@Composable
private fun ReadyContent(
    state: CourseDetailState.Ready,
    actions: CourseDetailActions,
    selectedTab: DetailTab,
    onSelectTab: (DetailTab) -> Unit,
    opinions: CourseOpinionsState,
    opinionsActions: CourseOpinionsActions,
    reminder: CourseReminderState?,
    reminderActions: CourseReminderActions,
    modifier: Modifier,
    isGuest: Boolean,
) {
    val listState = rememberLazyListState()
    // derivedStateOf: solo recompone cuando el booleano cambia, no en cada fotograma del scroll.
    val showCompactBar by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        // La cabecera tintada llega hasta detrás de la barra de estado (statusBarsPadding en la
        // cabecera) y la barra inferior gestiona navigationBarsPadding().
        contentWindowInsets = WindowInsets(0),
        bottomBar = { DetailBottomBar(state, actions, isGuest) },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "header", contentType = "header") {
                CourseDetailHeader(
                    state = state,
                    rating = headerRatingOf(opinions.content),
                    onBack = actions.onBack,
                    onTogglePause = actions.onTogglePause,
                    onOpenUnenrollDialog = actions.onOpenUnenrollDialog,
                    // Tocar «★ 4,5 (18)» cambia de pestaña: no hace falta una lambda nueva en las acciones.
                    onOpenOpinions = { onSelectTab(DetailTab.OPINIONS) },
                )
            }
            stickyHeader(key = "tabs", contentType = "tabs") {
                DetailStickyHeader(
                    title = state.course.title,
                    showCompactBar = showCompactBar,
                    showMenu = state.enrolled,
                    paused = state.paused,
                    selected = selectedTab,
                    opinionsTotal = (opinions.content as? OpinionsContent.Ready)?.total,
                    onSelect = onSelectTab,
                    onBack = actions.onBack,
                    onTogglePause = actions.onTogglePause,
                    onOpenUnenrollDialog = actions.onOpenUnenrollDialog,
                )
            }
            when (selectedTab) {
                // En horizontal o en tablet no se estira: como mucho 560 dp, centrado.
                DetailTab.ABOUT -> item(key = "about", contentType = "about") {
                    CourseDetailBody(
                        state = state,
                        reminder = reminder,
                        reminderActions = reminderActions,
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                    )
                }
                DetailTab.OPINIONS -> opinionsTabItems(opinions, opinionsActions)
            }
        }
    }

    if (state.unenrollDialog !is UnenrollDialogState.Closed) {
        UnenrollCourseDialog(
            dialogState = state.unenrollDialog,
            onConfirm = actions.onConfirmUnenroll,
            onDismiss = actions.onDismissUnenrollDialog,
        )
    }
}

// Barra inferior fija con el botón principal («Inscribirse al curso» / «Inscribiendo…», «Ir al curso →»
// o, sin cuenta, «Inicia sesión para inscribirte»).
@Composable
private fun DetailBottomBar(
    state: CourseDetailState.Ready,
    actions: CourseDetailActions,
    isGuest: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                PrimaryButton(
                    text = ctaButtonText(state.enrolled, state.enrolling, isGuest).asString(),
                    onClick = if (!isGuest && state.enrolled) actions.onStart else actions.onEnroll,
                    enabled = isGuest || state.enrolled || !state.enrolling,
                    trailingIcon = R.drawable.ic_arrow_forward.takeIf { !isGuest && state.enrolled },
                    modifier = Modifier.widthIn(max = 520.dp),
                )
            }
        }
    }
}
