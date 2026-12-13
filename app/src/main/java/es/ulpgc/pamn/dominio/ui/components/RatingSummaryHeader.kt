package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// La cabecera del resumen: media grande, estrellas y «N valoraciones». El histograma va aparte
// (el paso 8 los junta en una fila).
// - `average == null` (nadie ha valorado): sin número, cinco estrellas vacías y «Sin valoraciones todavía».
// - Para TalkBack es un solo elemento: «4,5 de 5 estrellas, 18 valoraciones». El número grande no se lee
//   porque la descripción de las estrellas ya lo dice.
@Composable
fun RatingSummaryHeader(
    average: VisibleAverage?,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (average != null) {
            Text(
                text = average.valueText().asString(),
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 48.sp, lineHeight = 52.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        StarRow(
            fills = average?.starFill ?: StarFill.row(0),
            description = average?.starsDescription()?.asString(),
            starSize = 16.dp,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Text(
            text = (if (average == null) noRatingsText() else ratingsCountText(count)).asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@LightDarkPreviews
@Composable
private fun RatingSummaryHeaderPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    RatingSummaryHeader(average = VisibleAverage.of(4.5), count = 18)
                    RatingSummaryHeader(average = VisibleAverage.of(0.5), count = 1)
                    RatingSummaryHeader(average = VisibleAverage.of(5.0), count = 3)
                    RatingSummaryHeader(average = null, count = 0)
                }
            }
        }
    }
}

// Cómo quedará en el paso 8: cabecera e histograma en la misma fila (como en la captura).
@LightDarkPreviews
@Composable
private fun RatingSummaryWithHistogramPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                RatingSummaryHeader(average = VisibleAverage.of(4.5), count = 18, modifier = Modifier.width(112.dp))
                RatingHistogram(
                    fractions = listOf(12f / 18, 4f / 18, 1f / 18, 1f / 18, 0f),
                    counts = listOf(12, 4, 1, 1, 0),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
