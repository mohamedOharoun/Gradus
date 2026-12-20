package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.InMemoryCourseCopyStore
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Clock
import kotlin.time.Instant

// Apoyo común de los tests de la alarma y del worker de recordatorios (recordatorios.md, 4b).

internal val REMINDER_TEST_SESSION = Session(
    token = "token-ana",
    expiresAt = "2099-01-01T00:00:00Z",
    account = Account(id = "ana", name = "Ana", email = "ana@example.com", createdAt = "2026-01-01T00:00:00Z"),
)

internal val REMINDER_TEST_SESSION_BETO = Session(
    token = "token-beto",
    expiresAt = "2099-01-01T00:00:00Z",
    account = Account(id = "beto", name = "Beto", email = "beto@example.com", createdAt = "2026-01-01T00:00:00Z"),
)

// Reloj que el test mueve a mano. @Volatile: el worker lo lee desde otro hilo.
internal class MutableTestClock(@Volatile var current: Instant) : Clock {
    override fun now(): Instant = current
}

// Alarma que no hace nada: para los tests en los que solo importa el aviso.
internal object NoAlarm : ReminderAlarmScheduler {
    override fun schedule(at: Instant) = Unit
    override fun cancel() = Unit
}

internal data class Scheduled(val at: Instant)
internal data object Cancelled

internal class RecordingAlarm : ReminderAlarmScheduler {
    val events = mutableListOf<Any>()

    override fun schedule(at: Instant) {
        events += Scheduled(at)
    }

    override fun cancel() {
        events += Cancelled
    }
}

// NotifyDueReminders con almacenes en memoria y un notificador que apunta lo que recibe.
internal class ReminderWorkFixture(
    clock: Clock,
    alarm: ReminderAlarmScheduler = NoAlarm,
    reminderStore: (SessionStore) -> ReminderStore = ::InMemoryReminderStore,
) {
    val sessions = InMemorySessionStore()
    private val pauses = InMemoryProgressStore(sessions)
    private val reminders = reminderStore(sessions)

    // Thread-safe: el worker escribe desde su hilo y el test lee desde el suyo.
    val notified: MutableList<List<ReminderNotice>> = CopyOnWriteArrayList()

    val sync = SyncReminderSchedule(reminders, pauses, alarm, clock)
    val notify = NotifyDueReminders(
        reminders = reminders,
        pauses = pauses,
        copies = InMemoryCourseCopyStore(),
        notifier = { notices -> notified += notices },
        sync = sync,
        clock = clock,
    )

    suspend fun loggedIn(): ReminderWorkFixture = apply { sessions.save(REMINDER_TEST_SESSION) }

    suspend fun remind(courseId: String, due: Instant) {
        pauses.enroll(courseId)
        reminders.update(courseId) { CourseReminder(courseId, enabled = true, state = ReminderState(nextDueAt = due), updatedAt = REMINDER_EDITED_AT) }
    }
}
