package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
import es.ulpgc.pamn.dominio.ui.screens.detail.detailSessionStore
import es.ulpgc.pamn.dominio.ui.testing.ReminderTestKit
import es.ulpgc.pamn.dominio.ui.testing.reminderTestNow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT

// Piezas comunes de CourseReminderViewModelTest y CourseReminderPermissionTest.

// 19:00 en Madrid del día siguiente a reminderTestNow (invierno: 18:00 UTC): «mañana a la hora preferida».
internal val dueTomorrow: Instant = Instant.parse("2026-12-16T18:00:00Z")

// Un reloj que el test adelanta, para ver que `now` se actualiza.
internal class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
}

// Almacén de recordatorios controlado por el test (como ControlledPauseStore): no emite nada hasta llamar a
// emit(). Se usa cuando el test necesita decidir qué emite el almacén y cuándo: el estado null antes de la
// primera emisión, un recordatorio que desaparece tras una baja, que el interruptor espera al Flow y que `now`
// se lee en cada emisión.
internal class ControlledReminderStore : ReminderStore {
    private val flow = MutableSharedFlow<CourseReminder?>(replay = 1)

    suspend fun emit(reminder: CourseReminder?) {
        flow.emit(reminder)
    }

    override fun reminders(): Flow<List<CourseReminder>> = throw UnsupportedOperationException()
    override fun reminder(courseId: String): Flow<CourseReminder?> = flow
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) = Unit
}

internal fun enabledReminder(dueAt: Instant = dueTomorrow) = CourseReminder("g", enabled = true, ReminderState(nextDueAt = dueAt), updatedAt = REMINDER_EDITED_AT)

// El ViewModel con el caso de uso REAL ToggleCourseReminder, almacenes en memoria y la alarma que guarda las
// llamadas. `store` sustituye al almacén del kit (ControlledReminderStore); el caso de uso sigue escribiendo
// en kit.reminders.
internal class ReminderScene(
    val kit: ReminderTestKit,
    val clock: MutableClock,
    val viewModel: CourseReminderViewModel,
) {
    val state: CourseReminderState get() = checkNotNull(viewModel.state) { "the store has not emitted yet" }

    suspend fun stored(): CourseReminder? = kit.reminders.reminder("g").first()
}

// El ViewModel queda sin arrancar: el test decide cuándo hacer runCurrent().
internal suspend fun openReminderScene(
    enrolled: Boolean = true,
    store: ReminderStore? = null,
    seed: CourseReminder? = null,
): ReminderScene {
    val sessions = detailSessionStore()
    val progress = InMemoryProgressStore(sessions)
    if (enrolled) progress.enroll("g")
    val kit = ReminderTestKit(sessions, InMemorySettingsStore(), pauses = progress, enrolled = progress)
    if (seed != null) kit.reminders.update("g") { seed }
    val clock = MutableClock(reminderTestNow)
    val viewModel = CourseReminderViewModel("g", store ?: kit.reminders, kit.toggleCourseReminder, clock)
    return ReminderScene(kit, clock, viewModel)
}
