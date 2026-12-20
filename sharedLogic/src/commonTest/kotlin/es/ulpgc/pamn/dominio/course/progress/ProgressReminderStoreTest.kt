package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.reminderOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

// InMemoryProgressStore como ReminderStore (sincronizacion-recordatorios.md, Paso 3): el recordatorio
// vive dentro del curso, así que conoce las inscripciones y deja pendiente de subir lo que escribe.
class ProgressReminderStoreTest {

    private val grafos = reminderOf("grafos", START + 1.days)

    @Test
    fun `a reminder written for an enrolled course is stored and pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()

        fixture.store.update("grafos") { grafos }

        assertEquals(grafos, fixture.store.reminder("grafos").first())
        assertSameSnapshot(snapshot(enrollment("grafos", START, reminder = grafos)), fixture.store.pending("ana"))
    }

    @Test
    fun `change receives the current reminder or null`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        val seen = mutableListOf<CourseReminder?>()

        fixture.store.update("grafos") { seen += it; grafos }
        fixture.store.update("grafos") { seen += it; null }

        assertEquals(listOf(null, grafos), seen)
    }

    @Test
    fun `a reminder for an unenrolled course is not written and change is not called`() = runTest {
        val fixture = ProgressFixture().loggedInAsAna()
        var called = false

        fixture.store.update("grafos") { called = true; grafos }

        assertFalse(called)
        assertNull(fixture.store.reminder("grafos").first())
        assertFalse(fixture.store.enrolled("grafos").first())
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `writing the same reminder again does not mark it pending`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.update("grafos") { grafos }
        fixture.uploadAll()

        fixture.store.update("grafos") { grafos }

        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `returning null writes nothing`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()

        fixture.store.update("grafos") { null }

        assertNull(fixture.store.reminder("grafos").first())
        assertTrue(fixture.store.pending("ana").isEmpty)
    }

    @Test
    fun `a reminder of another course is rejected and not written`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos", "arboles")

        assertFailsWith<IllegalArgumentException> { fixture.store.update("grafos") { reminderOf("arboles", START) } }

        assertNull(fixture.store.reminder("grafos").first())
        assertNull(fixture.store.reminder("arboles").first())
    }

    @Test
    fun `without session update does nothing and does not call change`() = runTest {
        val fixture = ProgressFixture()
        var called = false

        fixture.store.update("grafos") { called = true; grafos }

        assertFalse(called)
    }

    @Test
    fun `without session reminders emits empty and reminder emits null and both end`() = runTest {
        val store = ProgressFixture().store

        assertEquals(listOf(emptyList()), store.reminders().toList())
        assertEquals(listOf(null), store.reminder("grafos").toList())
    }

    @Test
    fun `reminders lists every course sorted by id and disabled ones too`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos", "arboles", "listas")
        val arboles = reminderOf("arboles", START, enabled = false)

        fixture.store.update("grafos") { grafos }
        fixture.store.update("arboles") { arboles }

        assertEquals(listOf(arboles, grafos), fixture.store.reminders().first())
    }

    @Test
    fun `another user does not see the reminders`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.update("grafos") { grafos }

        fixture.logInAs("beto")
        fixture.store.enroll("grafos")

        assertEquals(emptyList(), fixture.store.reminders().first())
    }

    @Test
    fun `unenrolling removes the pause and the reminder`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.store.update("grafos") { grafos }

        fixture.store.unenroll("ana", "grafos")
        fixture.store.enroll("grafos")

        assertNull(fixture.store.reminder("grafos").first())
        assertFalse(fixture.store.paused("grafos").first())
        assertSameSnapshot(snapshot(enrollment("grafos", START)), fixture.store.pending("ana"))
    }

    @Test
    fun `pausing again with the same state does not mark it pending nor change its date`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.store.setPause("grafos", pauseOf(true))
        fixture.uploadAll()

        fixture.store.setPause("grafos", pauseOf(true, START + 1.minutes))

        assertTrue(fixture.store.pending("ana").isEmpty)
        assertEquals(pauseOf(true), fixture.store.progressOf("ana").courses.getValue("grafos").pause)
    }

    @Test
    fun `resuming a course that was never paused writes nothing`() = runTest {
        val fixture = ProgressFixture().enrolledIn("grafos")
        fixture.uploadAll()

        fixture.store.setPause("grafos", pauseOf(false))

        assertNull(fixture.store.progressOf("ana").courses.getValue("grafos").pause)
        assertTrue(fixture.store.pending("ana").isEmpty)
    }
}
