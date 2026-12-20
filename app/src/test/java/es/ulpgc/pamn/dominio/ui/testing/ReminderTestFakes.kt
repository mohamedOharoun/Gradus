package es.ulpgc.pamn.dominio.ui.testing

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderTime
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.RecordCoursePractice
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.course.reminder.ToggleCoursePause
import es.ulpgc.pamn.dominio.course.reminder.ToggleCourseReminder
import es.ulpgc.pamn.dominio.data.reminder.AndroidLocalReminderClock
import es.ulpgc.pamn.dominio.settings.SettingsStore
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

// Los casos de uso reales ChangeReminderTime, ToggleCoursePause, ToggleCourseReminder y RecordCoursePractice
// con almacenes en memoria y la alarma que guarda las llamadas. `sessions` debe tener la sesión guardada
// para que el almacén de recordatorios escriba.
// `pauses`: el almacén de pausas que comparten la alarma y ToggleCoursePause. Un test que también inscribe
// o lee la pausa por otro lado debe pasar ahí el mismo almacén que usa para la inscripción.
// `enrolled`: las inscripciones que mira ToggleCourseReminder al activar. Un test que inscribe debe pasar ahí
// el mismo almacén (normalmente también como `pauses`).
// `progressSync`: el disparador de sincronización que llaman los casos de uso al cambiar algo; por defecto no
// hace nada.
class ReminderTestKit(
    sessions: SessionStore,
    settings: SettingsStore,
    now: Instant = reminderTestNow,
    pauses: CoursePauseStore = InMemoryProgressStore(sessions),
    enrolled: EnrolledCourses = InMemoryProgressStore(sessions),
    progressSync: ProgressSyncTrigger = ProgressSyncTrigger {},
) {
    val reminders = InMemoryReminderStore(sessions)
    val alarm = RecordingReminderAlarm()
    private val clock = fixedClock(now)
    private val sync = SyncReminderSchedule(reminders, pauses, alarm, clock)
    val changeReminderTime = ChangeReminderTime(reminders, settings, madridReminderClock(), sync, progressSync, clock)
    val toggleCoursePause = ToggleCoursePause(pauses, sync, progressSync, clock)
    val toggleCourseReminder =
        ToggleCourseReminder(reminders, enrolled, settings, madridReminderClock(), sync, progressSync, clock)
    val recordCoursePractice =
        RecordCoursePractice(reminders, settings, madridReminderClock(), sync, progressSync, clock)
}
