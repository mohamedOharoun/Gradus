package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Lo que comparten todas las secciones de Inicio: un título de sección (con heading() para TalkBack) y,
// debajo, su contenido. Las secciones solo ponen el título y lo que va dentro (composición).
@Composable
fun HomeSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

// La tarjeta con una fila por curso (CourseProgressRow), separadas por una línea. Avisa con el id del curso
// tocado (state hoisting: la navegación la decide quien la usa).
@Composable
fun CoursesCard(courses: List<HomeCourse>, onOpenCourse: (courseId: String) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            courses.forEachIndexed { index, course ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CourseProgressRow(course, onClick = { onOpenCourse(course.course.id) })
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun HomeSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeSection(title = "Sección", modifier = Modifier.padding(16.dp)) {
                CoursesCard(HomePreviewData.courses, onOpenCourse = {})
            }
        }
    }
}
