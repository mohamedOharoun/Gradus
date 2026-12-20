package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.CourseCopyStore
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.InMemoryCourseCopyStore
import es.ulpgc.pamn.dominio.course.OfflineCourseGateway
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.data.demoCourse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause

// La lógica del ReminderWorker (recordatorios.md, D7 y 4b) con almacenes en memoria. La alarma y el
// notificador falsos apuntan en el MISMO registro, para comprobar también el orden.
class NotifyDueRemindersTest {

    @Test
    fun `one due reminder is notified once with its title`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")

        fixture.notify.run()

        assertEquals(listOf(notice("graphs", "Grafos")), fixture.notified.single())
    }

    // Se insertan en otro orden y b y c empatan en fecha: el orden sale de dueReminders.
    @Test
    fun `several due reminders are notified once in due order with their titles`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("c-course", due = NOW - 3.hours, title = "Curso C")
        fixture.remind("a-course", due = NOW - 1.hours, title = "Curso A")
        fixture.remind("b-course", due = NOW - 3.hours, title = "Curso B")

        fixture.notify.run()

        val expected = listOf(notice("b-course", "Curso B"), notice("c-course", "Curso C"), notice("a-course", "Curso A"))
        assertEquals(listOf(expected), fixture.notified)
    }

    @Test
    fun `without a local copy the notice has no title`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = null)

        fixture.notify.run()

        assertEquals(listOf(notice("graphs", null)), fixture.notified.single())
    }

    @Test
    fun `if reading the copy fails the notice has no title`() = runTest {
        val fixture = Fixture(copies = FailingCourseCopyStore(IllegalStateException("disk broke"))).loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = null)

        fixture.notify.run()

        assertEquals(listOf(notice("graphs", null)), fixture.notified.single())
    }

    // El fallo de una copia no afecta a las demás: el que falla va primero y el siguiente conserva su título.
    @Test
    fun `a failing copy only drops the title of its own course`() = runTest {
        val fixture = Fixture(copies = FailingForOneCourseCopyStore(failingId = "a-course")).loggedIn()
        fixture.remind("a-course", due = NOW - 3.hours, title = "Curso A")
        fixture.remind("b-course", due = NOW - 1.hours, title = "Curso B")

        fixture.notify.run()

        assertEquals(listOf(listOf(notice("a-course", null), notice("b-course", "Curso B"))), fixture.notified)
    }

    @Test
    fun `a cancellation while reading the copy is rethrown without notifying or scheduling`() = runTest {
        val cancellation = CancellationException("stopped")
        val fixture = Fixture(copies = FailingCourseCopyStore(cancellation)).loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = null)

        val failure = runCatching { fixture.notify.run() }.exceptionOrNull()

        assertSame(cancellation, failure)
        assertTrue(fixture.events.isEmpty())
    }

    @Test
    fun `without due reminders it does not notify and schedules the next one`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW + 1.days, title = "Grafos")

        fixture.notify.run()

        assertEquals(listOf<Event>(Event.Scheduled(NOW + 1.days)), fixture.events)
    }

    @Test
    fun `without a session it does not notify and cancels`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")
        fixture.sessions.clear()

        fixture.notify.run()

        assertEquals(listOf<Event>(Event.Cancelled), fixture.events)
    }

    @Test
    fun `a paused course is not notified`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")
        fixture.pauses.setPause("graphs", EnrollmentPause(true, REMINDER_EDITED_AT))

        fixture.notify.run()

        assertEquals(listOf<Event>(Event.Cancelled), fixture.events)
    }

    @Test
    fun `a disabled reminder is not notified`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos", enabled = false)

        fixture.notify.run()

        assertEquals(listOf<Event>(Event.Cancelled), fixture.events)
    }

    // sync() hace REPLACE sobre el trabajo en marcha: si fuera antes, el aviso se perdería.
    @Test
    fun `it notifies first and then schedules`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")
        fixture.remind("trees", due = NOW + 1.days, title = "Árboles")

        fixture.notify.run()

        assertEquals(
            listOf(Event.Notified(listOf(notice("graphs", "Grafos"))), Event.Scheduled(NOW + 1.days)),
            fixture.events,
        )
    }

    @Test
    fun `it schedules the earliest future reminder`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")
        fixture.remind("trees", due = NOW + 2.days, title = "Árboles")
        fixture.remind("sets", due = NOW + 1.days, title = "Conjuntos")

        fixture.notify.run()

        assertEquals(Event.Scheduled(NOW + 1.days), fixture.events.last())
    }

    // Lo ya vencido no se vuelve a programar: si quedara para «ahora», el aviso se repetiría.
    @Test
    fun `with only due reminders it notifies and then cancels`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")

        fixture.notify.run()

        assertEquals(listOf(Event.Notified(listOf(notice("graphs", "Grafos"))), Event.Cancelled), fixture.events)
    }

    @Test
    fun `a reminder due exactly now is notified and not scheduled again`() = runTest {
        val fixture = Fixture().loggedIn()
        fixture.remind("graphs", due = NOW, title = "Grafos")

        fixture.notify.run()

        assertEquals(listOf(Event.Notified(listOf(notice("graphs", "Grafos"))), Event.Cancelled), fixture.events)
    }

    @Test
    fun `if notifying fails the exception propagates and nothing is scheduled`() = runTest {
        val broken = IllegalStateException("notifier broke")
        val fixture = Fixture(notifierFailure = broken).loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours, title = "Grafos")
        fixture.remind("trees", due = NOW + 1.days, title = "Árboles")

        val failure = runCatching { fixture.notify.run() }.exceptionOrNull()

        assertSame(broken, failure)
        assertTrue(fixture.events.isEmpty())
    }
}

