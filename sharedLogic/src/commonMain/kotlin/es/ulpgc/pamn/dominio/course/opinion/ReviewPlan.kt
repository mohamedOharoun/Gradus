package es.ulpgc.pamn.dominio.course.opinion

// Lo que hay que enviar al publicar la hoja «Valora el curso» (patrón Command): lo decide ReviewDraft.plan()
// y lo ejecuta SubmitCourseReview, en este orden: la nota (si la trae) y después la opinión.
// `rate` es null si la nota no ha cambiado (D3: no se envía lo que no ha cambiado).
data class ReviewPlan(
    val rate: StarRating?,
    val opinion: OpinionAction,
)

// Qué hacer con la opinión de texto al publicar.
sealed interface OpinionAction {
    // No ha cambiado (o no hay ni había texto): no se llama al servidor.
    data object Keep : OpinionAction

    // Texto nuevo o editado: PUT opinions/me.
    data class Save(val text: OpinionText) : OpinionAction

    // Se ha vaciado el texto de una opinión que existía: DELETE opinions/me.
    data object Delete : OpinionAction
}
