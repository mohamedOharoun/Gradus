package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// Consultas puras sobre los recordatorios (recordatorios.md, D7): Inicio pinta los vencidos y la
// alarma se programa para el siguiente futuro. Solo cuentan los activados y sin pausar.

// Los vencidos, del más antiguo al más reciente; a igual fecha, por id para que el orden sea estable.
fun dueReminders(
    reminders: List<CourseReminder>,
    pausedCourseIds: Set<String>,
    now: Instant,
): List<CourseReminder> =
    reminders.active(pausedCourseIds)
        .filter { it.state.isDue(now) }
        .sortedWith(compareBy<CourseReminder> { it.state.nextDueAt }.thenBy { it.courseId })

// Estrictamente posterior a `now`: lo ya vencido se ve en Inicio y no vuelve a avisar.
fun nextTriggerInstant(
    reminders: List<CourseReminder>,
    pausedCourseIds: Set<String>,
    now: Instant,
): Instant? =
    reminders.active(pausedCourseIds)
        .map { it.state.nextDueAt }
        .filter { it > now }
        .minOrNull()

private fun List<CourseReminder>.active(pausedCourseIds: Set<String>): List<CourseReminder> =
    filter { it.enabled && it.courseId !in pausedCourseIds }
