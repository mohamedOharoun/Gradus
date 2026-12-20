package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

// Solo cubre filas SIN fecha de pausa (paused_updated_at = null): ahí `paused` (v4) es solo local y
// settle no lo sobrescribe (INSERT OR IGNORE + UPDATE de la fecha), llegue el curso en remote o vaya
// en sent. La fusión LWW de las pausas con fecha está en RoomSettleInFlightTest.
@RunWith(AndroidJUnit4::class)
class RoomSettlePausedTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val dao get() = progress.dao

    private val pausedLocal = EnrollmentEntity(ANA, GRAPHS, START, pending = true, paused = true)
    private val nothing = ProgressRows(emptyList(), emptyList())

    @Test
    fun settle_keeps_paused_when_the_course_comes_in_remote() = runTest {
        dao.insertEnrollment(pausedLocal)
        val fromServer = EnrollmentEntity(ANA, GRAPHS, START - 5.minutes, pending = false)

        dao.settle(sent = nothing, remote = ProgressRows(listOf(fromServer), emptyList()))

        // La fecha más antigua sí se adopta; paused no cambia.
        assertEquals(pausedLocal.copy(enrolledAt = START - 5.minutes), dao.enrollment(ANA, GRAPHS))
    }

    @Test
    fun settle_keeps_paused_when_the_course_goes_in_sent() = runTest {
        dao.insertEnrollment(pausedLocal)

        // Sin fecha de pausa (paused_updated_at = null) no se envía pausa: lo enviado lleva paused = false.
        val sent = ProgressRows(listOf(pausedLocal.copy(paused = false)), emptyList())

        dao.settle(sent = sent, remote = nothing)

        assertEquals(pausedLocal.copy(pending = false), dao.enrollment(ANA, GRAPHS))
    }

    @Test
    fun settle_keeps_paused_and_unqueues_when_the_course_goes_in_sent_and_comes_in_remote() = runTest {
        dao.insertEnrollment(pausedLocal)
        val sent = ProgressRows(listOf(pausedLocal.copy(paused = false)), emptyList())
        val fromServer = EnrollmentEntity(ANA, GRAPHS, START, pending = false)

        dao.settle(sent = sent, remote = ProgressRows(listOf(fromServer), emptyList()))

        assertEquals(pausedLocal.copy(pending = false), dao.enrollment(ANA, GRAPHS))
    }

    @Test
    fun settle_adds_a_new_remote_course_not_paused() = runTest {
        dao.insertEnrollment(pausedLocal)
        val newFromServer = EnrollmentEntity(ANA, TREES, START, pending = false)

        dao.settle(sent = nothing, remote = ProgressRows(listOf(newFromServer), emptyList()))

        assertEquals(false, dao.enrollment(ANA, TREES)?.paused)
        assertEquals(true, dao.enrollment(ANA, GRAPHS)?.paused)
    }
}
