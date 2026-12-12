package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.account.initialsOf
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant

// Una opinión de la lista: avatar con iniciales, nombre, estrellas (si hay nota) con «hace…» y el texto.
// Recibe la antigüedad ya calculada (`RelativeAge`): aquí no hay fechas ni redondeos.
// - Sin nota (`stars == null`): sin fila de estrellas, solo «hace…».
// - Para TalkBack es un solo elemento: nombre, nota, antigüedad y texto (el avatar no se lee).
@Composable
fun OpinionItem(
    opinion: CourseOpinion,
    age: RelativeAge,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InitialsAvatar(
                initials = initialsOf(opinion.authorName),
                size = 36.dp,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                textStyle = MaterialTheme.typography.titleSmall,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = opinion.authorName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    opinion.stars?.let { stars ->
                        StarRow(
                            fills = StarFill.row(stars),
                            description = stars.starsDescription().asString(),
                            starSize = 16.dp,
                        )
                    }
                    Text(
                        text = age.text().asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = opinion.text.value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// --- Previews: datos de ejemplo ---

private val sampleDate = Instant.parse("2026-12-01T10:00:00Z")

private fun sampleOpinion(name: String, stars: Double?, text: String) = CourseOpinion(
    authorId = "u-$name",
    authorName = name,
    stars = stars?.let { StarRating.of(it) },
    text = (OpinionText.parse(text) as OpinionTextParse.Valid).text,
    createdAt = sampleDate,
    updatedAt = sampleDate,
)

private const val LONG_TEXT = "Un curso muy completo: empieza por lo básico y llega hasta caminos mínimos y " +
    "flujos máximos sin perder el hilo. Los ejemplos con grafos pequeños ayudan muchísimo a entender cada " +
    "paso antes de pasar al siguiente, y las pruebas de dominio obligan a repasar lo que no ha quedado claro."

@LightDarkPreviews
@Composable
private fun OpinionItemCasesPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                OpinionItem(
                    sampleOpinion("Laura Martín", 5.0, "Por fin entiendo Dijkstra. Ver el grafo paso a paso ayuda muchísimo."),
                    RelativeAge.Days(3),
                )
                OpinionItem(sampleOpinion("Carlos R.", 4.0, "Muy claro. Echo en falta algo más de práctica con DFS."), RelativeAge.Weeks(1))
                OpinionItem(sampleOpinion("Marta", 3.5, "Media estrella de nota y nombre de una sola palabra."), RelativeAge.Today)
                OpinionItem(sampleOpinion("Ana", null, "Opinión sin nota: solo aparece la antigüedad."), RelativeAge.Months(2))
                OpinionItem(sampleOpinion("Nombre de autor larguísimo que no cabe en una línea", 4.5, LONG_TEXT), RelativeAge.Years(1))
            }
        }
    }
}

// Los plurales, en dos previews para que quepan: «hoy», días y semanas (1 y varios)…
@LightDarkPreviews
@Composable
private fun OpinionItemShortAgesPreview() {
    AgesPreview(
        RelativeAge.Today,
        RelativeAge.Days(1), RelativeAge.Days(3),
        RelativeAge.Weeks(1), RelativeAge.Weeks(2),
    )
}

// … y meses y años (1 y varios).
@LightDarkPreviews
@Composable
private fun OpinionItemLongAgesPreview() {
    AgesPreview(
        RelativeAge.Months(1), RelativeAge.Months(5),
        RelativeAge.Years(1), RelativeAge.Years(2),
    )
}

@Composable
private fun AgesPreview(vararg ages: RelativeAge) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ages.forEach { age -> OpinionItem(sampleOpinion("Ana Ruiz", 4.0, "Texto corto."), age) }
            }
        }
    }
}
