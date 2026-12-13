package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextError
import es.ulpgc.pamn.dominio.course.opinion.RatingLabel
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Los textos de la hoja «Valora el curso» (funciones puras, sin Compose). `UiText` es un valor comparable:
// se comprueba qué recurso y qué argumentos lleva cada caso.
class ReviewSheetTextsTest {

    // --- Etiquetas de nota (D2) ---

    @Test
    fun every_rating_label_has_its_own_text() {
        assertEquals(UiText.of(R.string.review_label_very_bad), RatingLabel.VERY_BAD.text())
        assertEquals(UiText.of(R.string.review_label_bad), RatingLabel.BAD.text())
        assertEquals(UiText.of(R.string.review_label_okay), RatingLabel.OKAY.text())
        assertEquals(UiText.of(R.string.review_label_good), RatingLabel.GOOD.text())
        assertEquals(UiText.of(R.string.review_label_excellent), RatingLabel.EXCELLENT.text())
    }

    @Test
    fun label_under_the_stars_is_the_pick_hint_without_a_rating() {
        assertEquals(reviewPickHint(), reviewLabelFor(selected = null))
    }

    @Test
    fun label_under_the_stars_follows_the_selected_whole_stars() {
        assertEquals(RatingLabel.VERY_BAD.text(), reviewLabelFor(1))
        assertEquals(RatingLabel.BAD.text(), reviewLabelFor(2))
        assertEquals(RatingLabel.OKAY.text(), reviewLabelFor(3))
        assertEquals(RatingLabel.GOOD.text(), reviewLabelFor(4))
        assertEquals(RatingLabel.EXCELLENT.text(), reviewLabelFor(5))
    }

    @Test
    fun label_under_the_stars_is_the_pick_hint_for_a_number_that_is_not_a_star() {
        assertEquals(reviewPickHint(), reviewLabelFor(0))
        assertEquals(reviewPickHint(), reviewLabelFor(6))
    }

    @Test
    fun rating_labels_are_all_different() {
        assertEquals(RatingLabel.entries.size, RatingLabel.entries.map { it.text() }.toSet().size)
    }

    // --- Estrellas y contador ---

    @Test
    fun star_description_is_a_plural_on_the_number_of_stars() {
        assertEquals(UiText.plural(R.plurals.review_star_description, 1, 1), reviewStarDescription(1))
        assertEquals(UiText.plural(R.plurals.review_star_description, 4, 4), reviewStarDescription(4))
    }

    @Test
    fun counter_shows_the_length_over_the_maximum() {
        assertEquals(UiText.of(R.string.review_counter, 69, 500), reviewCounterText(69))
        assertEquals(UiText.of(R.string.review_counter, 0, 500), reviewCounterText(0))
    }

    @Test
    fun counter_description_is_a_plural_on_the_length() {
        assertEquals(UiText.plural(R.plurals.review_counter_description, 1, 1, 500), reviewCounterDescription(1))
        assertEquals(UiText.plural(R.plurals.review_counter_description, 0, 0, 500), reviewCounterDescription(0))
    }

    // --- Errores del campo ---

    @Test
    fun every_opinion_text_error_has_its_own_text() {
        assertEquals(UiText.of(R.string.review_text_error_empty), OpinionTextError.EMPTY.text())
        assertEquals(UiText.of(R.string.review_text_error_too_long, 500), OpinionTextError.TOO_LONG.text())
        assertEquals(UiText.of(R.string.review_text_error_forbidden), OpinionTextError.FORBIDDEN_CHARACTER.text())
    }

    // --- Fallos de la publicación ---

    @Test
    fun own_failures_have_their_own_text() {
        assertEquals(UiText.of(R.string.review_failure_rating_rejected), ReviewFailure.RATING_REJECTED.text())
        assertEquals(UiText.of(R.string.review_failure_opinion_rejected), ReviewFailure.OPINION_REJECTED.text())
        assertEquals(UiText.of(R.string.review_failure_own_course), ReviewFailure.OWN_COURSE.text())
    }

    @Test
    fun not_enrolled_has_its_own_text() {
        assertEquals(UiText.of(R.string.review_failure_not_enrolled), ReviewFailure.NOT_ENROLLED.text())
    }

