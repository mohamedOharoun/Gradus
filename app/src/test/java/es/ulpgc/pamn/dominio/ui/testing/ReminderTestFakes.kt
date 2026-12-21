package es.ulpgc.pamn.dominio.ui.testing

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderTime
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.RecordCoursePractice
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.course.reminder.ToggleCoursePause
import es.ulpgc.pamn.dominio.course.reminder.ToggleCourseReminder
import es.ulpgc.pamn.dominio.data.reminder.AndroidLocalReminderClock
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant

// Piezas de test reutilizables de los recordatorios (pasos 5, 6 y 7). Solo hace falta un doble, el de la
// alarma: el reloj local es el real con zona fija y los almacenes son los de memoria.

// La alarma que guarda lo que se le pide, en orden.
class RecordingReminderAlarm : ReminderAlarmScheduler {
    sealed interface Event
    data class Scheduled(val at: Instant) : Event
    data object Cancelled : Event

    val events = mutableListOf<Event>()

    override fun schedule(at: Instant) {
        events += Scheduled(at)
    }

    override fun cancel() {
        events += Cancelled
    }
}

fun fixedClock(now: Instant): Clock = object : Clock {
    override fun now(): Instant = now
}

// «Ahora» de los tests: 15 de diciembre de 2026, 10:00 UTC (11:00 en Madrid).
val reminderTestNow: Instant = Instant.parse("2026-12-15T10:00:00Z")

// El reloj real de la app con la zona fija, para que los tests no dependan de la zona del ordenador.
fun madridReminderClock() = AndroidLocalReminderClock { ZoneId.of("Europe/Madrid") }

// Los casos de uso reales ChangeReminderAlgorithm, ChangeReminderTime, ToggleCoursePause,
// ToggleCourseReminder y RecordCoursePractice con almacenes en memoria y la alarma que guarda las
// llamadas. `sessions` debe tener la sesión guardada para que los almacenes escriban.
class ReminderTestKit(
    sessions: SessionStore,
    val reminderSettings: ReminderSettingsStore = InMemoryProgressStore(sessions),
    now: Instant = reminderTestNow,
    pauses: CoursePauseStore = InMemoryProgressStore(sessions),
    enrolled: EnrolledCourses = InMemoryProgressStore(sessions),
    progressSync: ProgressSyncTrigger = ProgressSyncTrigger {},
) {
    val reminders = InMemoryReminderStore(sessions)
    val alarm = RecordingReminderAlarm()
    private val clock = fixedClock(now)
    private val sync = SyncReminderSchedule(reminders, pauses, alarm, clock)
    val changeReminderAlgorithm = ChangeReminderAlgorithm(reminderSettings, progressSync, clock)
    val changeReminderTime =
        ChangeReminderTime(reminders, reminderSettings, madridReminderClock(), sync, progressSync, clock)
    val toggleCoursePause = ToggleCoursePause(pauses, sync, progressSync, clock)
    val toggleCourseReminder =
        ToggleCourseReminder(reminders, enrolled, reminderSettings, madridReminderClock(), sync, progressSync, clock)
    val recordCoursePractice =
        RecordCoursePractice(reminders, reminderSettings, madridReminderClock(), sync, progressSync, clock)
}
