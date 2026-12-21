package es.ulpgc.pamn.dominio.data.progress

import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.data.reminder.CourseReminderEntity
import es.ulpgc.pamn.dominio.data.reminder.UserReminderSettingsEntity
import es.ulpgc.pamn.dominio.data.reminder.toDomain
import es.ulpgc.pamn.dominio.data.reminder.toEntity

// Filas de las tablas del progreso, tal cual (patrón Mapper: las funciones de abajo traducen entre
// ellas y ProgressSnapshot, la forma del contrato). Las usan pendingRows y settle de ProgressDao.
data class ProgressRows(
    val enrollments: List<EnrollmentEntity>,
    val modules: List<MasteredModuleEntity>,
    val reminders: List<CourseReminderEntity> = emptyList(),
    val reminderSettings: UserReminderSettingsEntity? = null,
)

// Del snapshot a filas del usuario dado, sin pendiente: así entra lo que llega del servidor. En `sent`
// solo se usan las claves y, para la pausa, el recordatorio y las preferencias de recordatorios, su
// fecha de edición (settle la compara con la local: D2/D3); los valores y su pending no se escriben
// nunca. Sin pausa o sin preferencias (null o sin updatedAt) no hay fecha y no se toca nada.
fun ProgressSnapshot.toRows(userId: String): ProgressRows = ProgressRows(
    enrollments = enrollments.map {
        EnrollmentEntity(
            userId = userId,
            courseId = it.enrollment.courseId,
            enrolledAt = it.enrollment.enrolledAt,
            pending = false,
            paused = it.pause?.paused ?: false,
            pausedUpdatedAt = it.pause?.updatedAt,
            pausePending = false,
        )
    },
    modules = enrollments.flatMap { course ->
        course.mastered.map { MasteredModuleEntity(userId, course.enrollment.courseId, it.moduleId, it.masteredAt, pending = false) }
    },
    reminders = enrollments.mapNotNull { it.reminder?.toEntity(userId, pending = false) },
    reminderSettings = reminderSettings?.takeIf { it.updatedAt != null }?.toEntity(userId, pending = false),
)

// De filas al snapshot completo (lo que ve Inicio): cada inscripción con los módulos, la pausa y el
// recordatorio de su mismo usuario y curso. Un módulo o un recordatorio sin su inscripción en la lista
// se queda fuera, sin error: combine puede juntar valores de instantes distintos (baja a medias).
fun ProgressRows.toSnapshot(): ProgressSnapshot = toSnapshot(
    pauseOf = { enrollment -> enrollment.pause() },
    settings = reminderSettings?.toDomain(),
)

// De filas a lo pendiente de subir: igual que toSnapshot, pero la pausa y las preferencias de
// recordatorios solo van si están pendientes. Los recordatorios de `reminders` ya son los pendientes
// (los trae pendingReminders).
fun ProgressRows.toPendingSnapshot(): ProgressSnapshot = toSnapshot(
    pauseOf = { enrollment -> enrollment.pause().takeIf { enrollment.pausePending } },
    settings = reminderSettings?.takeIf { it.pending }?.toDomain(),
)

private fun ProgressRows.toSnapshot(
    pauseOf: (EnrollmentEntity) -> EnrollmentPause?,
    settings: ReminderSettings?,
): ProgressSnapshot {
    val modulesByCourse = modules.groupBy { it.userId to it.courseId }
    val remindersByCourse = reminders.associateBy { it.userId to it.courseId }
    return ProgressSnapshot(
        enrollments = enrollments.map { enrollment ->
            val key = enrollment.userId to enrollment.courseId
            EnrollmentSnapshot(
                enrollment = Enrollment(enrollment.courseId, enrollment.enrolledAt),
                mastered = modulesByCourse[key].orEmpty().map { MasteredModule(it.moduleId, it.masteredAt) },
                pause = pauseOf(enrollment),
                reminder = remindersByCourse[key]?.toDomain(),
            )
        },
        reminderSettings = settings,
    )
}
