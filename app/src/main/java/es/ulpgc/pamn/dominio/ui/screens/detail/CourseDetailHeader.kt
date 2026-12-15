package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.components.BackButton
import es.ulpgc.pamn.dominio.ui.components.PausedBadge
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.publishedAfterRatingText
import es.ulpgc.pamn.dominio.ui.text.asString

// Cabecera tintada de la ficha de un curso (docs/tareas/ficha-curso-ui.md, tareas C3–C4).
// Sin estado de negocio: recibe CourseDetailState.Ready y avisa hacia fuera con lambdas.
// `rating` es la línea «★ 4,5 (18)» (null: no se ve) y `onOpenOpinions` lleva a la pestaña «Opiniones».
// Si está inscrito y pausado, debajo del autor y la nota sale el badge «Pausado».
@Composable
fun CourseDetailHeader(
    state: CourseDetailState.Ready,
    rating: HeaderRating?,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
    onOpenOpinions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val course = state.course
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeaderTopBar(
                    showMenu = state.enrolled,
                    paused = state.paused,
                    onBack = onBack,
                    onTogglePause = onTogglePause,
                    onOpenUnenrollDialog = onOpenUnenrollDialog,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    course.authorText()?.let {
                        Text(
                            text = it.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (rating != null) RatingLine(state, rating, onOpenOpinions)
                    if (state.enrolled && state.paused) PausedBadge(Modifier.padding(top = 4.dp))
                }
                if (state.enrolled) {
                    // Con la línea de la nota, «Publicado en…» va en esa misma línea (como la captura).
                    EnrolledProgress(state, showPublishedIn = rating == null)
                } else {
                    UnenrolledStats(state)
                }
            }
        }
    }
}

// Flecha de volver y, si está inscrito, el menú «⋮». Solo la usa la cabecera.
@Composable
private fun HeaderTopBar(
    showMenu: Boolean,
    paused: Boolean,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        if (showMenu) {
            CourseOptionsMenu(
                paused = paused,
                onTogglePause = onTogglePause,
                onOpenUnenrollDialog = onOpenUnenrollDialog,
            )
        }
    }
}

// «★ 4,5 (18)» y, si está inscrito, «· Publicado en sep 2026» en la misma línea. Solo la nota se toca.
@Composable
private fun RatingLine(state: CourseDetailState.Ready, rating: HeaderRating, onOpenOpinions: () -> Unit) {
    val publishedIn = state.course.publishedInText()?.takeIf { state.enrolled }
    val spokenPublished = state.course.spokenPublishedText()?.asString()
    Row(verticalAlignment = Alignment.CenterVertically) {
        HeaderRatingLine(rating = rating, onClick = onOpenOpinions)
        if (publishedIn != null) {
            Text(
                text = publishedAfterRatingText(publishedIn).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (spokenPublished != null) {
                    Modifier.semantics { contentDescription = spokenPublished }
                } else {
                    Modifier
                },
            )
        }
    }
}
