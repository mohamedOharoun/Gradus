package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant

// El gateway falso para los tests de ProgressSync: devuelve lo configurado y recuerda lo que recibió.
class FakeProgressGatewayTest {

    private val session = sessionOf("u1")
    private val pending = ProgressSnapshot(
        listOf(EnrollmentSnapshot(Enrollment("c1", Instant.parse("2026-11-24T10:00:00Z")), emptyList(), null, null)),
    )

    private fun sessionOf(userId: String, token: String = "tok-secreto-123") = Session(
        token = token,
        expiresAt = "2026-12-01T00:00:00Z",
        account = Account(userId, "Ana", "ana@ulpgc.es", "2026-11-17T10:00:00Z"),
    )

    @Test
    fun `by default it answers synced with nothing`() = runTest {
        val outcome = FakeProgressGateway().sync(session, pending)
        assertEquals(SyncOutcome.Synced(SyncResponse(ProgressSnapshot(emptyList()), emptyList())), outcome)
    }

    @Test
    fun `it answers what it is told for every outcome`() = runTest {
        listOf(SyncOutcome.SessionExpired, SyncOutcome.Unreachable, SyncOutcome.ServerFailure).forEach { wanted ->
            assertEquals(wanted, FakeProgressGateway(answer = { _, _ -> wanted }).sync(session, pending))
        }
    }

    @Test
    fun `it can answer a synced response with content`() = runTest {
        val response = SyncResponse(pending, listOf(SkippedProgress.WholeEnrollment("c9", "COURSE_NOT_FOUND")))
        val gateway = FakeProgressGateway(answer = { _, _ -> SyncOutcome.Synced(response) })
        assertEquals(SyncOutcome.Synced(response), gateway.sync(session, pending))
    }

    @Test
    fun `the answer can depend on the session and on what is sent`() = runTest {
        val gateway = FakeProgressGateway(answer = { s, sent ->
            if (s.account.id == "u1" && !sent.isEmpty) SyncOutcome.Unreachable else SyncOutcome.SessionExpired
        })
        assertEquals(SyncOutcome.Unreachable, gateway.sync(session, pending))
        assertEquals(SyncOutcome.SessionExpired, gateway.sync(sessionOf("u2"), pending))
        assertEquals(SyncOutcome.SessionExpired, gateway.sync(session, ProgressSnapshot(emptyList())))
    }

    // La respuesta puede suspender (los tests de ProgressSync deciden cuándo llega) y la llamada
    // queda apuntada antes de responder.
    @Test
    fun `the answer can suspend and the call is remembered while it waits`() = runTest {
        val gate = CompletableDeferred<SyncOutcome>()
        val gateway = FakeProgressGateway(answer = { _, _ -> gate.await() })
        val outcome = async { gateway.sync(session, pending) }
        yield()
        assertEquals(listOf(SyncCall("u1", pending)), gateway.calls)
        gate.complete(SyncOutcome.Unreachable)
        assertEquals(SyncOutcome.Unreachable, outcome.await())
    }

    @Test
    fun `it remembers the user and what was sent in order`() = runTest {
        val gateway = FakeProgressGateway()
        val empty = ProgressSnapshot(emptyList())
        gateway.sync(session, pending)
        gateway.sync(sessionOf("u2"), empty)
        assertEquals(listOf(SyncCall("u1", pending), SyncCall("u2", empty)), gateway.calls)
    }

    @Test
    fun `it has no calls before being used`() {
        assertEquals(emptyList(), FakeProgressGateway().calls)
    }

    // Lo que recuerda no guarda el token: ni en el objeto ni en su texto.
    @Test
    fun `what it remembers never shows the token`() = runTest {
        val gateway = FakeProgressGateway()
        gateway.sync(session, pending)
        assertFalse("tok-secreto-123" in gateway.calls.toString())
        assertFalse("tok-secreto-123" in gateway.toString())
    }

    @Test
    fun `it preserves pause and reminder in calls and synced answers`() = runTest {
        val pause = EnrollmentPause(paused = true, updatedAt = Instant.parse("2026-11-24T11:00:00Z"))
        val reminder = CourseReminder(
            courseId = "c1",
            enabled = true,
            state = ReminderState(
                nextDueAt = Instant.parse("2099-01-01T19:00:00Z"),
                lastReviewedAt = Instant.parse("2026-11-24T10:30:00Z"),
                memory = MemoryState(repetitions = 2, lapses = 1, intervalDays = 6, easeFactor = 2.6, leitnerBox = 2, fsrs = FsrsMemory(4.5, 5.2)),
            ),
            updatedAt = Instant.parse("2026-11-24T11:05:00Z"),
        )
        val snapshot = ProgressSnapshot(
            listOf(EnrollmentSnapshot(Enrollment("c1", Instant.parse("2026-11-24T10:00:00Z")), emptyList(), pause, reminder)),
        )
        val gateway = FakeProgressGateway(answer = { _, sent -> SyncOutcome.Synced(SyncResponse(sent, emptyList())) })

        val outcome = gateway.sync(session, snapshot)

        assertEquals(listOf(SyncCall("u1", snapshot)), gateway.calls)
        assertEquals(SyncOutcome.Synced(SyncResponse(snapshot, emptyList())), outcome)
    }
}
