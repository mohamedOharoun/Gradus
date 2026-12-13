package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import es.ulpgc.pamn.dominio.ui.text.asString

// Confirmación de «Eliminar valoración» (acción irreversible). No guarda estado: está abierto mientras
// `CourseReviewSheetState.Open.confirmingRemoval` sea true (así sobrevive al giro). `hasOpinion` decide si el
// mensaje habla también de la opinión o solo de la nota.
@Composable
fun ReviewRemoveDialog(
    hasOpinion: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(text = reviewRemoveTitle().asString()) },
        text = { Text(text = reviewRemoveMessage(hasOpinion).asString()) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(text = reviewRemoveConfirmText().asString())
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = reviewCancelText().asString())
            }
        },
    )
}