    // Sin parcial va el texto solo; con parcial, la frase de la nota guardada con el motivo detrás.
    @Test
    fun banner_shows_not_enrolled_alone_or_after_the_partial_sentence() {
        assertEquals(
            ReviewFailure.NOT_ENROLLED.text(),
            reviewBannerText(ReviewFailure.NOT_ENROLLED, partial = null),
        )
        assertEquals(
            UiText.of(R.string.review_partial_with_reason, ReviewFailure.NOT_ENROLLED.text()),
            reviewBannerText(ReviewFailure.NOT_ENROLLED, partial = PartialKind.RATING_SAVED),
        )
    }

    @Test
    fun existing_texts_are_reused_for_missing_course_no_network_and_server() {
        assertEquals(UiText.of(R.string.opinions_not_found), ReviewFailure.COURSE_NOT_FOUND.text())
        assertEquals(UiText.of(R.string.error_unreachable), ReviewFailure.UNREACHABLE.text())
        assertEquals(UiText.of(R.string.error_server_failure), ReviewFailure.SERVER_FAILURE.text())
    }

    @Test
    fun session_expired_is_never_shown_but_still_has_a_text() {
        assertEquals(UiText.of(R.string.error_server_failure), ReviewFailure.SESSION_EXPIRED.text())
    }

    // --- Error bajo el campo ---

    @Test
    fun field_error_is_null_without_text_error_or_failure() {
        assertNull(reviewFieldError(textError = null, failure = null))
    }

    @Test
    fun field_error_shows_the_local_text_error() {
        assertEquals(
            OpinionTextError.FORBIDDEN_CHARACTER.text(),
            reviewFieldError(OpinionTextError.FORBIDDEN_CHARACTER, failure = null),
        )
    }

    @Test
    fun field_error_shows_the_server_rejection_of_the_opinion() {
        assertEquals(
            ReviewFailure.OPINION_REJECTED.text(),
            reviewFieldError(textError = null, failure = ReviewFailure.OPINION_REJECTED),
        )
    }

    @Test
    fun field_error_ignores_failures_that_are_not_about_the_text() {
        ReviewFailure.entries.filter { it != ReviewFailure.OPINION_REJECTED }.forEach { failure ->
            assertNull("$failure", reviewFieldError(textError = null, failure = failure))
        }
    }

    @Test
    fun field_error_prefers_the_local_text_error_over_the_server_rejection() {
        assertEquals(
            OpinionTextError.TOO_LONG.text(),
            reviewFieldError(OpinionTextError.TOO_LONG, ReviewFailure.OPINION_REJECTED),
        )
    }

    // --- Aviso sobre los botones ---

    @Test
    fun banner_is_null_without_failure() {
        assertNull(reviewBannerText(failure = null, partial = null))
    }

    @Test
    fun banner_is_null_without_failure_even_if_partial() {
        assertNull(reviewBannerText(failure = null, partial = PartialKind.RATING_SAVED))
    }

    @Test
    fun banner_shows_the_failure_text() {
        assertEquals(
            ReviewFailure.UNREACHABLE.text(),
            reviewBannerText(ReviewFailure.UNREACHABLE, partial = null),
        )
        assertEquals(
            ReviewFailure.OWN_COURSE.text(),
            reviewBannerText(ReviewFailure.OWN_COURSE, partial = null),
        )
    }

    @Test
    fun banner_leaves_the_opinion_rejection_to_the_field() {
        assertNull(reviewBannerText(ReviewFailure.OPINION_REJECTED, partial = null))
    }

    @Test
    fun partial_banner_with_opinion_rejection_is_only_the_sentence() {
        assertEquals(
            UiText.of(R.string.review_partial_saved),
            reviewBannerText(ReviewFailure.OPINION_REJECTED, partial = PartialKind.RATING_SAVED),
        )
    }

    @Test
    fun partial_banner_with_another_reason_adds_the_reason() {
        assertEquals(
            UiText.of(R.string.review_partial_with_reason, ReviewFailure.UNREACHABLE.text()),
            reviewBannerText(ReviewFailure.UNREACHABLE, partial = PartialKind.RATING_SAVED),
        )
        assertEquals(
            UiText.of(R.string.review_partial_with_reason, ReviewFailure.SERVER_FAILURE.text()),
            reviewBannerText(ReviewFailure.SERVER_FAILURE, partial = PartialKind.RATING_SAVED),
        )
    }

