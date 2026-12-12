package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Quién puede valorar (D1) y la nota y la opinión del usuario.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseOpinionsReviewerTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun FakeCourseOpinionGateway.mineRequests() = myRatingRequests.size to myOpinionRequests.size

    // --- Los cinco casos de permiso ---

    @Test
    fun `without a session nobody can review and my review is not asked`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = false), sessionStoreWith(null))

        runCurrent()

        assertEquals(ReviewEligibility.NO_SESSION, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(0 to 0, gateway.mineRequests())
    }

    @Test
    fun `the author of the course cannot review`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(
            gateway, FakeEnrollmentStore(initial = false), sessionStoreWith(testSession(userId = COURSE_AUTHOR_ID)),
        )

        runCurrent()

        assertEquals(ReviewEligibility.OWN_COURSE, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(0 to 0, gateway.mineRequests())
    }

    @Test
    fun `the author enrolled in their own course still cannot review`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(
            gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession(userId = COURSE_AUTHOR_ID)),
        )

        runCurrent()

        assertEquals(ReviewEligibility.OWN_COURSE, viewModel.state.eligibility)
        assertEquals(0 to 0, gateway.mineRequests())
    }

    @Test
    fun `a student who is not enrolled cannot review`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = false), sessionStoreWith(testSession()))

        runCurrent()

        assertEquals(ReviewEligibility.NOT_ENROLLED, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(0 to 0, gateway.mineRequests())
    }

    @Test
    fun `an enrolled student who is not the author can review and my review is asked`() = runTest {
        val gateway = FakeCourseOpinionGateway(
            myRatingAnswer = { MyRatingOutcome.Found(stars(4)) },
            myOpinionAnswer = { MyOpinionOutcome.Found(ownOpinion("Muy bueno")) },
        )
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))

        runCurrent()

        assertEquals(ReviewEligibility.CAN_REVIEW, viewModel.state.eligibility)
        assertEquals(MyReview.Loaded(stars(4), ownOpinion("Muy bueno")), viewModel.state.mine)
        assertEquals(1 to 1, gateway.mineRequests())
    }

    @Test
    fun `a course without a known author does not block the review`() = runTest {
        val viewModel = buildViewModel(
            enrollment = FakeEnrollmentStore(initial = true),
            sessions = sessionStoreWith(testSession()),
            authorId = null,
        )

        runCurrent()

        assertEquals(ReviewEligibility.CAN_REVIEW, viewModel.state.eligibility)
    }

    @Test
    fun `the card stays hidden until the enrollment flow answers`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val enrollment = FakeEnrollmentStore(initial = null)
        val viewModel = buildViewModel(gateway, enrollment, sessionStoreWith(testSession()))

        assertEquals(ReviewEligibility.NO_SESSION, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        runCurrent()
        assertEquals(ReviewEligibility.NO_SESSION, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(0 to 0, gateway.mineRequests())

        enrollment.emit(true)
        runCurrent()

        assertEquals(ReviewEligibility.CAN_REVIEW, viewModel.state.eligibility)
        assertEquals(1 to 1, gateway.mineRequests())
    }

    @Test
    fun `before the first run an enrolled student with a session still has no card`() = runTest {
        val viewModel = buildViewModel(
            enrollment = FakeEnrollmentStore(initial = true), sessions = sessionStoreWith(testSession()),
        )

        assertEquals(ReviewEligibility.NO_SESSION, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    // --- Mi nota y mi opinión ---

    @Test
    fun `the review is loading while the answers travel and loaded when they arrive`() = runTest {
        val gateway = GatedRatingGateway(FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Found(stars(2)) }))
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))

        runCurrent()
        assertEquals(MyReview.Loading, viewModel.state.mine)

        gate.complete(Unit)
        runCurrent()

        assertEquals(MyReview.Loaded(stars(2), null), viewModel.state.mine)
    }

    @Test
    fun `a student who has not rated or written anything gets a loaded review with nothing`() = runTest {
        val viewModel = buildViewModel(
            enrollment = FakeEnrollmentStore(initial = true), sessions = sessionStoreWith(testSession()),
        )

        runCurrent()

        assertEquals(MyReview.Loaded(null, null), viewModel.state.mine)
    }

    @Test
    fun `the rating and the opinion are asked at the same time`() = runTest {
        val fake = FakeCourseOpinionGateway()
        val gateway = GatedRatingGateway(fake)
        gateway.gate = CompletableDeferred()
        buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))

        runCurrent()

        assertEquals(1, gateway.ratingCalls)
        assertEquals(1, fake.myOpinionRequests.size)
    }

    @Test
    fun `if one of the two reads fails my review is failed`() = runTest {
        val failures = listOf(
            MyRatingOutcome.Unreachable to MyOpinionOutcome.Found(null),
            MyRatingOutcome.ServerFailure to MyOpinionOutcome.Found(null),
            MyRatingOutcome.NotFound to MyOpinionOutcome.Found(null),
            MyRatingOutcome.Found(null) to MyOpinionOutcome.Unreachable,
            MyRatingOutcome.Found(null) to MyOpinionOutcome.ServerFailure,
        )
        failures.forEach { (rating, opinion) ->
            val gateway = FakeCourseOpinionGateway(myRatingAnswer = { rating }, myOpinionAnswer = { opinion })
            val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessionStoreWith(testSession()))

            runCurrent()

            assertEquals("$rating / $opinion", MyReview.Failed, viewModel.state.mine)
        }
    }

    // --- El Flow de inscripción cambia ---

    @Test
    fun `when the student enrolls my review is asked once`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val enrollment = FakeEnrollmentStore(initial = false)
        val viewModel = buildViewModel(gateway, enrollment, sessionStoreWith(testSession()))
        runCurrent()
        assertEquals(0 to 0, gateway.mineRequests())

        enrollment.emit(true)
        runCurrent()
        assertEquals(ReviewEligibility.CAN_REVIEW, viewModel.state.eligibility)
        assertEquals(1 to 1, gateway.mineRequests())

        enrollment.emit(true)
        runCurrent()
        assertEquals(1 to 1, gateway.mineRequests())
    }

    @Test
    fun `when the student leaves the course the card goes away`() = runTest {
        val gateway = FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Found(stars(4)) })
        val enrollment = FakeEnrollmentStore(initial = true)
        val viewModel = buildViewModel(gateway, enrollment, sessionStoreWith(testSession()))
        runCurrent()
        assertTrue(viewModel.state.mine is MyReview.Loaded)

        enrollment.emit(false)
        runCurrent()

        assertEquals(ReviewEligibility.NOT_ENROLLED, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(1 to 1, gateway.mineRequests())
    }

    @Test
    fun `an answer that arrives after the student left the course is discarded`() = runTest {
        val gateway = GatedRatingGateway(FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Found(stars(4)) }))
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val enrollment = FakeEnrollmentStore(initial = true)
        val viewModel = buildViewModel(gateway, enrollment, sessionStoreWith(testSession()))
        runCurrent()
        assertEquals(MyReview.Loading, viewModel.state.mine)

        enrollment.emit(false)
        runCurrent()
        gate.complete(Unit)
        runCurrent()

        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    @Test
    fun `each time the student enrolls again my review is asked again`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val enrollment = FakeEnrollmentStore(initial = false)
        buildViewModel(gateway, enrollment, sessionStoreWith(testSession()))
        runCurrent()

        enrollment.emit(true)
        runCurrent()
        enrollment.emit(false)
        runCurrent()
        enrollment.emit(true)
        runCurrent()

        assertEquals(2 to 2, gateway.mineRequests())
    }

    @Test
    fun `a flow that finishes without a session is not an error`() = runTest {
        val gateway = FakeCourseOpinionGateway()
        val viewModel = buildViewModel(gateway, FinishedEnrollmentStore(), InMemorySessionStore())

        runCurrent()

        assertEquals(ReviewEligibility.NO_SESSION, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(0 to 0, gateway.mineRequests())
        assertTrue(viewModel.state.content is OpinionsContent.Ready)
    }

    // --- 401 ---

    private suspend fun expiredSetup(
        rating: MyRatingOutcome,
        opinion: MyOpinionOutcome,
    ): Triple<CourseOpinionsViewModel, CountingSessionStore, FakeCourseOpinionGateway> {
        val sessions = CountingSessionStore(sessionStoreWith(testSession()))
        val gateway = FakeCourseOpinionGateway(myRatingAnswer = { rating }, myOpinionAnswer = { opinion })
        return Triple(buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessions), sessions, gateway)
    }

    @Test
    fun `a 401 in my rating clears the session once even if my opinion went well`() = runTest {
        val (viewModel, sessions, _) = expiredSetup(MyRatingOutcome.SessionExpired, MyOpinionOutcome.Found(null))

        runCurrent()

        assertNull(sessions.current())
        assertEquals(1, sessions.clears)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    @Test
    fun `a 401 in my opinion clears the session once even if my rating went well`() = runTest {
        val (viewModel, sessions, _) = expiredSetup(MyRatingOutcome.Found(stars(4)), MyOpinionOutcome.SessionExpired)

        runCurrent()

        assertNull(sessions.current())
        assertEquals(1, sessions.clears)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    @Test
    fun `a 401 in both clears the session only once`() = runTest {
        val (viewModel, sessions, _) = expiredSetup(MyRatingOutcome.SessionExpired, MyOpinionOutcome.SessionExpired)

        runCurrent()

        assertEquals(1, sessions.clears)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    @Test
    fun `a 401 keeps the eligibility and only hides my review`() = runTest {
        val (viewModel, _, _) = expiredSetup(MyRatingOutcome.SessionExpired, MyOpinionOutcome.Found(null))

        runCurrent()

        assertEquals(ReviewEligibility.CAN_REVIEW, viewModel.state.eligibility)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertTrue(viewModel.state.content is OpinionsContent.Ready)
    }

    @Test
    fun `after a 401 a refresh does not ask my review again with the expired session`() = runTest {
        val (viewModel, sessions, gateway) = expiredSetup(MyRatingOutcome.SessionExpired, MyOpinionOutcome.SessionExpired)
        runCurrent()
        assertEquals(1 to 1, gateway.mineRequests())

        viewModel.refresh()
        runCurrent()

        assertEquals(1 to 1, gateway.mineRequests())
        assertEquals(1, sessions.clears)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
        assertEquals(2, gateway.opinionRequests.size)
    }

    @Test
    fun `a 401 does not clear a session that is not the one that expired`() = runTest {
        val sessions = CountingSessionStore(sessionStoreWith(testSession(token = "old-token")))
        val fake = FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.SessionExpired })
        val gateway = GatedRatingGateway(fake)
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val viewModel = buildViewModel(gateway, FakeEnrollmentStore(initial = true), sessions)
        runCurrent()

        val newSession = testSession(token = "new-token")
        sessions.save(newSession)
        gate.complete(Unit)
        runCurrent()

        assertEquals(newSession, sessions.current())
        assertEquals(0, sessions.clears)
        assertEquals(MyReview.NotApplicable, viewModel.state.mine)
    }

    @Test
    fun `a failure that is not a 401 does not clear the session`() = runTest {
        val (viewModel, sessions, _) = expiredSetup(MyRatingOutcome.Unreachable, MyOpinionOutcome.ServerFailure)

        runCurrent()

        assertNotNull(sessions.current())
        assertEquals(0, sessions.clears)
        assertEquals(MyReview.Failed, viewModel.state.mine)
    }
}
