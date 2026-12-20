package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState

// Patrón Mapper: convierte entre el modelo del dominio y la fila de Room sin perder ningún campo.
// Las fechas pasan tal cual (InstantConverter conserva los nanosegundos).

// `pending` = falta por subir: lo que escribe el estudiante es true; lo que llega del servidor, false.
fun CourseReminder.toEntity(userId: String, pending: Boolean = false): CourseReminderEntity = CourseReminderEntity(
    userId = userId,
    courseId = courseId,
    enabled = enabled,
    nextDueAt = state.nextDueAt,
    lastReviewedAt = state.lastReviewedAt,
    repetitions = state.memory.repetitions,
    lapses = state.memory.lapses,
    intervalDays = state.memory.intervalDays,
    easeFactor = state.memory.easeFactor,
    leitnerBox = state.memory.leitnerBox,
    fsrsStability = state.memory.fsrs?.stability,
    fsrsDifficulty = state.memory.fsrs?.difficulty,
    updatedAt = updatedAt,
    pending = pending,
)

// Los require de MemoryState y FsrsMemory rechazan una fila con valores fuera de rango.
fun CourseReminderEntity.toDomain(): CourseReminder = CourseReminder(
    courseId = courseId,
    enabled = enabled,
    updatedAt = updatedAt,
    state = ReminderState(
        nextDueAt = nextDueAt,
        lastReviewedAt = lastReviewedAt,
        memory = MemoryState(
            repetitions = repetitions,
            lapses = lapses,
            intervalDays = intervalDays,
            easeFactor = easeFactor,
            leitnerBox = leitnerBox,
            fsrs = fsrsMemory(),
        ),
    ),
)

// El init de la entidad garantiza que las dos columnas van juntas.
private fun CourseReminderEntity.fsrsMemory(): FsrsMemory? =
    if (fsrsStability != null && fsrsDifficulty != null) FsrsMemory(fsrsStability, fsrsDifficulty) else null
