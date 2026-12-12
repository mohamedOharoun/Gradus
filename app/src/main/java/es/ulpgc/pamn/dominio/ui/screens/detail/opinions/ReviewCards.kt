package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.ui.components.StarRow
import es.ulpgc.pamn.dominio.ui.components.starsDescription
import es.ulpgc.pamn.dominio.ui.text.asString

// Las tres tarjetas que se pintan sobre la lista de opiniones (ReviewCard): cargando, «¿Qué te está
// pareciendo el curso?» y «Tu valoración». Sin estado ni lógica: avisan con lambdas. La hoja que se abre
// al tocarlas es del paso 9.

// Fondo lavanda en claro y tono elevado sobre el fondo en oscuro (surfaceContainer).
@Composable
private fun ReviewCardSurface(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

// Hueco con indicador mientras se lee mi valoración, para que la tarjeta no aparezca de golpe.
@Composable
fun ReviewCardLoading(modifier: Modifier = Modifier) {
    ReviewCardSurface(modifier) {
        Box(modifier = Modifier.heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
    }
}

// Cinco estrellas de contorno de 48 dp de zona táctil; cada una avisa con su número (1 a 5).
@Composable
fun RateCourseCard(onRate: (stars: Int) -> Unit, modifier: Modifier = Modifier) {
    ReviewCardSurface(modifier) {
        Text(
            text = rateCardTitle().asString(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (1..StarFill.STARS).forEach { stars ->
                IconButton(onClick = { onRate(stars) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star_outline),
                        contentDescription = rateStarDescription(stars).asString(),
                        modifier = Modifier.size(32.dp),
                        // Son lo que hay que tocar: `outline` casi no se ve sobre el lavanda en claro.
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = rateCardHint().asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// «Tu valoración»: mis estrellas (las medias se ven medias), mi texto si lo hay y «Editar».
@Composable
fun MyReviewCard(
    rating: StarRating,
    opinionText: String?,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ReviewCardSurface(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = myReviewTitle().asString(),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = myReviewEditText().asString())
            }
        }
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StarRow(
                fills = StarFill.row(rating.halves),
                description = rating.starsDescription().asString(),
                starSize = 20.dp,
            )
            if (opinionText != null) {
                Text(
                    text = opinionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
