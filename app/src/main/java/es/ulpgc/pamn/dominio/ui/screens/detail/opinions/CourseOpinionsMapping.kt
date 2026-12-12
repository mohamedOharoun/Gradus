package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinions
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.RatingBars
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.newOpinions
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import kotlin.time.Instant

// Funciones puras que traducen lo que devuelve el gateway al estado de la pestaña. No leen el reloj ni
// tocan estado: reciben el «ahora» por parámetro, así se prueban sin ViewModel ni corrutinas.
// Los cálculos (media visible, barras, antigüedad) ya están en `sharedLogic`: aquí solo se llaman.

// La página 0 (o una recarga): cabecera y primeras filas.
internal fun CourseOpinions.toReady(now: Instant): OpinionsContent.Ready = OpinionsContent.Ready(
    summary = summary,
    average = VisibleAverage.of(summary.average),
    bars = RatingBars.fractions(summary),
    rows = page.items.map { it.toRow(now) },
    total = page.total,
    hasMore = page.hasMore,
    page = page.page,
)

// Añade la página siguiente al final. La cabecera (`summary`, `average`, `bars`) se queda con la de la
// página 0 para que no cambie mientras se hace scroll; `total`, `hasMore` y `page` son los de la página
// nueva. Si una opinión ya estaba (la paginación por posición puede repetirla si alguien publica entre
// dos páginas) se queda la fila que ya estaba, la primera, y `total` no se corrige: es el del servidor.
// Qué opiniones son nuevas lo decide `newOpinions` (sharedLogic); `authorId` es la clave de la lista.
internal fun OpinionsContent.Ready.appending(next: OpinionPage, now: Instant): OpinionsContent.Ready {
    val added = newOpinions(rows.map { it.opinion }, next.items).map { it.toRow(now) }
    return copy(
        rows = rows + added,
        total = next.total,
        hasMore = next.hasMore,
        page = next.page,
        loadingMore = false,
        loadMoreFailed = false,
    )
}

// Un contenido sin «cargar más» a medias: se usa al empezar una recarga, que cancela la página en vuelo.
internal fun OpinionsContent.withoutPendingMore(): OpinionsContent =
    if (this is OpinionsContent.Ready) copy(loadingMore = false, loadMoreFailed = false) else this

private fun CourseOpinion.toRow(now: Instant) = OpinionRow(this, RelativeAge.between(updatedAt, now))

// Resultado de pedir mi nota y mi opinión: o el estado que se pinta, o «la sesión ha caducado».
internal sealed interface MineLoad {
    data class Done(val mine: MyReview) : MineLoad
    data object SessionExpired : MineLoad
}

// Junta las dos respuestas. Un 401 en cualquiera gana a todo lo demás y sale una sola vez (el ViewModel
// borra la sesión una vez, no dos). Si no hay 401, las dos tienen que haber ido bien: con una sola que
// falle no se enseña una tarjeta a medias.
internal fun combineMine(rating: MyRatingOutcome, opinion: MyOpinionOutcome): MineLoad = when {
    rating is MyRatingOutcome.SessionExpired || opinion is MyOpinionOutcome.SessionExpired ->
        MineLoad.SessionExpired
    rating is MyRatingOutcome.Found && opinion is MyOpinionOutcome.Found ->
        MineLoad.Done(MyReview.Loaded(rating.stars, opinion.opinion))
    else -> MineLoad.Done(MyReview.Failed)
}
