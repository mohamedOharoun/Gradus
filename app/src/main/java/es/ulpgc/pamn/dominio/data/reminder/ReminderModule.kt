package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.CourseCopyStore
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderTime
import es.ulpgc.pamn.dominio.course.reminder.LocalReminderClock
import es.ulpgc.pamn.dominio.course.reminder.RecordCoursePractice
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.course.reminder.ToggleCoursePause
import es.ulpgc.pamn.dominio.course.reminder.ToggleCourseReminder
import es.ulpgc.pamn.dominio.data.progress.ProgressDatabase
import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlin.time.Clock

// Facade: una sola puerta a los recordatorios (recordatorios.md, D10 y 4b). Crea UN RoomReminderStore
// y UN SyncReminderSchedule y los comparte con todos los casos de uso: el Mutex de
// SyncReminderSchedule solo evita alarmas viejas si la instancia es única.
// Recibe todo ya construido, sin Context, para probarlo con una base en memoria y una alarma falsa.
// `progressSync` es el disparador que los 4 casos de uso que cambian pausa o recordatorios llaman
// solo cuando algo cambia de verdad (sincronizacion-recordatorios.md, D5).
class ReminderModule(
    database: ProgressDatabase,
    sessions: SessionStore,
    settings: SettingsStore,
    enrolled: EnrolledCourses,
    pauses: CoursePauseStore,
    copies: CourseCopyStore,
    alarm: ReminderAlarmScheduler,
    localClock: LocalReminderClock,
    notifier: ReminderNotifier,
    progressSync: ProgressSyncTrigger,
    clock: Clock = Clock.System,
) {
    private val dao = database.courseReminderDao()
    private val store = RoomReminderStore(dao, sessions)

    val reminderStore: ReminderStore get() = store

    val syncReminderSchedule = SyncReminderSchedule(store, pauses, alarm, clock)

    val clearUserReminders: ClearUserReminders = UserRemindersCleaner(dao, syncReminderSchedule)

    val toggleCourseReminder =
        ToggleCourseReminder(store, enrolled, settings, localClock, syncReminderSchedule, progressSync, clock)

    val recordCoursePractice =
        RecordCoursePractice(store, settings, localClock, syncReminderSchedule, progressSync, clock)

    val changeReminderTime =
        ChangeReminderTime(store, settings, localClock, syncReminderSchedule, progressSync, clock)

    val toggleCoursePause = ToggleCoursePause(pauses, syncReminderSchedule, progressSync, clock)

    val notifyDueReminders = NotifyDueReminders(store, pauses, copies, notifier, syncReminderSchedule, clock)
}
