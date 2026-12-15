package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.RatingBars
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.data.demoCourse
import es.ulpgc.pamn.dominio.model.FailureReason
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailActions
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailState
import es.ulpgc.pamn.dominio.ui.screens.detail.DetailStickyHeader
import es.ulpgc.pamn.dominio.ui.screens.detail.DetailTab
import es.ulpgc.pamn.dominio.ui.screens.detail.ScreenCourseDetail
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant

// Previews de la pestaña «Opiniones» (claro y oscuro), una por estado. «Sobre el curso» está en
// ScreenCourseDetailPreviews.kt.

private val moment = Instant.parse("2026-12-01T10:00:00Z")

private fun opinion(id: String, name: String, stars: Double?, text: String) = CourseOpinion(
    authorId = id,
    authorName = name,
    stars = stars?.let { StarRating.of(it) },
    text = (OpinionText.parse(text) as OpinionTextParse.Valid).text,
    createdAt = moment,
    updatedAt = moment,
)

private val sampleRows = listOf(
    OpinionRow(opinion("u1", "Laura M.", 5.0, "Por fin entiendo Dijkstra. Ver el grafo paso a paso ayuda muchísimo."), RelativeAge.Days(3)),
    OpinionRow(opinion("u2", "Carlos R.", 4.0, "Muy claro. Echo en falta algo más de práctica con DFS."), RelativeAge.Weeks(1)),
    OpinionRow(opinion("u3", "Marta", 3.5, "Media estrella de nota."), RelativeAge.Months(2)),
    OpinionRow(opinion("u4", "Ana", null, "Opinión sin nota."), RelativeAge.Years(1)),
)

private val sampleSummary = RatingSummary(
    average = 4.3,
    count = 18,
    distribution = mapOf(1 to 0, 2 to 1, 3 to 1, 4 to 4, 5 to 12),
)

private fun ready(
    summary: RatingSummary = sampleSummary,
    rows: List<OpinionRow> = sampleRows,
    total: Int = 18,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    loadMoreFailed: Boolean = false,
) = OpinionsContent.Ready(
    summary = summary,
    average = summary.average?.let { VisibleAverage.of(it) },
    bars = RatingBars.fractions(summary),
    rows = rows,
    total = total,
    hasMore = hasMore,
    page = 0,
    loadingMore = loadingMore,
    loadMoreFailed = loadMoreFailed,
)

private val ownOpinion = OwnOpinion(
    text = (OpinionText.parse("Muy completo, aunque me faltan ejercicios de flujos.") as OpinionTextParse.Valid).text,
    createdAt = moment,
    updatedAt = moment,
)

private fun state(
    content: OpinionsContent,
    eligibility: ReviewEligibility = ReviewEligibility.CAN_REVIEW,
    mine: MyReview = MyReview.Loaded(null, null),
) = CourseOpinionsState(sort = OpinionSort.RECENT, content = content, eligibility = eligibility, mine = mine)

// Solo los ítems de la pestaña, sobre el fondo de la ficha.
@Composable
private fun TabPreview(state: CourseOpinionsState) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {
                opinionsTabItems(state, CourseOpinionsActions.Empty)
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun WithRatingsPreview() = TabPreview(state(ready(hasMore = true)))

@LightDarkPreviews
@Composable
private fun NoRatingsPreview() = TabPreview(state(ready(summary = RatingSummary.EMPTY, rows = emptyList(), total = 0)))

@LightDarkPreviews
@Composable
private fun NoTextOpinionsPreview() = TabPreview(state(ready(rows = emptyList(), total = 0)))

@LightDarkPreviews
@Composable
private fun LoadingPreview() = TabPreview(state(OpinionsContent.Loading))

@LightDarkPreviews
@Composable
private fun OfflinePreview() = TabPreview(state(OpinionsContent.Problem(FailureReason.UNREACHABLE)))

@LightDarkPreviews
@Composable
private fun NotFoundPreview() = TabPreview(state(OpinionsContent.NotFound))

@LightDarkPreviews
@Composable
private fun LoadMoreInFlightPreview() = TabPreview(state(ready(hasMore = true, loadingMore = true)))

@LightDarkPreviews
@Composable
private fun LoadMoreFailedPreview() = TabPreview(state(ready(hasMore = true, loadMoreFailed = true)))

@LightDarkPreviews
@Composable
private fun RateCardPreview() = TabPreview(state(ready()))

@LightDarkPreviews
@Composable
private fun LoadingCardPreview() = TabPreview(state(ready(), mine = MyReview.Loading))

@LightDarkPreviews
@Composable
private fun MineWithOpinionPreview() =
    TabPreview(state(ready(), mine = MyReview.Loaded(StarRating.of(3.5), ownOpinion)))

@LightDarkPreviews
@Composable
private fun MineWithoutOpinionPreview() =
    TabPreview(state(ready(), mine = MyReview.Loaded(StarRating.of(5.0), null)))

@LightDarkPreviews
@Composable
private fun NoCardAuthorPreview() = TabPreview(state(ready(), eligibility = ReviewEligibility.OWN_COURSE))

@LightDarkPreviews
@Composable
private fun NoCardNotEnrolledPreview() = TabPreview(state(ready(), eligibility = ReviewEligibility.NOT_ENROLLED))

// La ficha entera con «Opiniones» elegida (inscrito, con tarjeta de valorar).
@LightDarkPreviews
@Composable
private fun DetailOnOpinionsTabPreview() {
    val course = demoCourse.copy(
        publication = Publication(Author("u1", "Jorge Medina"), version = 3, publishedAt = "2026-09-03T08:35:00Z"),
    )
    GradusTheme {
        ScreenCourseDetail(
            state = CourseDetailState.Ready(course, enrolled = true),
            actions = CourseDetailActions(),
            selectedTab = DetailTab.OPINIONS,
            onSelectTab = {},
            opinions = state(ready(hasMore = true)),
            opinionsActions = CourseOpinionsActions.Empty,
            reminder = null,
            reminderActions = CourseReminderActions.Empty,
        )
    }
}

// Lo que queda fijo arriba al hacer scroll: barra compacta y pestañas (el scroll no se puede simular aquí).
@LightDarkPreviews
@Composable
private fun StickyHeaderWithCompactBarPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                DetailStickyHeader(
                    title = "Teoría de grafos para principiantes",
                    showCompactBar = true,
                    showMenu = true,
                    paused = false,
                    selected = DetailTab.OPINIONS,
                    opinionsTotal = 18,
                    onSelect = {},
                    onBack = {},
                    onTogglePause = {},
                    onOpenUnenrollDialog = {},
                )
                DetailStickyHeader(
                    title = "",
                    showCompactBar = false,
                    showMenu = false,
                    paused = false,
                    selected = DetailTab.ABOUT,
                    opinionsTotal = null,
                    onSelect = {},
                    onBack = {},
                    onTogglePause = {},
                    onOpenUnenrollDialog = {},
                )
            }
        }
    }
}

// Las tarjetas por separado, una sobre otra.
@LightDarkPreviews
@Composable
private fun ReviewCardsPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                RateCourseCard(onRate = {})
                MyReviewCard(rating = StarRating.of(3.5)!!, opinionText = "Muy completo.", onEdit = {})
                ReviewCardLoading()
                OpinionSortMenu(selected = OpinionSort.HIGHEST, onSelect = {})
            }
        }
    }
}
