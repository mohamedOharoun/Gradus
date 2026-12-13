package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.text.asString
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// La hoja «Valora el curso». Sigue el patrón de CourseReportSheet: `hideThen` baja la hoja con su animación y
// después avisa; `closing` evita avisar dos veces si llegan dos gestos seguidos.
//
// Mientras se publica (`open.sending`) no se puede cerrar por ningún camino:
// - gesto de bajar y toque en el fondo: `confirmValueChange` rechaza pasar a `Hidden`. Se lee con
//   `rememberUpdatedState` porque el estado de la hoja guarda esa lambda al crearse y, sin esto, se quedaría
//   con el primer valor de `sending`. Desplegarla (a `Expanded`) sí se permite.
// - botón atrás: `shouldDismissOnBackPress = false`.
// - Cancelar: deshabilitado. `onDismissRequest` tampoco hace nada.
// Eliminar la valoración usa el mismo bloqueo (`sending`); su diálogo se pinta fuera de la hoja mientras
// `open.confirmingRemoval` sea true.
//
// `visible = false` baja la hoja con su animación y después avisa con `onHidden` (así desaparece suave al
// publicar o al caducar la sesión, cuando es el ViewModel quien la cierra). Entonces sí se permite pasar a
// `Hidden` aunque `sending` siga en `true`: lo que se bloquea es el cierre del usuario, no el de la app.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseReviewSheet(
    courseTitle: String,
    open: CourseReviewSheetState.Open,
    actions: CourseReviewSheetActions,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
) {
    val currentSending by rememberUpdatedState(open.sending)
    val currentVisible by rememberUpdatedState(visible)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            target != SheetValue.Hidden || !currentSending || !currentVisible
        },
    )
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!visible) {
            sheetState.hide()
            onHidden()
        }
    }

    fun hideThen(action: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (scope.isActive) action() }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!currentSending) hideThen(actions.onCancel) },
        modifier = modifier,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !open.sending),
    ) {
        CourseReviewSheetContent(
            courseTitle = courseTitle,
            open = open,
            actions = actions.copy(onCancel = { hideThen(actions.onCancel) }),
        )
    }
    if (open.confirmingRemoval) {
        ReviewRemoveDialog(
            hasOpinion = open.hasSavedOpinion,
            onConfirm = actions.onRemoveConfirm,
            onDismiss = actions.onRemoveDismiss,
        )
    }
}

// Contenido separado de la ventana modal para poder previsualizarlo directo.
@Composable
fun CourseReviewSheetContent(
    courseTitle: String,
    open: CourseReviewSheetState.Open,
    actions: CourseReviewSheetActions,
    modifier: Modifier = Modifier,
) {
    val draft = open.draft
    val selected = draft.selected
    val banner = reviewBannerText(open.failure, open.partial, open.opinionRemoved)?.asString()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = reviewSheetTitle().asString(),
            // `titleLarge` (sans serif en negrita) como la captura; `headlineSmall` del tema lleva serifas.
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (courseTitle.isNotBlank()) {
            Text(
                text = courseTitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        ReviewStarPicker(selected = selected, onSelect = actions.onStars, enabled = !open.sending)
        // La etiqueta de la nota (o la pista si aún no hay) se anuncia al cambiar.
        Text(
            text = reviewLabelFor(selected).asString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = 8.dp)
                .heightIn(min = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(20.dp))
        ReviewOpinionField(
            text = draft.text,
            length = draft.textLength,
            error = reviewFieldError(draft.textError, open.failure),
            onTextChange = actions.onText,
            enabled = !open.sending,
        )
        if (banner != null) {
            Text(
                text = banner,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(16.dp))
        // Solo si ya hay una nota guardada (en la primera valoración no hay nada que eliminar).
        if (draft.initialRating != null) {
            ReviewRemoveButton(
                removing = open.removing,
                enabled = !open.sending,
                onClick = actions.onRemoveRequest,
                modifier = Modifier.align(Alignment.Start),
            )
            Spacer(Modifier.height(8.dp))
        }
        ReviewSheetButtons(
            canPublish = draft.canPublish,
            sending = open.sending,
            publishing = open.publishing,
            onPublish = actions.onPublish,
            onCancel = actions.onCancel,
        )
    }
}

@Composable
private fun ReviewSheetButtons(
    canPublish: Boolean,
    sending: Boolean,
    publishing: Boolean,
    onPublish: () -> Unit,
    onCancel: () -> Unit,
) {
    val publishingDescription = reviewPublishingDescription().asString()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = onCancel,
            enabled = !sending,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp),
        ) {
            Text(text = reviewCancelText().asString(), style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onPublish,
            enabled = canPublish && !sending,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 52.dp),
        ) {
            // Con `sending` Publicar está deshabilitado; el indicador («Publicando…») solo sale al publicar: al
            // eliminar, el indicador es el de ReviewRemoveButton.
            if (publishing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(20.dp)
                        .semantics {
                            contentDescription = publishingDescription
                            liveRegion = LiveRegionMode.Polite
                        },
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
            } else {
                Text(text = reviewPublishText().asString(), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
