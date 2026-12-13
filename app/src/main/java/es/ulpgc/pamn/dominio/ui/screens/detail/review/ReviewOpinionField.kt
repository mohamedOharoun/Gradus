package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.UiText
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// «Tu opinión (opcional)», el campo de texto con su contador «69 / 500» y, si lo hay, su error. El texto llega
// ya recortado (ReviewDraft.withText), así que el contador nunca pasa del máximo. Sin estado propio.
@Composable
fun ReviewOpinionField(
    text: String,
    length: Int,
    error: UiText?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val label = reviewOpinionLabel().asString()
    val optional = reviewOpinionOptional().asString()
    val errorText = error?.asString()
    val counter = reviewCounterText(length).asString()
    val counterDescription = reviewCounterDescription(length).asString()
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(label) }
                append(" ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(optional) }
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            // Sin `contentDescription` ni `supportingText`: en un campo editable, la descripción (o la de un
            // hijo, que se fusiona con el campo) puede sustituir al texto escrito en TalkBack. Por eso el error
            // y el contador van en una fila aparte, debajo, y no dentro del campo.
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 124.dp),
            enabled = enabled,
            // Da nombre al campo VACÍO («Tu opinión»): el placeholder se fusiona con el campo y TalkBack lo lee;
            // en cuanto hay texto desaparece y no tapa lo escrito (a diferencia de un `contentDescription`).
            placeholder = { Text(label) },
            isError = errorText != null,
            shape = RoundedCornerShape(16.dp),
            minLines = 4,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = counter,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = counterDescription },
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun ReviewOpinionFieldPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ReviewOpinionField(text = "", length = 0, error = null, onTextChange = {})
                ReviewOpinionField(
                    text = "Muy claro y bien organizado.",
                    length = 28,
                    error = reviewFieldError(null, ReviewFailure.OPINION_REJECTED),
                    onTextChange = {},
                )
            }
        }
    }
}
