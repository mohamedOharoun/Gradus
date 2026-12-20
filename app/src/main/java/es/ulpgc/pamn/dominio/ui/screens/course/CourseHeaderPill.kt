package es.ulpgc.pamn.dominio.ui.screens.course

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderState
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.status
import kotlin.time.Instant

// Qué píldora de estado se muestra bajo la barra de progreso en la cabecera del curso
// (docs/tareas/mejoras-recordatorios.md, paso 3, decisión D3). Si no hay pausa ni recordatorio activo,
// la función pura devuelve null y la píldora no ocupa sitio.
sealed interface CourseHeaderPill {
    data object Paused : CourseHeaderPill
    data object Due : CourseHeaderPill
    data class Next(val at: Instant, val now: Instant) : CourseHeaderPill
}

// Regla pura para decidir la píldora:
// 1. La pausa manda (incluso si el curso no tiene recordatorio o lo tiene desactivado).
// 2. Sin pausa, solo cuenta el recordatorio del propio curso, delegando el vencimiento en CourseReminderState.
fun courseHeaderPillOf(
    courseId: String,
    reminder: CourseReminder?,
    paused: Boolean,
    now: Instant,
): CourseHeaderPill? {
    if (paused) return CourseHeaderPill.Paused
    val courseReminder = reminder?.takeIf { it.courseId == courseId } ?: return null
    val status = CourseReminderState(
        enabled = courseReminder.enabled,
        nextDueAt = courseReminder.state.nextDueAt,
        now = now,
    ).status(paused = false)
    return when (status) {
        CourseReminderStatus.Due -> CourseHeaderPill.Due
        is CourseReminderStatus.Next -> CourseHeaderPill.Next(status.at, now)
        CourseReminderStatus.Off, CourseReminderStatus.Muted -> null
    }
}
