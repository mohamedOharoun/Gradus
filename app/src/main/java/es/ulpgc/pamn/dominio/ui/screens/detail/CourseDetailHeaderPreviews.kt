// Previews de CourseDetailHeader en claro y en oscuro para sus distintos estados.
package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.data.demoCourse
import es.ulpgc.pamn.dominio.data.demoMastered
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

private val previewPublishedCourse = demoCourse.copy(
    publication = Publication(Author("u1", "Ana Ruiz"), version = 3, publishedAt = "2026-10-03T08:35:00Z"),
)

@LightDarkPreviews
@Composable
private fun CourseDetailHeaderUnenrolledPreview() {
    GradusTheme {
        CourseDetailHeader(
            state = CourseDetailState.Ready(previewPublishedCourse, enrolled = false),
            rating = null,
            onBack = {},
            onTogglePause = {},
            onOpenUnenrollDialog = {},
            onOpenOpinions = {},
        )
    }
}

// Con la línea «★ 4,5 (18)»: sin inscribir (debajo del autor) e inscrito (junto a «Publicado en…»).
@LightDarkPreviews
@Composable
private fun CourseDetailHeaderWithRatingPreview() {
    val rating = HeaderRating(VisibleAverage.of(4.5)!!, count = 18)
    GradusTheme {
        Column {
            CourseDetailHeader(
                state = CourseDetailState.Ready(previewPublishedCourse, enrolled = false),
                rating = rating,
                onBack = {},
                onTogglePause = {},
                onOpenUnenrollDialog = {},
                onOpenOpinions = {},
            )
            CourseDetailHeader(
                state = CourseDetailState.Ready(previewPublishedCourse, mastered = demoMastered, enrolled = true),
                rating = rating,
                onBack = {},
                onTogglePause = {},
                onOpenUnenrollDialog = {},
                onOpenOpinions = {},
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun CourseDetailHeaderEnrolledPreview() {
    GradusTheme {
        CourseDetailHeader(
            state = CourseDetailState.Ready(
                course = previewPublishedCourse,
                mastered = demoMastered,
                enrolled = true,
            ),
            rating = null,
            onBack = {},
            onTogglePause = {},
            onOpenUnenrollDialog = {},
            onOpenOpinions = {},
        )
    }
}

// Todos los módulos dominados: la barra se sustituye por el distintivo «Completado».
@LightDarkPreviews
@Composable
private fun CourseDetailHeaderCompletedPreview() {
    val rating = HeaderRating(VisibleAverage.of(4.5)!!, count = 18)
    GradusTheme {
        CourseDetailHeader(
            state = CourseDetailState.Ready(
                course = previewPublishedCourse,
                mastered = previewPublishedCourse.modules.map { it.id }.toSet(),
                enrolled = true,
            ),
            rating = rating,
            onBack = {},
            onTogglePause = {},
            onOpenUnenrollDialog = {},
            onOpenOpinions = {},
        )
    }
}

// Inscrito y pausado: el badge «Pausado» sale debajo del autor y la nota.
@LightDarkPreviews
@Composable
private fun CourseDetailHeaderPausedPreview() {
    val rating = HeaderRating(VisibleAverage.of(4.5)!!, count = 18)
    GradusTheme {
        CourseDetailHeader(
            state = CourseDetailState.Ready(
                course = previewPublishedCourse,
                mastered = demoMastered,
                enrolled = true,
                paused = true,
            ),
            rating = rating,
            onBack = {},
            onTogglePause = {},
            onOpenUnenrollDialog = {},
            onOpenOpinions = {},
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseDetailHeaderNoPublicationPreview() {
    GradusTheme {
        CourseDetailHeader(
            state = CourseDetailState.Ready(demoCourse, enrolled = false),
            rating = null,
            onBack = {},
            onTogglePause = {},
            onOpenUnenrollDialog = {},
            onOpenOpinions = {},
        )
    }
}
