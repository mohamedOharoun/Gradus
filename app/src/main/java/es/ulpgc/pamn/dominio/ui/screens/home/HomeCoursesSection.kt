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

// «Tus cursos» (Figma «Inicio»): el título de la sección y una tarjeta con una fila por curso, separadas
// por una línea. Sin «Ver todos» (decisión B): salen todos. Avisa con el id del curso tocado
// (state hoisting: la navegación la decide quien la usa).
@Composable
fun HomeCoursesSection(courses: List<HomeCourse>, onOpenCourse: (courseId: String) -> Unit, modifier: Modifier = Modifier) {
    HomeSection(stringResource(R.string.home_your_courses), modifier) {
        CoursesCard(courses, onOpenCourse)
    }
}

@LightDarkPreviews
@Composable
private fun HomeCoursesSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeCoursesSection(HomePreviewData.courses, onOpenCourse = {}, modifier = Modifier.padding(16.dp))
        }
    }
}
