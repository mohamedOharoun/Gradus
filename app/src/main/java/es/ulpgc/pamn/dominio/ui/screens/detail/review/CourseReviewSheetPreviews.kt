package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Previews de la hoja «Valora el curso», una por estado, en claro y en oscuro.

internal const val COURSE_TITLE = "Teoría de grafos para principiantes"
internal const val SAMPLE_TEXT = "Muy claro y bien organizado. Me ayudaría tener más ejercicios de DFS."

private fun draftWith(stars: Int? = null, text: String = ""): ReviewDraft =
    ReviewDraft.start(initialRating = null, initialOpinion = null, preselected = stars).withText(text)

@Composable
internal fun SheetPreview(open: CourseReviewSheetState.Open) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            CourseReviewSheetContent(
                courseTitle = COURSE_TITLE,
                open = open,
                actions = CourseReviewSheetActions.Empty,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

// Recién abierta desde «Editar» sin nada guardado: sin nota ni texto, Publicar desactivado.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetEmptyPreview() {
    SheetPreview(CourseReviewSheetState.Open(draftWith()))
}

// Como la captura: 4 estrellas y el texto de ejemplo (69 / 500).
@LightDarkPreviews
@Composable
private fun CourseReviewSheetFilledPreview() {
    SheetPreview(CourseReviewSheetState.Open(draftWith(stars = 4, text = SAMPLE_TEXT)))
}

@LightDarkPreviews
@Composable
private fun CourseReviewSheetSendingPreview() {
    SheetPreview(CourseReviewSheetState.Open(draftWith(stars = 4, text = SAMPLE_TEXT), sending = true))
}

// El servidor rechaza el texto: el motivo va bajo el campo y no hay aviso sobre los botones.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetFieldErrorPreview() {
    SheetPreview(
        CourseReviewSheetState.Open(
            draftWith(stars = 4, text = SAMPLE_TEXT),
            failure = ReviewFailure.OPINION_REJECTED,
        ),
    )
}

// La nota se guardó y la opinión no: aviso con la frase y el motivo.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetPartialPreview() {
    SheetPreview(
        CourseReviewSheetState.Open(
            draftWith(stars = 4, text = SAMPLE_TEXT),
            failure = ReviewFailure.UNREACHABLE,
            partial = PartialKind.RATING_SAVED,
        ),
    )
}

@LightDarkPreviews
@Composable
private fun CourseReviewSheetUnreachablePreview() {
    SheetPreview(
        CourseReviewSheetState.Open(draftWith(stars = 3), failure = ReviewFailure.UNREACHABLE),
    )
}

@LightDarkPreviews
@Composable
private fun CourseReviewSheetOwnCoursePreview() {
    SheetPreview(
        CourseReviewSheetState.Open(draftWith(stars = 5), failure = ReviewFailure.OWN_COURSE),
    )
}

@LightDarkPreviews
@Composable
private fun CourseReviewSheetNotEnrolledPreview() {
    SheetPreview(
        CourseReviewSheetState.Open(draftWith(stars = 4), failure = ReviewFailure.NOT_ENROLLED),
    )
}