private val NOW = Instant.parse("2026-12-15T10:00:00Z")

private val ANA = Session(
    token = "token-ana",
    expiresAt = "2099-01-01T00:00:00Z",
    account = Account(id = "ana", name = "Ana", email = "ana@example.com", createdAt = "2026-01-01T00:00:00Z"),
)

private fun notice(courseId: String, title: String?) = ReminderNotice(courseId, title)

private sealed interface Event {
    data class Notified(val notices: List<ReminderNotice>) : Event
    data class Scheduled(val at: Instant) : Event
    data object Cancelled : Event
}

private class Fixture(
    val copies: CourseCopyStore = InMemoryCourseCopyStore(),
    notifierFailure: Throwable? = null,
) {
    private val clock = object : Clock {
        override fun now(): Instant = NOW
    }
    val events = mutableListOf<Event>()
    val notified: List<List<ReminderNotice>> get() = events.filterIsInstance<Event.Notified>().map { it.notices }

    val sessions = InMemorySessionStore()
    val pauses = InMemoryProgressStore(sessions)
    private val reminders = InMemoryReminderStore(sessions)

    private val alarm = object : ReminderAlarmScheduler {
        override fun schedule(at: Instant) {
            events += Event.Scheduled(at)
        }

        override fun cancel() {
            events += Event.Cancelled
        }
    }
    private val notifier = ReminderNotifier { notices ->
        if (notifierFailure != null) throw notifierFailure
        events += Event.Notified(notices)
    }

    val notify = NotifyDueReminders(
        reminders = reminders,
        pauses = pauses,
        copies = copies,
        notifier = notifier,
        sync = SyncReminderSchedule(reminders, pauses, alarm, clock),
        clock = clock,
    )

    suspend fun loggedIn(): Fixture = apply { sessions.save(ANA) }

    // Inscribe el curso (sin eso no se puede pausar), guarda su recordatorio y, si hay título, una
    // copia local válida a través de OfflineCourseGateway (decodeCourseVersion es internal).
    suspend fun remind(courseId: String, due: Instant, title: String?, enabled: Boolean = true) {
        pauses.enroll(courseId)
        reminders.update(courseId) { CourseReminder(courseId, enabled, ReminderState(nextDueAt = due), updatedAt = REMINDER_EDITED_AT) }
        if (title != null) {
            val course = demoCourse.copy(id = courseId, title = title)
            OfflineCourseGateway(FakeCourseGateway(listOf(course)), copies).course(courseId)
        }
    }
}

// Falla al leer solo la copia de `failingId`; el resto lo delega en un almacén en memoria.
private class FailingForOneCourseCopyStore(
    private val failingId: String,
    private val delegate: CourseCopyStore = InMemoryCourseCopyStore(),
) : CourseCopyStore {
    override suspend fun save(courseId: String, json: String) = delegate.save(courseId, json)
    override suspend fun load(courseId: String): String? =
        if (courseId == failingId) throw IllegalStateException("disk broke") else delegate.load(courseId)
}

private class FailingCourseCopyStore(private val failure: Throwable) : CourseCopyStore {
    override suspend fun save(courseId: String, json: String) = Unit
    override suspend fun load(courseId: String): String = throw failure
}
