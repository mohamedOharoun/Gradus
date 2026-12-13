package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextError
import es.ulpgc.pamn.dominio.course.opinion.RatingLabel
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.ui.text.UiText

// Los textos de la hoja «Valora el curso», como funciones puras que devuelven UiText (se prueban en
// ReviewSheetTextsTest). Los componentes los resuelven al pintar.

fun reviewSheetTitle(): UiText = UiText.of(R.string.review_sheet_title)

// Debajo de las estrellas mientras no hay nota (con nota va su etiqueta).
fun reviewPickHint(): UiText = UiText.of(R.string.review_sheet_pick_hint)

// «Tu opinión» y «(opcional)» van aparte porque se pintan con distinto peso.
fun reviewOpinionLabel(): UiText = UiText.of(R.string.review_sheet_opinion_label)

fun reviewOpinionOptional(): UiText = UiText.of(R.string.review_sheet_opinion_optional)

fun reviewCancelText(): UiText = UiText.of(R.string.review_sheet_cancel)

fun reviewPublishText(): UiText = UiText.of(R.string.review_sheet_publish)

// Lo que lee TalkBack en el indicador del botón mientras se envía.
fun reviewPublishingDescription(): UiText = UiText.of(R.string.review_sheet_publishing)

// «Eliminar valoración»: el botón de la hoja, el indicador mientras se elimina y el diálogo de confirmación.
fun reviewRemoveText(): UiText = UiText.of(R.string.review_sheet_remove)

fun reviewRemovingDescription(): UiText = UiText.of(R.string.review_sheet_removing)

fun reviewRemoveTitle(): UiText = UiText.of(R.string.review_remove_title)

// Dice lo que se va a borrar de verdad: sin opinión guardada solo la nota.
fun reviewRemoveMessage(hasOpinion: Boolean): UiText =
    UiText.of(if (hasOpinion) R.string.review_remove_message else R.string.review_remove_message_rating_only)

fun reviewRemoveConfirmText(): UiText = UiText.of(R.string.review_remove_confirm)

fun RatingLabel.text(): UiText = when (this) {
    RatingLabel.VERY_BAD -> UiText.of(R.string.review_label_very_bad)
    RatingLabel.BAD -> UiText.of(R.string.review_label_bad)
    RatingLabel.OKAY -> UiText.of(R.string.review_label_okay)
    RatingLabel.GOOD -> UiText.of(R.string.review_label_good)
    RatingLabel.EXCELLENT -> UiText.of(R.string.review_label_excellent)
}

// Lo que va bajo las estrellas: la etiqueta de la nota elegida o, sin nota, la pista.
fun reviewLabelFor(selected: Int?): UiText =
    selected?.let { StarRating.fromWhole(it) }?.let { RatingLabel.from(it).text() } ?: reviewPickHint()

// «1 estrella» / «4 estrellas»: descripción de cada estrella de la hoja.
fun reviewStarDescription(stars: Int): UiText = UiText.plural(R.plurals.review_star_description, stars, stars)

// «69 / 500», el contador visible; y su versión hablada para TalkBack.
fun reviewCounterText(length: Int): UiText = UiText.of(R.string.review_counter, length, OpinionText.MAX_LENGTH)

fun reviewCounterDescription(length: Int): UiText =
    UiText.plural(R.plurals.review_counter_description, length, length, OpinionText.MAX_LENGTH)

fun OpinionTextError.text(): UiText = when (this) {
    OpinionTextError.EMPTY -> UiText.of(R.string.review_text_error_empty)
    OpinionTextError.TOO_LONG -> UiText.of(R.string.review_text_error_too_long, OpinionText.MAX_LENGTH)
    OpinionTextError.FORBIDDEN_CHARACTER -> UiText.of(R.string.review_text_error_forbidden)
}

// Los que ya tienen texto en la app (curso inexistente, sin red, servidor) se reutilizan. `SESSION_EXPIRED`
// nunca llega a pintarse (el ViewModel cierra la hoja), pero la función es total.
fun ReviewFailure.text(): UiText = when (this) {
    ReviewFailure.RATING_REJECTED -> UiText.of(R.string.review_failure_rating_rejected)
    ReviewFailure.OPINION_REJECTED -> UiText.of(R.string.review_failure_opinion_rejected)
    ReviewFailure.OWN_COURSE -> UiText.of(R.string.review_failure_own_course)
    ReviewFailure.NOT_ENROLLED -> UiText.of(R.string.review_failure_not_enrolled)
    ReviewFailure.COURSE_NOT_FOUND -> UiText.of(R.string.opinions_not_found)
    ReviewFailure.UNREACHABLE -> UiText.of(R.string.error_unreachable)
    ReviewFailure.SERVER_FAILURE, ReviewFailure.SESSION_EXPIRED -> UiText.of(R.string.error_server_failure)
}

// Error bajo el campo: el de validación local manda; si no, el rechazo del servidor a la opinión.
fun reviewFieldError(textError: OpinionTextError?, failure: ReviewFailure?): UiText? = when {
    textError != null -> textError.text()
    failure == ReviewFailure.OPINION_REJECTED -> failure.text()
    else -> null
}

// Aviso sobre los botones. El rechazo de la opinión se explica bajo el campo, no aquí: sin parcial no hay
// aviso, y con `RATING_SAVED` solo va la frase (sin repetir el motivo). Con otro motivo, la frase lleva el motivo.
// `OPINION_DELETED` (eliminar a medias: la opinión se borró y la nota no) siempre lleva el motivo.
fun reviewBannerText(failure: ReviewFailure?, partial: PartialKind?): UiText? = when {
    failure == null -> null
    else -> when (partial) {
        PartialKind.OPINION_DELETED -> UiText.of(R.string.review_removed_partial_with_reason, failure.text())
        PartialKind.RATING_SAVED ->
            if (failure == ReviewFailure.OPINION_REJECTED) {
                UiText.of(R.string.review_partial_saved)
            } else {
                UiText.of(R.string.review_partial_with_reason, failure.text())
            }
        null -> if (failure == ReviewFailure.OPINION_REJECTED) null else failure.text()
    }
}
