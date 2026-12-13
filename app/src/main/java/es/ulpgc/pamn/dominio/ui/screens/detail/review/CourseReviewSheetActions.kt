package es.ulpgc.pamn.dominio.ui.screens.detail.review

// Lo que la hoja «Valora el curso» avisa hacia fuera (objeto de parámetros, como CourseOpinionsActions).
// Sin valores por defecto: una lambda olvidada compilaría y no haría nada. Para las previews hay `Empty`.
// Eliminar la valoración son tres avisos: pedirlo (abre el diálogo), cancelar el diálogo y confirmarlo.
data class CourseReviewSheetActions(
    val onStars: (stars: Int) -> Unit,
    val onText: (raw: String) -> Unit,
    val onPublish: () -> Unit,
    val onCancel: () -> Unit,
    val onRemoveRequest: () -> Unit,
    val onRemoveDismiss: () -> Unit,
    val onRemoveConfirm: () -> Unit,
) {
    companion object {
        val Empty = CourseReviewSheetActions(
            onStars = {},
            onText = {},
            onPublish = {},
            onCancel = {},
            onRemoveRequest = {},
            onRemoveDismiss = {},
            onRemoveConfirm = {},
        )
    }
}
