package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.runtime.Composable
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.time.LocalDate

// Las previews de Inicio con las secciones del paso 7a. Aparte de ScreenHome.kt para que ese fichero no crezca.
private val previewDay = LocalDate.of(2026, 10, 28)

// Recordatorios, Continúa y Cursos pausados a la vez (con pocos cursos, para que quepa en el recorte).
@LightDarkPreviews
@Composable
private fun ScreenHomeWithRemindersAndPausedPreview() {
    GradusTheme {
        ScreenHome(
            state = HomeScreenState.Ready(
                HomeUiState("Nombre", "NM", HomePreviewData.previewSummary, dueCourses = HomePreviewData.previewDueCourses),
            ),
            today = previewDay,
            actions = HomeActions(),
        )
    }
}

// Todos los cursos pausados: ni «Continúa» ni «Tus cursos», pero tampoco el aviso de «sin cursos».
@LightDarkPreviews
@Composable
private fun ScreenHomeOnlyPausedPreview() {
    GradusTheme {
        ScreenHome(
            state = HomeScreenState.Ready(HomeUiState("Nombre", "NM", HomePreviewData.allPausedSummary)),
            today = previewDay,
            actions = HomeActions(),
        )
    }
}
