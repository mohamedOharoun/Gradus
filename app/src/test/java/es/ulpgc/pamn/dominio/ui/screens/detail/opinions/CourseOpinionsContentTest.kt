package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import androidx.lifecycle.viewmodel.MutableCreationExtras
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionsRequest
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import es.ulpgc.pamn.dominio.model.FailureReason
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration.Companion.days

// Carga inicial, errores, reintento y cambio de orden. Con `StandardTestDispatcher` nada se ejecuta
// hasta `runCurrent()`; el gateway falso responde al instante y el `PendingOpinionsGateway`, cuando el test quiere.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseOpinionsContentTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    // --- Carga inicial ---

    @Test
    fun `starts loading and asks the first page of the recent order`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway)

        assertEquals(OpinionsContent.Loading, viewModel.state.content)
        assertEquals(OpinionSort.RECENT, viewModel.state.sort)
        runCurrent()

        assertEquals(listOf(OpinionsRequest(COURSE_ID, OpinionSort.RECENT, 0)), gateway.opinionRequests)
    }

    @Test
    fun `a successful load gives the header, the rows with their age, the total and hasMore`() = runTest {
        val items = listOf(opinionBy("reviewer-1", age = 3.days), opinionBy("reviewer-2", age = 40.days, stars = null))
        val summary = summaryOf(average = 4.35, count = 30, distribution = mapOf(5 to 15, 4 to 10, 3 to 5))
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> found(items, total = 45, summary = summary) })
        val viewModel = buildViewModel(gateway)

        runCurrent()

        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(summary, ready.summary)
        assertEquals(44, ready.average?.tenths)
        assertEquals(listOf(15, 10, 5, 0, 0).map { it / 30f }, ready.bars)
        assertEquals(items, ready.rows.map { it.opinion })
        assertEquals(listOf(RelativeAge.Days(3), RelativeAge.Months(1)), ready.rows.map { it.age })
        assertEquals(45, ready.total)
        assertTrue(ready.hasMore)
        assertEquals(0, ready.page)
        assertEquals(false, ready.loadingMore)
    }

    @Test
    fun `the age of the rows uses the injected clock`() = runTest {
        val clock = TestClock(NOW + 10.days)
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, _ -> found(listOf(opinionBy("reviewer-1", age = 3.days))) },
        )
        val viewModel = buildViewModel(gateway, clock = clock)

        runCurrent()

        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(RelativeAge.Weeks(1), ready.rows.single().age)
    }

    @Test
    fun `a course without ratings has no average, empty bars and no rows`() = runTest {
        val viewModel = buildViewModel(FakeCourseOpinionGateway())

        runCurrent()

        val ready = viewModel.state.content as OpinionsContent.Ready
        assertNull(ready.average)
        assertEquals(List(5) { 0f }, ready.bars)
        assertTrue(ready.rows.isEmpty())
        assertEquals(false, ready.hasMore)
    }

    @Test
    fun `the factory builds a view model that uses the given gateway`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = CourseOpinionsViewModel.factory(
            courseId = COURSE_ID,
            authorId = COURSE_AUTHOR_ID,
            gateway = gateway,
            enrollment = FakeEnrollmentStore(),
            sessions = InMemorySessionStore(),
            ratingUpdates = CourseRatingUpdates(),
        ).create(CourseOpinionsViewModel::class.java, MutableCreationExtras())

        runCurrent()

        assertEquals(listOf(OpinionsRequest(COURSE_ID, OpinionSort.RECENT, 0)), gateway.opinionRequests)
        assertTrue(viewModel.state.content is OpinionsContent.Ready)
    }

    // --- Errores y reintento ---

    @Test
    fun `without network the content is a problem that can be retried`() = runTest {
        var answer: OpinionsOutcome = OpinionsOutcome.Unreachable
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)

        runCurrent()
        assertEquals(OpinionsContent.Problem(FailureReason.UNREACHABLE), viewModel.state.content)

        answer = found(reviewers(0, 3))
        viewModel.onRetry()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)
        runCurrent()

        assertEquals(3, (viewModel.state.content as OpinionsContent.Ready).rows.size)
        assertEquals(2, gateway.opinionRequests.size)
    }

    @Test
    fun `a server failure is a problem that can be retried`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> OpinionsOutcome.ServerFailure })
        val viewModel = buildViewModel(gateway)

        runCurrent()
        assertEquals(OpinionsContent.Problem(FailureReason.SERVER_FAILURE), viewModel.state.content)

        viewModel.onRetry()
        runCurrent()

        assertEquals(2, gateway.opinionRequests.size)
    }

    @Test
    fun `a course that does not exist cannot be retried`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> OpinionsOutcome.NotFound })
        val viewModel = buildViewModel(gateway)

        runCurrent()
        viewModel.onRetry()
        runCurrent()

        assertEquals(OpinionsContent.NotFound, viewModel.state.content)
        assertEquals(1, gateway.opinionRequests.size)
    }

    @Test
    fun `retry does nothing while loading or when the list is ready`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway)

        viewModel.onRetry()
        runCurrent()
        viewModel.onRetry()
        runCurrent()

        assertEquals(1, gateway.opinionRequests.size)
    }

    // --- Cambio de orden ---

    @Test
    fun `changing the order goes back to loading and asks the first page with the new order`() = runTest {
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, sort, _ -> found(listOf(opinionBy("reviewer-${sort.name}"))) },
        )
        val viewModel = buildViewModel(gateway)
        runCurrent()

        viewModel.onSortChange(OpinionSort.HIGHEST)

        assertEquals(OpinionSort.HIGHEST, viewModel.state.sort)
        assertEquals(OpinionsContent.Loading, viewModel.state.content)
        runCurrent()

        assertEquals(OpinionsRequest(COURSE_ID, OpinionSort.HIGHEST, 0), gateway.opinionRequests.last())
        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(listOf("reviewer-HIGHEST"), ready.rows.map { it.opinion.authorId })
    }

    @Test
    fun `choosing the same order asks nothing`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val before = viewModel.state

        viewModel.onSortChange(OpinionSort.RECENT)
        runCurrent()

        assertEquals(before, viewModel.state)
        assertEquals(1, gateway.opinionRequests.size)
    }

    @Test
    fun `changing the order from a problem goes to loading and asks the first page with the new order`() = runTest {
        var answer: OpinionsOutcome = OpinionsOutcome.Unreachable
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)
        runCurrent()
        assertTrue(viewModel.state.content is OpinionsContent.Problem)

        answer = found(reviewers(0, 2))
        viewModel.onSortChange(OpinionSort.LOWEST)
        assertEquals(OpinionsContent.Loading, viewModel.state.content)
        runCurrent()

        assertEquals(OpinionsRequest(COURSE_ID, OpinionSort.LOWEST, 0), gateway.opinionRequests.last())
        assertEquals(2, (viewModel.state.content as OpinionsContent.Ready).rows.size)
    }

    @Test
    fun `a late answer of the old order is discarded when it arrives after the new one`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()

        viewModel.onSortChange(OpinionSort.HIGHEST)
        runCurrent()
        gateway.calls[1].answer.complete(found(listOf(opinionBy("reviewer-new"))))
        runCurrent()
        gateway.calls[0].answer.complete(found(listOf(opinionBy("reviewer-old"))))
        runCurrent()

        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(listOf("reviewer-new"), ready.rows.map { it.opinion.authorId })
    }

    @Test
    fun `a late answer of the old order does not replace the loading of the new one`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()

        viewModel.onSortChange(OpinionSort.HIGHEST)
        runCurrent()
        gateway.calls[0].answer.complete(found(listOf(opinionBy("reviewer-old"))))
        runCurrent()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)

        gateway.calls[1].answer.complete(found(listOf(opinionBy("reviewer-new"))))
        runCurrent()

        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(listOf("reviewer-new"), ready.rows.map { it.opinion.authorId })
        assertEquals(listOf(OpinionSort.RECENT, OpinionSort.HIGHEST), gateway.calls.map { it.sort })
    }

    @Test
    fun `changing the order cancels a load more in flight`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 0))
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()
        assertEquals(1, gateway.calls[1].page)

        viewModel.onSortChange(OpinionSort.LOWEST)
        runCurrent()
        gateway.calls[1].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 1))
        runCurrent()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)

        gateway.calls[2].answer.complete(found(listOf(opinionBy("reviewer-low"))))
        runCurrent()

        assertEquals(LOWEST_PAGE_0, gateway.calls[2].sort to gateway.calls[2].page)
        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(listOf("reviewer-low"), ready.rows.map { it.opinion.authorId })
    }

    @Test
    fun `changing the order while a refresh is in flight cancels it and the new order wins`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(found(listOf(opinionBy("reviewer-first"))))
        runCurrent()

        viewModel.refresh()
        runCurrent()
        assertEquals(2, gateway.calls.size)
        viewModel.onSortChange(OpinionSort.LOWEST)
        runCurrent()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)

        gateway.calls[1].answer.complete(found(listOf(opinionBy("reviewer-refreshed"))))
        runCurrent()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)

        gateway.calls[2].answer.complete(found(listOf(opinionBy("reviewer-low"))))
        runCurrent()

        assertEquals(LOWEST_PAGE_0, gateway.calls[2].sort to gateway.calls[2].page)
        assertEquals(OpinionSort.LOWEST, viewModel.state.sort)
        val ready = viewModel.state.content as OpinionsContent.Ready
        assertEquals(listOf("reviewer-low"), ready.rows.map { it.opinion.authorId })
    }

    private companion object {
        val LOWEST_PAGE_0 = OpinionSort.LOWEST to 0
    }
}
