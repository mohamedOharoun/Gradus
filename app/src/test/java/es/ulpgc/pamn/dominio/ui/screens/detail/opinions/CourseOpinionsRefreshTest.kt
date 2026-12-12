package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionsRequest
import es.ulpgc.pamn.dominio.model.FailureReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// `refresh()`: lo que la hoja pedirá tras publicar.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseOpinionsRefreshTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun CourseOpinionsViewModel.ready() = state.content as OpinionsContent.Ready

    private fun CourseOpinionsViewModel.authors() = ready().rows.map { it.opinion.authorId }

    @Test
    fun `refresh keeps the old content until the new one arrives`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(found(listOf(opinionBy("reviewer-old"))))
        runCurrent()
        val before = viewModel.state.content

        viewModel.refresh()
        runCurrent()

        assertEquals(before, viewModel.state.content)
        assertEquals(2, gateway.calls.size)

        gateway.calls[1].answer.complete(found(listOf(opinionBy("reviewer-new"))))
        runCurrent()

        assertEquals(listOf("reviewer-new"), viewModel.authors())
    }

    @Test
    fun `refresh asks the first page with the current order`() = runTest {
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = pagedAnswer(total = 45))
        val viewModel = buildViewModel(gateway)
        runCurrent()
        viewModel.onSortChange(OpinionSort.HIGHEST)
        runCurrent()

        viewModel.refresh()
        runCurrent()

        assertEquals(OpinionsRequest(COURSE_ID, OpinionSort.HIGHEST, 0), gateway.opinionRequests.last())
        assertEquals(3, gateway.opinionRequests.size)
    }

    @Test
    fun `a refresh that fails keeps the old content`() = runTest {
        var answer: OpinionsOutcome = found(listOf(opinionBy("reviewer-old")))
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val before = viewModel.state.content

        answer = OpinionsOutcome.Unreachable
        viewModel.refresh()
        runCurrent()

        assertEquals(before, viewModel.state.content)
        assertEquals(2, gateway.opinionRequests.size)
    }

    @Test
    fun `a refresh that finds no course keeps the old content`() = runTest {
        var answer: OpinionsOutcome = found(listOf(opinionBy("reviewer-old")))
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val before = viewModel.state.content

        answer = OpinionsOutcome.NotFound
        viewModel.refresh()
        runCurrent()

        assertEquals(before, viewModel.state.content)
        assertEquals(2, gateway.opinionRequests.size)
    }

    @Test
    fun `a refresh that finds a server failure keeps the old content`() = runTest {
        var answer: OpinionsOutcome = found(listOf(opinionBy("reviewer-old")))
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)
        runCurrent()
        val before = viewModel.state.content

        answer = OpinionsOutcome.ServerFailure
        viewModel.refresh()
        runCurrent()

        assertEquals(before, viewModel.state.content)
    }

    @Test
    fun `a refresh cancels a load more in flight and clears its marks`() = runTest {
        val gateway = PendingOpinionsGateway()
        val viewModel = buildViewModel(gateway)
        runCurrent()
        gateway.calls[0].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 0))
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()
        assertTrue(viewModel.ready().loadingMore)

        viewModel.refresh()

        assertFalse(viewModel.ready().loadingMore)
        runCurrent()
        gateway.calls[1].answer.complete(pagedAnswer(45)("", OpinionSort.RECENT, 1))
        runCurrent()
        assertEquals(20, viewModel.ready().rows.size)

        gateway.calls[2].answer.complete(found(listOf(opinionBy("reviewer-fresh")), total = 1))
        runCurrent()
        assertEquals(listOf("reviewer-fresh"), viewModel.authors())
        assertFalse(viewModel.ready().loadingMore)
    }

    @Test
    fun `a refresh from a problem goes through loading`() = runTest {
        var answer: OpinionsOutcome = OpinionsOutcome.ServerFailure
        val gateway = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> answer })
        val viewModel = buildViewModel(gateway)
        runCurrent()
        assertEquals(OpinionsContent.Problem(FailureReason.SERVER_FAILURE), viewModel.state.content)

        answer = found(reviewers(0, 2))
        viewModel.refresh()
        assertEquals(OpinionsContent.Loading, viewModel.state.content)
        runCurrent()

        assertEquals(2, viewModel.ready().rows.size)
    }

    // --- Mi nota y mi opinión ---

    private suspend fun eligibleViewModel(gateway: FakeCourseOpinionGateway) =
        buildViewModel(
            gateway = gateway,
            enrollment = FakeEnrollmentStore(initial = true),
            sessions = sessionStoreWith(testSession()),
        )

    @Test
    fun `refresh asks my rating and my opinion again and shows the new ones`() = runTest {
        var rating = stars(3)
        val gateway = FakeCourseOpinionGateway(
            myRatingAnswer = { MyRatingOutcome.Found(rating) },
            myOpinionAnswer = { MyOpinionOutcome.Found(null) },
        )
        val viewModel = eligibleViewModel(gateway)
        runCurrent()
        assertEquals(MyReview.Loaded(stars(3), null), viewModel.state.mine)

        rating = stars(5)
        viewModel.refresh()
        runCurrent()

        assertEquals(MyReview.Loaded(stars(5), null), viewModel.state.mine)
        assertEquals(2, gateway.myRatingRequests.size)
        assertEquals(2, gateway.myOpinionRequests.size)
    }

    @Test
    fun `my review stays loaded while a refresh asks for the new one`() = runTest {
        var rating = stars(3)
        val fake = FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Found(rating) })
        val gateway = GatedRatingGateway(fake)
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))
        runCurrent()
        assertEquals(MyReview.Loaded(stars(3), null), viewModel.state.mine)

        rating = stars(4)
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        viewModel.refresh()
        runCurrent()

        assertEquals(MyReview.Loaded(stars(3), null), viewModel.state.mine)

        gate.complete(Unit)
        runCurrent()

        assertEquals(MyReview.Loaded(stars(4), null), viewModel.state.mine)
    }

    @Test
    fun `a second refresh discards the read of my review that was in flight`() = runTest {
        var rating = stars(3)
        val gateway = GatedRatingGateway(FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Found(rating) }))
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))
        runCurrent()
        assertEquals(MyReview.Loaded(stars(3), null), viewModel.state.mine)

        // Primer refresh: su lectura (nota 1) queda en vuelo.
        rating = stars(1)
        val firstGate = CompletableDeferred<Unit>()
        gateway.gate = firstGate
        viewModel.refresh()
        runCurrent()

        // Segundo refresh: cancela la anterior y trae la suya (nota 5).
        rating = stars(5)
        val secondGate = CompletableDeferred<Unit>()
        gateway.gate = secondGate
        viewModel.refresh()
        runCurrent()
        assertEquals(3, gateway.ratingCalls)

        firstGate.complete(Unit)
        runCurrent()
        assertEquals(MyReview.Loaded(stars(3), null), viewModel.state.mine)

        secondGate.complete(Unit)
        runCurrent()
        assertEquals(MyReview.Loaded(stars(5), null), viewModel.state.mine)
    }

    @Test
    fun `a refresh while my review failed asks again and ends loaded`() = runTest {
        var answer: MyRatingOutcome = MyRatingOutcome.Unreachable
        val gateway = FakeCourseOpinionGateway(myRatingAnswer = { answer })
        val viewModel = eligibleViewModel(gateway)
        runCurrent()
        assertEquals(MyReview.Failed, viewModel.state.mine)

        answer = MyRatingOutcome.Found(stars(4))
        viewModel.refresh()
        assertEquals(MyReview.Loading, viewModel.state.mine)
        runCurrent()

        assertEquals(MyReview.Loaded(stars(4), null), viewModel.state.mine)
        assertEquals(2, gateway.myRatingRequests.size)
        assertEquals(2, gateway.myOpinionRequests.size)
    }

    @Test
    fun `a refresh without permission does not ask my review`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway, sessions = sessionStoreWith(null))
        runCurrent()

        viewModel.refresh()
        runCurrent()

        assertTrue(gateway.myRatingRequests.isEmpty())
        assertTrue(gateway.myOpinionRequests.isEmpty())
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }
}
