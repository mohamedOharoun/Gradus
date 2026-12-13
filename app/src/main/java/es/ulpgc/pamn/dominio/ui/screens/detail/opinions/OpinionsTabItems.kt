package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.ui.components.OpinionItem
import es.ulpgc.pamn.dominio.ui.components.RatingHistogram
import es.ulpgc.pamn.dominio.ui.components.RatingSummaryHeader
import es.ulpgc.pamn.dominio.ui.components.toMessage
import es.ulpgc.pamn.dominio.ui.text.asString

// El contenido de la pestaña «Opiniones», como ítems de la MISMA LazyColumn de la ficha (una LazyColumn
// dentro de un contenedor con scroll vertical rompe en ejecución). `LazyListScope.xxx` es una función de
// extensión: añade ítems a una lista que ya existe. Sin estado: pinta CourseOpinionsState y avisa con
// CourseOpinionsActions. Qué tarjeta toca lo decide `reviewCard` (ReviewCard.kt).
fun LazyListScope.opinionsTabItems(state: CourseOpinionsState, actions: CourseOpinionsActions) {
    when (val content = state.content) {
        OpinionsContent.Loading -> item(key = "opinions-loading", contentType = "message") { LoadingBlock() }
        is OpinionsContent.Problem -> item(key = "opinions-problem", contentType = "message") {
            MessageBlock(text = content.reason.toMessage().asString(), onRetry = actions.onRetry)
        }
        OpinionsContent.NotFound -> item(key = "opinions-not-found", contentType = "message") {
            MessageBlock(text = opinionsNotFoundText().asString(), onRetry = null)
        }
        is OpinionsContent.Ready -> readyItems(state, content, actions)
    }
}

private fun LazyListScope.readyItems(
    state: CourseOpinionsState,
    ready: OpinionsContent.Ready,
    actions: CourseOpinionsActions,
) {
    item(key = "opinions-summary", contentType = "summary") { SummaryRow(ready) }
    reviewCardItem(reviewCard(state.eligibility, state.mine), actions)
    // Sin valoraciones ni opiniones (D7) no hay título de lista: solo el texto que invita a valorar.
    if (ready.total > 0 || ready.summary.count > 0) {
        item(key = "opinions-list-header", contentType = "list-header") {
            ListHeader(sort = state.sort, showSort = ready.total > 0, onSortChange = actions.onSortChange)
        }
    }
    when {
        // Sin valoraciones ni opiniones: se invita a valorar. Con valoraciones pero sin texto, se dice.
        ready.total == 0 -> item(key = "opinions-empty", contentType = "message") {
            val text = if (ready.summary.count == 0) noRatingsInviteText() else noOpinionsYetText()
            Text(
                text = text.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.detailContentWidth().padding(vertical = 16.dp),
            )
        }
        else -> {
            // `authorId` como clave: una opinión por autor (las repetidas ya se quitan en `newOpinions`).
            itemsIndexed(
                items = ready.rows,
                key = { _, row -> row.opinion.authorId },
                contentType = { _, _ -> "opinion" },
            ) { index, row ->
                Column(modifier = Modifier.detailContentWidth()) {
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OpinionItem(opinion = row.opinion, age = row.age, modifier = Modifier.padding(vertical = 16.dp))
                }
            }
            if (ready.hasMore || ready.loadingMore || ready.loadMoreFailed) {
                item(key = "opinions-footer", contentType = "footer") { Footer(ready, actions.onLoadMore) }
            }
        }
    }
}

private fun LazyListScope.reviewCardItem(card: ReviewCard, actions: CourseOpinionsActions) {
    val key = "opinions-review-card"
    when (card) {
        ReviewCard.None -> Unit
        ReviewCard.Loading -> item(key = key, contentType = "review-loading") {
            ReviewCardLoading(modifier = Modifier.detailContentWidth())
        }
        ReviewCard.Rate -> item(key = key, contentType = "review-rate") {
            RateCourseCard(onRate = { stars -> actions.onReview(stars) }, modifier = Modifier.detailContentWidth())
        }
        is ReviewCard.Mine -> item(key = key, contentType = "review-mine") {
            MyReviewCard(
                rating = card.rating,
                opinionText = card.opinion?.text?.value,
                onEdit = { actions.onReview(null) },
                modifier = Modifier.detailContentWidth(),
            )
        }
    }
}

// Media, estrellas y recuento a la izquierda; histograma a la derecha (como la captura).
@Composable
private fun SummaryRow(ready: OpinionsContent.Ready) {
    Row(
        modifier = Modifier.detailContentWidth().padding(vertical = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        RatingSummaryHeader(
            average = ready.average,
            count = ready.summary.count,
            modifier = Modifier.widthIn(min = 112.dp, max = 140.dp),
        )
        RatingHistogram(
            fractions = ready.bars,
            counts = ready.summary.votesFiveToOne(),
            modifier = Modifier.weight(1f),
        )
    }
}

// «Opiniones» a la izquierda y el desplegable de orden a la derecha (oculto sin opiniones con texto).
@Composable
private fun ListHeader(sort: OpinionSort, showSort: Boolean, onSortChange: (OpinionSort) -> Unit) {
    Row(
        modifier = Modifier.detailContentWidth().padding(top = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = opinionsSectionTitle().asString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (showSort) OpinionSortMenu(selected = sort, onSelect = onSortChange)
    }
}

// Pie de la lista: el indicador pide la página siguiente al aparecer (la clave es el número de filas: si
// llega una página y el pie sigue a la vista, pide otra). Tras un fallo no hay disparo automático.
@Composable
private fun Footer(ready: OpinionsContent.Ready, onLoadMore: () -> Unit) {
    if (ready.loadMoreFailed) {
        Column(
            modifier = Modifier.detailContentWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = loadMoreFailedText().asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onLoadMore) { Text(text = stringResource(R.string.action_retry)) }
        }
    } else {
        // Clave: filas y página. Una página puede llegar sin filas nuevas (todas repetidas, `newOpinions`) con
        // `hasMore`: solo con las filas el efecto no se reiniciaría y el indicador giraría para siempre.
        LaunchedEffect(ready.rows.size, ready.page) { onLoadMore() }
        LoadingBlock()
    }
}

@Composable
private fun LoadingBlock() {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

// Texto centrado y, si se puede, «Reintentar» (con `NotFound` no se puede: reintentar no lo arregla).
@Composable
private fun MessageBlock(text: String, onRetry: (() -> Unit)?) {
    Column(
        modifier = Modifier.detailContentWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) TextButton(onClick = onRetry) { Text(text = stringResource(R.string.action_retry)) }
    }
}

// Ancho máximo de 560 dp centrado, respetando los recortes laterales y con 20 dp de margen, como el cuerpo
// de «Sobre el curso».
@Composable
internal fun Modifier.detailContentWidth(): Modifier = this
    .widthIn(max = 560.dp)
    .fillMaxWidth()
    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    .padding(horizontal = 20.dp)
