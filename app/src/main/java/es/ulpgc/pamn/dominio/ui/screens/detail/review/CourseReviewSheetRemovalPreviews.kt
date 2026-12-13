package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.runtime.Composable
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant

// Previews de «Eliminar valoración» en la hoja «Valora el curso», en claro y en oscuro. Usan `SheetPreview`
// de CourseReviewSheetPreviews.kt. En la primera valoración no hay botón: lo cubre CourseReviewSheetFilledPreview.

// Una valoración ya guardada: 4 estrellas y, si se pide, la opinión de ejemplo.
private fun savedDraft(withOpinion: Boolean = true): ReviewDraft {
    val text = (OpinionText.parse(SAMPLE_TEXT) as OpinionTextParse.Valid).text
    val savedAt = Instant.parse("2026-12-12T12:00:00Z")
    return ReviewDraft.start(
        initialRating = requireNotNull(StarRating.fromWhole(4)),
        initialOpinion = if (withOpinion) OwnOpinion(text, savedAt, savedAt) else null,
        preselected = null,
    )
}

// Hay nota guardada: aparece «Eliminar valoración» encima de Cancelar y Publicar.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetRemoveButtonPreview() {
    SheetPreview(CourseReviewSheetState.Open(savedDraft()))
}

// Eliminando: indicador en el botón, y Cancelar y Publicar deshabilitados.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetRemovingPreview() {
    SheetPreview(CourseReviewSheetState.Open(savedDraft(), sending = true, removing = true))
}

// La opinión se borró y la nota no: aviso con la frase y el motivo; el borrador ya no tiene opinión.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetRemovalPartialPreview() {
    SheetPreview(
        CourseReviewSheetState.Open(
            draft = savedDraft().withDeletedOpinion(),
            failure = ReviewFailure.UNREACHABLE,
            partial = PartialKind.OPINION_DELETED,
        ),
    )
}

// Un fallo al eliminar sin borrar nada: el aviso es el motivo solo.
@LightDarkPreviews
@Composable
private fun CourseReviewSheetRemovalFailedPreview() {
    SheetPreview(CourseReviewSheetState.Open(savedDraft(), failure = ReviewFailure.SERVER_FAILURE))
}

// Diálogo con opinión guardada: habla de la nota y de la opinión.
@LightDarkPreviews
@Composable
private fun ReviewRemoveDialogPreview() {
    GradusTheme {
        ReviewRemoveDialog(hasOpinion = true, onConfirm = {}, onDismiss = {})
    }
}

// Diálogo sin opinión guardada: solo habla de la nota.
@LightDarkPreviews
@Composable
private fun ReviewRemoveDialogRatingOnlyPreview() {
    GradusTheme {
        ReviewRemoveDialog(hasOpinion = false, onConfirm = {}, onDismiss = {})
    }
}
