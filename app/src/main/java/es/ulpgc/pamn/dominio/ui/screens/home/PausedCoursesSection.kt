package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// «Cursos pausados» (recordatorios.md, D6 y paso 7a): el título y la tarjeta con una fila por curso. Las filas
// no llevan PausedBadge: el título de la sección ya lo dice. Tocar una fila abre la ficha del curso, donde
// está «Reanudar curso» (la navegación la decide quien la usa).
@Composable
fun PausedCoursesSection(courses: List<HomeCourse>, onOpenCourse: (courseId: String) -> Unit, modifier: Modifier = Modifier) {
    HomeSection(stringResource(R.string.home_paused_title), modifier) {
        CoursesCard(courses, onOpenCourse)
    }
}

@LightDarkPreviews
@Composable
private fun PausedCoursesSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            PausedCoursesSection(HomePreviewData.pausedCourses, onOpenCourse = {}, modifier = Modifier.padding(16.dp))
        }
    }
}
