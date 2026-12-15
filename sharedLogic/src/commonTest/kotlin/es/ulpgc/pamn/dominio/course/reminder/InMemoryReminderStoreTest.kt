package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.START
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

// Contrato del puerto ReminderStore con su doble en memoria (recordatorios.md, subpaso 2b).
class InMemoryReminderStoreTest {

    private val grafos = reminderOf("grafos", START + 1.days)
    private val arboles = reminderOf("arboles", START + 2.days, enabled = false)

    private suspend fun loggedInAsAna(): ReminderFixture = ReminderFixture().also { it.progress.loggedInAsAna() }

    @Test
    fun `a user without reminders gets an empty list and null`() = runTest {
        val store = loggedInAsAna().store

        assertEquals(emptyList(), store.reminders().first())
        assertNull(store.reminder("grafos").first())
    }

    @Test
    fun `update creates the reminder and change receives null when it did not exist`() = runTest {
        val store = loggedInAsAna().store
        val received = mutableListOf<CourseReminder?>()

        store.update("grafos") { received += it; grafos }

        assertEquals(listOf<CourseReminder?>(null), received)
        assertEquals(grafos, store.reminder("grafos").first())
    }

    @Test
    fun `change receives the current reminder`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)
        val received = mutableListOf<CourseReminder?>()

        fixture.store.update("grafos") { received += it; it?.copy(enabled = false) }

        assertEquals(listOf<CourseReminder?>(grafos), received)
        assertEquals(grafos.copy(enabled = false), fixture.reminder("grafos"))
    }

    @Test
    fun `reminders include disabled ones sorted by course id`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)
        fixture.put(arboles)

        assertEquals(listOf(arboles, grafos), fixture.reminders())
    }

    @Test
    fun `change returning null writes nothing and does not announce`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)
        val seenAll = listenTo(fixture.store.reminders())
        val seenOne = listenTo(fixture.store.reminder("arboles"))

        fixture.store.update("arboles") { null }
        fixture.store.update("grafos") { null }
        advance()

        assertEquals(listOf(listOf(grafos)), seenAll)
        assertEquals(listOf<CourseReminder?>(null), seenOne)
    }

    @Test
    fun `writing the same reminder again does not announce`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)
        val seenAll = listenTo(fixture.store.reminders())
        val seenOne = listenTo(fixture.store.reminder("grafos"))

        fixture.put(grafos)
        advance()

        assertEquals(listOf(listOf(grafos)), seenAll)
        assertEquals(listOf<CourseReminder?>(grafos), seenOne)
    }

    @Test
    fun `reminder announces changes of its course only`() = runTest {
        val fixture = loggedInAsAna()
        val seen = listenTo(fixture.store.reminder("grafos"))

        fixture.put(arboles)
        advance()
        fixture.put(grafos)
        advance()

        assertEquals(listOf(null, grafos), seen)
    }

    @Test
    fun `change must keep the course id`() = runTest {
        val fixture = loggedInAsAna()

        assertFailsWith<IllegalArgumentException> { fixture.store.update("grafos") { arboles } }
        assertEquals(emptyList(), fixture.reminders())
    }

    @Test
    fun `without session reminders emits empty and ends`() = runTest {
        assertEquals(listOf(emptyList()), ReminderFixture().store.reminders().toList())
    }

    @Test
    fun `without session reminder emits null and ends`() = runTest {
        assertEquals(listOf<CourseReminder?>(null), ReminderFixture().store.reminder("grafos").toList())
    }

    @Test
    fun `without session update does nothing and does not call change`() = runTest {
        val fixture = ReminderFixture()
        var called = false

        fixture.store.update("grafos") { called = true; grafos }

        assertFalse(called)
        fixture.progress.loggedInAsAna()
        assertEquals(emptyList(), fixture.reminders())
    }

    @Test
    fun `another user does not see the reminders`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)

        fixture.progress.logInAs("beto")

        assertEquals(emptyList(), fixture.reminders())
        assertNull(fixture.reminder("grafos"))
    }

    // La lista se comprueba tras el cambio de Beto y antes del siguiente de Ana: si siguiera a
    // Beto, ya tendría su recordatorio.
    @Test
    fun `who listens keeps the user it started with`() = runTest {
        val fixture = loggedInAsAna()
        fixture.put(grafos)
        val seenAll = listenTo(fixture.store.reminders())
        val seenOne = listenTo(fixture.store.reminder("grafos"))

        fixture.progress.logInAs("beto")
        fixture.put(arboles)
        fixture.put(grafos.copy(enabled = false))
        advance()
        assertEquals(listOf(listOf(grafos)), seenAll)
        assertEquals(listOf<CourseReminder?>(grafos), seenOne)

        fixture.progress.logInAs("ana")
        fixture.put(arboles)
        advance()

        assertEquals(listOf(listOf(grafos), listOf(arboles, grafos)), seenAll)
        assertEquals(listOf<CourseReminder?>(grafos), seenOne)

        val moved = grafos.copy(state = grafos.state.copy(nextDueAt = START + 5.days))
        fixture.put(moved)
        advance()

        assertEquals(listOf(grafos, moved), seenOne)
    }

    @Test
    fun `the session is read when listening starts not when the flow is created`() = runTest {
        val fixture = ReminderFixture()
        val all = fixture.store.reminders()
        val one = fixture.store.reminder("grafos")

        fixture.progress.loggedInAsAna()
        fixture.put(grafos)

        assertEquals(listOf(grafos), all.first())
        assertEquals(grafos, one.first())
    }

    private fun <T> TestScope.listenTo(flow: Flow<T>): List<T> {
        val seen = mutableListOf<T>()
        backgroundScope.launch { flow.collect { seen.add(it) } }
        advance()
        return seen
    }

    private fun TestScope.advance() = testScheduler.runCurrent()
}
