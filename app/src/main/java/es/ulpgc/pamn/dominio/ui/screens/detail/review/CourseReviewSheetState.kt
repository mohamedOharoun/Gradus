package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure

// Lo que la ficha necesita saber de la hoja «Valora el curso». El título del curso no va aquí: lo pasa la pantalla.
sealed interface CourseReviewSheetState {

    data object Closed : CourseReviewSheetState

    // `draft`: lo que se está escribiendo (lógica de sharedLogic). `sending`: hay un envío en vuelo (la hoja
    // no se cierra y no se edita). `failure`: por qué falló el último envío, hasta que se edite algo.
    // `partial`: la nota se guardó pero la opinión no (el aviso lo pide junto a `failure`).
    // Eliminar la valoración:
    // - `confirmingRemoval`: el diálogo «¿Eliminar tu valoración?» está abierto. Vive aquí y no en un
    //   `remember` para sobrevivir al giro de pantalla.
    // - `removing`: el envío en vuelo es una eliminación (siempre va con `sending`); decide en qué botón se pinta
    //   el indicador.
    // - `opinionRemoved`: la opinión se borró pero la nota no (el aviso lo pide junto a `failure`).
    data class Open(
        val draft: ReviewDraft,
        val sending: Boolean = false,
        val failure: ReviewFailure? = null,
        val partial: Boolean = false,
        val confirmingRemoval: Boolean = false,
        val removing: Boolean = false,
        val opinionRemoved: Boolean = false,
    ) : CourseReviewSheetState {
        // Hay una opinión guardada en el servidor (no el texto escrito). Decide si eliminar borra también la
        // opinión y qué dice el diálogo. Tras un parcial (`withDeletedOpinion`) pasa a `false`.
        val hasSavedOpinion: Boolean get() = draft.initialOpinion != null

        // El envío en vuelo es una publicación (no una eliminación): solo entonces Publicar muestra su indicador.
        val publishing: Boolean get() = sending && !removing
    }
}
