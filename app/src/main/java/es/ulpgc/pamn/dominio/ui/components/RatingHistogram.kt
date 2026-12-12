package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Las cinco barras del histograma, de la de 5 estrellas a la de 1: número, barra y recuento.
// Recibe las fracciones (0 a 1, de `RatingBars.fractions`) y los recuentos, ambos de la barra 5 a la 1.
// Cada barra se lee como una frase («5 estrellas: 12 votos») y no como dos números sueltos.
@Composable
fun RatingHistogram(
    fractions: List<Float>,
    counts: List<Int>,
    modifier: Modifier = Modifier,
) {
    require(fractions.size == StarFill.STARS && counts.size == StarFill.STARS) {
        "El histograma necesita ${StarFill.STARS} fracciones y ${StarFill.STARS} recuentos"
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        fractions.forEachIndexed { index, fraction ->
            HistogramBar(stars = StarFill.STARS - index, fraction = fraction, votes = counts[index])
        }
    }
}

@Composable
private fun HistogramBar(stars: Int, fraction: Float, votes: Int) {
    val description = histogramBarDescription(stars, votes).asString()
    val labelStyle = MaterialTheme.typography.bodyMedium
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stars.toString(), style = labelStyle, color = labelColor)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape),
            )
        }
        Text(
            text = votes.toString(),
            modifier = Modifier.widthIn(min = 24.dp),
            style = labelStyle,
            color = labelColor,
            textAlign = TextAlign.End,
        )
    }
}

@LightDarkPreviews
@Composable
private fun RatingHistogramPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                // La distribución del mockup: 12 · 4 · 1 · 1 · 0.
                RatingHistogram(
                    fractions = listOf(12f / 18, 4f / 18, 1f / 18, 1f / 18, 0f),
                    counts = listOf(12, 4, 1, 1, 0),
                )
                // Sin valoraciones: todo a 0.
                RatingHistogram(fractions = List(5) { 0f }, counts = List(5) { 0 })
                // Una barra llena: todos los votos en la misma nota.
                RatingHistogram(fractions = listOf(1f, 0f, 0f, 0f, 0f), counts = listOf(7, 0, 0, 0, 0))
            }
        }
    }
}
