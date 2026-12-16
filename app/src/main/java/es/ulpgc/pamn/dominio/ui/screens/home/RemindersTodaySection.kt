package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// «Recordatorios de hoy» (recordatorios.md, paso 7a): el título, «Te toca repasar 2 cursos.» y la tarjeta con
// una fila por curso, el más atrasado primero. Tocar una fila abre el camino del curso. Solo se pinta con
// cursos: HomeContent no la llama si no toca repasar ninguno.
@Composable
fun RemindersTodaySection(courses: List<HomeCourse>, onOpenCourse: (courseId: String) -> Unit, modifier: Modifier = Modifier) {
    HomeSection(stringResource(R.string.home_reminders_title), modifier) {
        Text(
            text = remindersCountText(courses.size).asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CoursesCard(courses, onOpenCourse)
    }
}

@LightDarkPreviews
@Composable
private fun RemindersTodaySectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            RemindersTodaySection(HomePreviewData.dueCourses, onOpenCourse = {}, modifier = Modifier.padding(16.dp))
        }
    }
}
