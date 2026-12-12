package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure

// Lo que la ficha necesita saber de la hoja «Valora el curso». El título del curso no va aquí: lo pasa la pantalla.
sealed interface CourseReviewSheetState {

    data object Closed : CourseReviewSheetState

    // `draft`: lo que se está escribiendo (lógica de sharedLogic). `sending`: hay un envío en vuelo (la hoja
    // no se cierra y no se edita). `failure`: por qué falló el último envío, hasta que se edite algo.
    // `partial`: la nota se guardó pero la opinión no (el aviso lo pide junto a `failure`).
    data class Open(
        val draft: ReviewDraft,
        val sending: Boolean = false,
        val failure: ReviewFailure? = null,
        val partial: Boolean = false,
    ) : CourseReviewSheetState
}