    @Test
    fun partial_banner_is_different_from_the_plain_failure() {
        assertNotEquals(
            reviewBannerText(ReviewFailure.UNREACHABLE, partial = null),
            reviewBannerText(ReviewFailure.UNREACHABLE, partial = PartialKind.RATING_SAVED),
        )
    }

    // --- Eliminar valoración ---

    @Test
    fun remove_texts_point_to_their_resources() {
        assertEquals(UiText.of(R.string.review_sheet_remove), reviewRemoveText())
        assertEquals(UiText.of(R.string.review_sheet_removing), reviewRemovingDescription())
        assertEquals(UiText.of(R.string.review_remove_title), reviewRemoveTitle())
        assertEquals(UiText.of(R.string.review_remove_confirm), reviewRemoveConfirmText())
    }

    @Test
    fun remove_message_names_the_rating_and_the_opinion_when_there_is_an_opinion() {
        assertEquals(UiText.of(R.string.review_remove_message), reviewRemoveMessage(hasOpinion = true))
    }

    @Test
    fun remove_message_names_only_the_rating_without_a_saved_opinion() {
        assertEquals(UiText.of(R.string.review_remove_message_rating_only), reviewRemoveMessage(hasOpinion = false))
    }

    @Test
    fun remove_message_changes_with_the_opinion() {
        assertNotEquals(reviewRemoveMessage(hasOpinion = true), reviewRemoveMessage(hasOpinion = false))
    }

    @Test
    fun removal_banner_is_the_sentence_with_the_reason() {
        assertEquals(
            UiText.of(R.string.review_removed_partial_with_reason, ReviewFailure.UNREACHABLE.text()),
            reviewBannerText(ReviewFailure.UNREACHABLE, partial = PartialKind.OPINION_DELETED),
        )
        assertEquals(
            UiText.of(R.string.review_removed_partial_with_reason, ReviewFailure.SERVER_FAILURE.text()),
            reviewBannerText(ReviewFailure.SERVER_FAILURE, partial = PartialKind.OPINION_DELETED),
        )
    }

    @Test
    fun removal_banner_is_null_without_failure() {
        assertNull(reviewBannerText(failure = null, partial = PartialKind.OPINION_DELETED))
    }

    @Test
    fun removal_banner_is_different_from_the_plain_failure_and_the_publication_notice() {
        val removal = reviewBannerText(ReviewFailure.UNREACHABLE, partial = PartialKind.OPINION_DELETED)
        assertNotEquals(reviewBannerText(ReviewFailure.UNREACHABLE, partial = null), removal)
        assertNotEquals(reviewBannerText(ReviewFailure.UNREACHABLE, partial = PartialKind.RATING_SAVED), removal)
    }

    @Test
    fun the_same_failure_gives_a_different_notice_for_each_partial_kind() {
        val failure = ReviewFailure.UNREACHABLE
        assertEquals(
            UiText.of(R.string.review_partial_with_reason, failure.text()),
            reviewBannerText(failure, PartialKind.RATING_SAVED),
        )
        assertEquals(
            UiText.of(R.string.review_removed_partial_with_reason, failure.text()),
            reviewBannerText(failure, PartialKind.OPINION_DELETED),
        )
        assertEquals(failure.text(), reviewBannerText(failure, null))
    }

    // --- Textos fijos ---

    @Test
    fun fixed_texts_point_to_their_resources() {
        assertEquals(UiText.of(R.string.review_sheet_title), reviewSheetTitle())
        assertEquals(UiText.of(R.string.review_sheet_pick_hint), reviewPickHint())
        assertEquals(UiText.of(R.string.review_sheet_opinion_label), reviewOpinionLabel())
        assertEquals(UiText.of(R.string.review_sheet_opinion_optional), reviewOpinionOptional())
        assertEquals(UiText.of(R.string.review_sheet_cancel), reviewCancelText())
        assertEquals(UiText.of(R.string.review_sheet_publish), reviewPublishText())
        assertEquals(UiText.of(R.string.review_sheet_publishing), reviewPublishingDescription())
    }
}
