package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.days

// CoursePauseStore en RoomProgressStore (recordatorios.md, D6 / 3b).
@RunWith(AndroidJUnit4::class)
class RoomCoursePauseTest {

    @get:Rule
    val progress = RoomProgressRule()

    @Test
    fun enrolling_starts_unpaused() = runTest {
        progress.enrolledAsAna(GRAPHS)

        assertFalse(progress.store.paused(GRAPHS).first())
        assertEquals(emptySet<String>(), progress.store.pausedCourseIds().first())
    }

    @Test
    fun pausing_and_resuming_are_seen_in_paused_and_pausedCourseIds() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val seenPaused = listenTo(progress.store.paused(GRAPHS))
        val seenIds = listenTo(progress.store.pausedCourseIds())
        assertFalse(seenPaused.receive())
        assertEquals(emptySet<String>(), seenIds.receive())

        progress.store.setPaused(GRAPHS, paused = true)
        assertTrue(seenPaused.receive())
        assertEquals(setOf(GRAPHS), seenIds.receive())

        progress.store.setPaused(GRAPHS, paused = false)
        assertFalse(seenPaused.receive())
        assertEquals(emptySet<String>(), seenIds.receive())
    }

    @Test
    fun pausing_one_course_does_not_affect_another_course_or_another_user() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)

        progress.store.setPaused(GRAPHS, paused = true)

        assertTrue(progress.store.paused(GRAPHS).first())
        assertFalse(progress.store.paused(TREES).first())
        assertEquals(setOf(GRAPHS), progress.store.pausedCourseIds().first())

        progress.logInAs(BETO)
        progress.store.enroll(GRAPHS)

        assertFalse(progress.store.paused(GRAPHS).first())
        assertEquals(emptySet<String>(), progress.store.pausedCourseIds().first())
    }

    @Test
    fun without_session_paused_emits_false_and_ends() = runTest {
        assertEquals(listOf(false), progress.store.paused(GRAPHS).toList())
    }

    @Test
    fun without_session_pausedCourseIds_emits_empty_and_ends() = runTest {
        assertEquals(listOf(emptySet<String>()), progress.store.pausedCourseIds().toList())
    }

    @Test
    fun without_session_setPaused_throws_IllegalStateException() = runTest {
        val failure = failureOf { progress.store.setPaused(GRAPHS, paused = true) }

        assertIsThePortFailure(failure)
    }

    @Test
    fun session_is_read_when_listening_starts_not_when_flow_is_created() = runTest {
        val paused = progress.store.paused(GRAPHS)
        val pausedIds = progress.store.pausedCourseIds()

        progress.enrolledAsAna(GRAPHS)
        progress.store.setPaused(GRAPHS, paused = true)

        assertTrue(paused.first())
        assertEquals(setOf(GRAPHS), pausedIds.first())
    }

    @Test
    fun who_listens_keeps_the_user_it_started_with() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val seenPaused = listenTo(progress.store.paused(GRAPHS))
        val seenIds = listenTo(progress.store.pausedCourseIds())
        assertFalse(seenPaused.receive())
        assertEquals(emptySet<String>(), seenIds.receive())

        progress.logInAs(BETO)
        progress.store.enroll(TREES)
        progress.store.setPaused(TREES, paused = true)

        // Centinela de Ana distinto de los valores de Beto (TREES pausado): no se cuela nada de Beto.
        progress.logInAs(ANA)
        progress.store.setPaused(GRAPHS, paused = true)
        assertTrue(seenPaused.receive())
        assertEquals(setOf(GRAPHS), seenIds.receive())
    }

    @Test
    fun setPaused_without_enrollment_does_nothing_and_does_not_create_row() = runTest {
        progress.logInAs(ANA)

        progress.store.setPaused(GRAPHS, paused = true)
        progress.store.setPaused(GRAPHS, paused = false)

        assertFalse(progress.store.paused(GRAPHS).first())
        assertEquals(emptySet<String>(), progress.store.pausedCourseIds().first())
        assertFalse(progress.store.enrolled(GRAPHS).first())
        assertEquals(0, progress.rowCount("enrollments"))
    }

    // Repetir el mismo valor, dominar un módulo o pausar otro curso no vuelve a emitir en paused:
    // el cambio centinela (reanudar GRAPHS) debe ser el siguiente valor recibido.
    @Test
    fun pausing_twice_or_mastering_a_module_does_not_announce_again() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        val seenPaused = listenTo(progress.store.paused(GRAPHS))
        val seenIds = listenTo(progress.store.pausedCourseIds())
        assertFalse(seenPaused.receive())
        assertEquals(emptySet<String>(), seenIds.receive())

        progress.store.setPaused(GRAPHS, paused = false)
        progress.store.setPaused(GRAPHS, paused = true)
        assertTrue(seenPaused.receive())
        assertEquals(setOf(GRAPHS), seenIds.receive())

        progress.store.setPaused(GRAPHS, paused = true)
        progress.store.markMastered(GRAPHS, "bfs")
        progress.store.setPaused(TREES, paused = true)
        assertEquals(setOf(GRAPHS, TREES), seenIds.receive())

        progress.store.setPaused(GRAPHS, paused = false)
        assertFalse(seenPaused.receive())
        assertEquals(setOf(TREES), seenIds.receive())
    }

    // Con la inscripción ya sincronizada (pending = false), pausar y reanudar conservan los
    // dominados y no vuelven a poner nada en la cola de subida.
    @Test
    fun pausing_synced_enrollment_keeps_mastered_and_leaves_nothing_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.store.markMastered(GRAPHS, "bfs")
        val uploaded = progress.store.pending(ANA)
        progress.store.settle(ANA, sent = uploaded, remote = uploaded)
        assertTrue(progress.store.pending(ANA).isEmpty)

        progress.store.setPaused(GRAPHS, paused = true)
        assertTrue(progress.store.enrolled(GRAPHS).first())
        assertEquals(setOf("bfs"), progress.store.mastered(GRAPHS).first())
        assertTrue(progress.store.pending(ANA).isEmpty)

        progress.store.setPaused(GRAPHS, paused = false)
        assertTrue(progress.store.pending(ANA).isEmpty)
    }

    // Con la inscripción aún sin subir (pending = true), pausar ni reanudar la sacan de la cola.
    @Test
    fun pausing_unsynced_enrollment_keeps_it_pending() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.store.markMastered(GRAPHS, "bfs")
        assertEquals(listOf(GRAPHS), progress.store.pending(ANA).enrollments.map { it.enrollment.courseId })

        progress.store.setPaused(GRAPHS, paused = true)
        assertEquals(listOf(GRAPHS), progress.store.pending(ANA).enrollments.map { it.enrollment.courseId })
        assertEquals(listOf("bfs"), progress.store.pending(ANA).enrollments.single().mastered.map { it.moduleId })

        progress.store.setPaused(GRAPHS, paused = false)
        assertEquals(listOf(GRAPHS), progress.store.pending(ANA).enrollments.map { it.enrollment.courseId })
    }

    @Test
    fun enrolling_again_and_settling_keep_pause() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.store.setPaused(GRAPHS, paused = true)

        progress.store.enroll(GRAPHS)
        assertTrue(progress.store.paused(GRAPHS).first())

        val sent = progress.store.pending(ANA)
        progress.store.settle(ANA, sent = sent, remote = sent)
        assertTrue(progress.store.paused(GRAPHS).first())

        val empty = progress.store.pending(BETO)
        progress.store.settle(ANA, sent = sent, remote = empty)
        assertTrue(progress.store.paused(GRAPHS).first())
        assertEquals(setOf(GRAPHS), progress.store.pausedCourseIds().first())
    }

    @Test
    fun unenrolling_and_enrolling_again_starts_unpaused() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.store.setPaused(GRAPHS, paused = true)

        progress.store.unenroll(ANA, GRAPHS)
        assertFalse(progress.store.paused(GRAPHS).first())
        assertEquals(emptySet<String>(), progress.store.pausedCourseIds().first())

        progress.store.enroll(GRAPHS)
        assertFalse(progress.store.paused(GRAPHS).first())
        assertEquals(emptySet<String>(), progress.store.pausedCourseIds().first())
    }

    @Test
    fun pausing_and_resuming_keep_enrollment_date() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val before = progress.store.enrollments().first()

        progress.clock.time = START + 1.days
        progress.store.setPaused(GRAPHS, paused = true)
        assertEquals(before, progress.store.enrollments().first())

        progress.clock.time = START + 2.days
        progress.store.setPaused(GRAPHS, paused = false)
        assertEquals(before, progress.store.enrollments().first())
    }
}
