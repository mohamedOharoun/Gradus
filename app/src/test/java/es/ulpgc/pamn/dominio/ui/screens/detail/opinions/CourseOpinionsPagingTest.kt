package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.RelativeAge
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration.Companion.days

// «Cargar más»: páginas siguientes, peticiones sin duplicar, fallos y reintento.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseOpinionsPagingTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun CourseOpinionsViewModel.ready() = state.content as OpinionsContent.Ready

    private fun FakeCourseOpinionGateway.requestedPages() = opinionRequests.map { it.page }

    @Test
    fun `load more adds the next page and takes page, total and hasMore from it`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = pagedAnswer(total = 45))
        val viewModel = buildViewModel(gateway)
        runCurrent()

        viewModel.onLoadMore()
        runCurrent()

        assertEquals((0 until 40).map { "reviewer-$it" }, viewModel.ready().rows.map { it.opinion.authorId })
        assertEquals(1, viewModel.ready().page)
        assertTrue(viewModel.ready().hasMore)
        assertFalse(viewModel.ready().loadingMore)
        assertEquals(listOf(0, 1), gateway.requestedPages())

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(45, viewModel.ready().rows.size)
        assertEquals(2, viewModel.ready().page)
        assertFalse(viewModel.ready().hasMore)
        assertEquals(45, viewModel.ready().total)
    }

    @Test
    fun `load more marks loading more while the page travels`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 0))
        runCurrent()

        viewModel.onLoadMore()
        assertTrue(viewModel.ready().loadingMore)
        assertEquals(20, viewModel.ready().rows.size)
        runCurrent()
        gateway.calls[1].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 1))
        runCurrent()

        assertFalse(viewModel.ready().loadingMore)
        assertEquals(40, viewModel.ready().rows.size)
    }

    @Test
    fun `a second load more with one in flight does not ask again`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 0))
        runCurrent()

        viewModel.onLoadMore()
        viewModel.onLoadMore()
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()

        assertEquals(listOf(0, 1), gateway.calls.map { it.page })
    }

    @Test
    fun `load more asks nothing when there are no more pages`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = pagedAnswer(total = 20))
        val viewModel = buildViewModel(gateway)
        runCurrent()
        assertFalse(viewModel.ready().hasMore)

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(listOf(0), gateway.requestedPages())
    }

    @Test
    fun `load more asks nothing while the first page is loading`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = pagedAnswer(total = 45))
        val viewModel = buildViewModel(gateway)

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(listOf(0), gateway.requestedPages())
    }

    @Test
    fun `load more asks nothing after a problem or a missing course`() = runTest {
        val unreachable = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> OpinionsOutcome.Unreachable })
        val missing = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> OpinionsOutcome.NotFound })
        val problemViewModel = buildViewModel(unreachable)
        val missingViewModel = buildViewModel(missing)
        runCurrent()

        problemViewModel.onLoadMore()
        missingViewModel.onLoadMore()
        runCurrent()

        assertEquals(1, unreachable.opinionRequests.size)
        assertEquals(1, missing.opinionRequests.size)
    }

    @Test
    fun `a failure keeps the list, marks the failure and the next load more retries`() = runTest {
        var failing = true
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { id, sort, page ->
                if (page == 1 && failing) OpinionsOutcome.Unreachable else pagedAnswer(45)(id, sort, page)
            },
        )
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val firstPage = viewModel.ready().rows

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(firstPage, viewModel.ready().rows)
        assertTrue(viewModel.ready().loadMoreFailed)
        assertFalse(viewModel.ready().loadingMore)
        assertTrue(viewModel.ready().hasMore)

        failing = false
        viewModel.onLoadMore()
        assertFalse(viewModel.ready().loadMoreFailed)
        assertTrue(viewModel.ready().loadingMore)
        runCurrent()

        assertEquals(40, viewModel.ready().rows.size)
        assertFalse(viewModel.ready().loadMoreFailed)
        assertEquals(listOf(0, 1, 1), gateway.requestedPages())
    }

    @Test
    fun `a server failure or a missing course also marks the failure of load more`() = runTest {
        listOf(OpinionsOutcome.ServerFailure, OpinionsOutcome.NotFound).forEach { failure ->
            val gateway = FakeCourseOpinionGateway(
                opinionsAnswer = { id, sort, page ->
                    if (page == 1) failure else pagedAnswer(45)(id, sort, page)
                },
            )
            val viewModel = buildViewModel(gateway)
            runCurrent()

            viewModel.onLoadMore()
            runCurrent()

            assertTrue(viewModel.ready().loadMoreFailed)
            assertEquals(20, viewModel.ready().rows.size)
        }
    }

    @Test
    fun `the next page comes from the page number received, not from counting rows`() = runTest {
        // El adaptador descarta elementos ilegibles: la página 0 trae 18 de 20 y la 1, 15 de 20.
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, page ->
                when (page) {
                    0 -> found(reviewers(0, 18), page = 0, total = 45)
                    1 -> found(reviewers(20, 15), page = 1, total = 45)
                    else -> found(reviewers(40, 5), page = 2, total = 45)
                }
            },
        )
        val viewModel = buildViewModel(gateway)
        runCurrent()

        viewModel.onLoadMore()
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()

        assertEquals(listOf(0, 1, 2), gateway.requestedPages())
        assertEquals(38, viewModel.ready().rows.size)
    }

    @Test
    fun `an author that is already in the list is not added again and the first row stays`() = runTest {
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { id, sort, page ->
                if (page == 0) {
                    pagedAnswer(45)(id, sort, 0)
                } else {
                    found(listOf(opinionBy("reviewer-19", text = "Texto nuevo")) + reviewers(20, 4), page = 1, total = 45)
                }
            },
        )
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val original = viewModel.ready().rows[19]

        viewModel.onLoadMore()
        runCurrent()

        val rows = viewModel.ready().rows
        assertEquals(24, rows.size)
        assertEquals(rows.size, rows.map { it.opinion.authorId }.toSet().size)
        assertEquals(original, rows[19])
        assertEquals(45, viewModel.ready().total)
    }

    @Test
    fun `each page gets the age of its rows with the clock of the moment it arrives`() = runTest {
        val clock = TestClock(NOW)
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, page ->
                found(reviewers(page * 20, 20, age = 3.days), page = page, total = 45)
            },
        )
        val viewModel = buildViewModel(gateway, clock = clock)
        runCurrent()

        clock.current = NOW + 7.days
        viewModel.onLoadMore()
        runCurrent()

        val ages = viewModel.ready().rows.map { it.age }
        assertEquals(List(20) { RelativeAge.Days(3) }, ages.take(20))
        assertEquals(List(20) { RelativeAge.Weeks(1) }, ages.drop(20))
    }

    @Test
    fun `load more asks with the current order`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = pagedAnswer(total = 45))
        val viewModel = buildViewModel(gateway)
        runCurrent()
        viewModel.onSortChange(OpinionSort.HIGHEST)
        runCurrent()

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(
            listOf(OpinionSort.RECENT, OpinionSort.HIGHEST, OpinionSort.HIGHEST),
            gateway.opinionRequests.map { it.sort },
        )
        assertEquals(listOf(0, 0, 1), gateway.requestedPages())
    }

    @Test
    fun `load more does nothing while a refresh is in flight and does not cancel it`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 0))
        runCurrent()

        viewModel.refresh()
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()

        assertEquals(listOf(0, 0), gateway.calls.map { it.page })
        gateway.calls[1].answer.complete(found(listOf(opinionBy("reviewer-fresh")), total = 1))
        runCurrent()
        assertEquals(listOf("reviewer-fresh"), viewModel.ready().rows.map { it.opinion.authorId })
    }
}
