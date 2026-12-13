package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class CourseOpinionsMappingTest {

    // --- toReady ---

    @Test
    fun `toReady builds the header and the rows from the first page`() {
        val items = listOf(opinionBy("reviewer-1", age = 3.days), opinionBy("reviewer-2", age = 40.days, stars = null))
        val summary = summaryOf(average = 4.35, count = 30, distribution = mapOf(5 to 15, 4 to 10, 3 to 5))

        val ready = pageOf(items, total = 45, summary = summary).toReady(NOW)

        assertEquals(summary, ready.summary)
        assertEquals(44, ready.average?.tenths)
        assertEquals(listOf(15, 10, 5, 0, 0).map { it / 30f }, ready.bars)
        assertEquals(items, ready.rows.map { it.opinion })
        assertEquals(listOf(RelativeAge.Days(3), RelativeAge.Months(1)), ready.rows.map { it.age })
        assertEquals(45, ready.total)
        assertEquals(true, ready.hasMore)
        assertEquals(0, ready.page)
        assertEquals(false, ready.loadingMore)
        assertEquals(false, ready.loadMoreFailed)
    }

    @Test
    fun `toReady of a course without ratings has no average, empty bars and no rows`() {
        val ready = pageOf(emptyList(), summary = summaryOf(average = null, count = 0, distribution = emptyMap()))
            .toReady(NOW)

        assertNull(ready.average)
        assertEquals(List(5) { 0f }, ready.bars)
        assertEquals(emptyList<OpinionRow>(), ready.rows)
        assertEquals(false, ready.hasMore)
    }

    @Test
    fun `toReady keeps the page number and says there is nothing more on the last page`() {
        val ready = pageOf(reviewers(20, 5), page = 1, total = 25).toReady(NOW)

        assertEquals(1, ready.page)
        assertEquals(false, ready.hasMore)
    }

    @Test
    fun `the age comes from updatedAt against the given now, and a future date is today`() {
        val future = opinionBy("reviewer-1", age = (-2).hours)
        val old = opinionBy("reviewer-2", age = 10.days)

        val ready = pageOf(listOf(future, old)).toReady(NOW)

        assertEquals(listOf(RelativeAge.Today, RelativeAge.Weeks(1)), ready.rows.map { it.age })
    }

    // --- appending ---

    private val firstPage = pageOf(reviewers(0, 20, age = 3.days), total = 45).toReady(NOW)

    @Test
    fun `appending puts the new rows after the old ones and takes page, total and hasMore from the new page`() {
        val next = pageOf(reviewers(20, 20), page = 1, total = 45).page

        val merged = firstPage.appending(next, NOW)

        assertEquals((0 until 40).map { "reviewer-$it" }, merged.rows.map { it.opinion.authorId })
        assertEquals(1, merged.page)
        assertEquals(45, merged.total)
        assertEquals(true, merged.hasMore)
    }

    @Test
    fun `appending the last page leaves hasMore off`() {
        val merged = firstPage.appending(pageOf(reviewers(20, 20), page = 1, total = 40).page, NOW)

        assertEquals(false, merged.hasMore)
    }

    @Test
    fun `appending keeps the header of the first page`() {
        val laterSummary = summaryOf(average = 2.0, count = 99, distribution = mapOf(1 to 99))

        val merged = firstPage.appending(pageOf(reviewers(20, 5), page = 1, total = 45, summary = laterSummary).page, NOW)

        assertSame(firstPage.summary, merged.summary)
        assertSame(firstPage.average, merged.average)
        assertSame(firstPage.bars, merged.bars)
    }

    @Test
    fun `appending computes the age of the new rows with the given now and keeps the old ones`() {
        val next = pageOf(reviewers(20, 1, age = 3.days), page = 1, total = 45).page

        val merged = firstPage.appending(next, NOW + 7.days)

        assertEquals(RelativeAge.Days(3), merged.rows.first().age)
        assertEquals(RelativeAge.Weeks(1), merged.rows.last().age)
    }

    @Test
    fun `appending drops a repeated author and keeps the row that was already there`() {
        val repeated = opinionBy("reviewer-19", text = "Texto nuevo")
        val next = pageOf(listOf(repeated) + reviewers(20, 2), page = 1, total = 45).page

        val merged = firstPage.appending(next, NOW)

        assertEquals(22, merged.rows.size)
        assertEquals(merged.rows.size, merged.rows.map { it.opinion.authorId }.toSet().size)
        assertEquals(firstPage.rows[19], merged.rows[19])
    }

    @Test
    fun `appending does not correct the total after dropping repeated authors`() {
        val next = pageOf(listOf(opinionBy("reviewer-0"), opinionBy("reviewer-1")), page = 1, total = 45).page

        val merged = firstPage.appending(next, NOW)

        assertEquals(20, merged.rows.size)
        assertEquals(45, merged.total)
    }

    @Test
    fun `appending drops an author that comes twice in the same page, keeping the first`() {
        val next = pageOf(
            listOf(opinionBy("reviewer-30", text = "Primera"), opinionBy("reviewer-30", text = "Segunda")),
            page = 1,
            total = 45,
        ).page

        val merged = firstPage.appending(next, NOW)

        assertEquals(21, merged.rows.size)
        assertEquals("Primera", merged.rows.last().opinion.text.value)
    }

    @Test
    fun `appending clears the loading and failure marks`() {
        val busy = firstPage.copy(loadingMore = true, loadMoreFailed = true)

        val merged = busy.appending(pageOf(reviewers(20, 1), page = 1, total = 45).page, NOW)

        assertEquals(false, merged.loadingMore)
        assertEquals(false, merged.loadMoreFailed)
    }

    // --- withoutPendingMore ---

    @Test
    fun `withoutPendingMore clears the marks of a ready content`() {
        val busy = firstPage.copy(loadingMore = true, loadMoreFailed = true)

        assertEquals(firstPage, busy.withoutPendingMore())
    }

    @Test
    fun `withoutPendingMore leaves the other contents as they are`() {
        assertSame(OpinionsContent.Loading, OpinionsContent.Loading.withoutPendingMore())
        assertSame(OpinionsContent.NotFound, OpinionsContent.NotFound.withoutPendingMore())
    }

    // --- combineMine ---

    private val aRating = stars(4)
    private val anOpinion = ownOpinion()

    @Test
    fun `both answers found give a loaded review`() {
        val result = combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.Found(anOpinion))

        assertEquals(MineLoad.Done(MyReview.Loaded(aRating, anOpinion)), result)
    }

    @Test
    fun `a user who has not rated or written anything gives a loaded review with nothing`() {
        val result = combineMine(MyRatingOutcome.Found(null), MyOpinionOutcome.Found(null))

        assertEquals(MineLoad.Done(MyReview.Loaded(null, null)), result)
    }

    @Test
    fun `a rating without an opinion keeps the rating`() {
        val result = combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.Found(null))

        assertEquals(MineLoad.Done(MyReview.Loaded(aRating, null)), result)
    }

    @Test
    fun `an expired session in the rating wins even if the opinion went well`() {
        val result = combineMine(MyRatingOutcome.SessionExpired, MyOpinionOutcome.Found(anOpinion))

        assertEquals(MineLoad.SessionExpired, result)
    }

    @Test
    fun `an expired session in the opinion wins even if the rating went well`() {
        val result = combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.SessionExpired)

        assertEquals(MineLoad.SessionExpired, result)
    }

    @Test
    fun `an expired session in both is one single result`() {
        val result = combineMine(MyRatingOutcome.SessionExpired, MyOpinionOutcome.SessionExpired)

        assertEquals(MineLoad.SessionExpired, result)
    }

    @Test
    fun `an expired session wins over a failure of the other call`() {
        assertEquals(
            MineLoad.SessionExpired,
            combineMine(MyRatingOutcome.Unreachable, MyOpinionOutcome.SessionExpired),
        )
        assertEquals(
            MineLoad.SessionExpired,
            combineMine(MyRatingOutcome.SessionExpired, MyOpinionOutcome.ServerFailure),
        )
    }

    @Test
    fun `any failure of one call gives a failed review`() {
        val failed = MineLoad.Done(MyReview.Failed)

        assertEquals(failed, combineMine(MyRatingOutcome.Unreachable, MyOpinionOutcome.Found(anOpinion)))
        assertEquals(failed, combineMine(MyRatingOutcome.ServerFailure, MyOpinionOutcome.Found(null)))
        assertEquals(failed, combineMine(MyRatingOutcome.NotFound, MyOpinionOutcome.Found(null)))
        assertEquals(failed, combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.Unreachable))
        assertEquals(failed, combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.ServerFailure))
        assertEquals(failed, combineMine(MyRatingOutcome.Found(aRating), MyOpinionOutcome.NotFound))
        assertEquals(failed, combineMine(MyRatingOutcome.Unreachable, MyOpinionOutcome.ServerFailure))
    }
}
