package es.ulpgc.pamn.dominio.course.progress.http

import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.progress.SkippedProgress
import es.ulpgc.pamn.dominio.course.progress.SyncResponse
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlin.time.Instant

// Mapper: entre el modelo de progreso de la app y el JSON de POST /api/progress/sync. Funciones
// puras, sin HTTP (eso es el gateway).

// Instancia privada solo para progreso: no afecta al resto de DTOs.
// - encodeDefaults = true: refuerzo para escribir siempre todas las claves.
// - explicitNulls = true: escribe `null` en campos anulables (`pause`, `reminder`, FSRS…) y exige
//   que esas claves estén presentes al leer (si faltan → MissingFieldException → ServerFailure).
// - ignoreUnknownKeys = true: los campos desconocidos del servidor se ignoran.
@OptIn(ExperimentalSerializationApi::class)
private val progressJson = Json {
    encodeDefaults = true
    explicitNulls = true
    ignoreUnknownKeys = true
}

// ── Petición ──

// Las fechas van con Instant.toString(): UTC con Z (el servidor trunca a µs). `nextDueAt` viaja intacto.
internal fun encodeSyncRequest(snapshot: ProgressSnapshot): String =
    progressJson.encodeToString(
        SyncRequestDto(
            enrollments = snapshot.enrollments.map { it.toDto() },
            reminderSettings = snapshot.reminderSettings?.toDto(),
        ),
    )

private fun ReminderSettings.toDto(): ReminderSettingsDto {
    val editAt = requireNotNull(updatedAt) { "ReminderSettings sent to server must have updatedAt" }
    return ReminderSettingsDto(
        algorithm = algorithm.name,
        hour = time.hour,
        minute = time.minute,
        updatedAt = editAt.truncateToMicros().toString(),
    )
}

private fun EnrollmentSnapshot.toDto() = EnrollmentDto(
    courseId = enrollment.courseId,
    enrolledAt = enrollment.enrolledAt.toString(),
    mastered = mastered.map { MasteredDto(moduleId = it.moduleId, masteredAt = it.masteredAt.toString()) },
    pause = pause?.let { PauseDto(paused = it.paused, updatedAt = it.updatedAt.toString()) },
    reminder = reminder?.toDto(),
)

private fun CourseReminder.toDto() = ReminderDto(
    enabled = enabled,
    nextDueAt = state.nextDueAt.toString(),
    lastReviewedAt = state.lastReviewedAt?.toString(),
    repetitions = state.memory.repetitions,
    lapses = state.memory.lapses,
    intervalDays = state.memory.intervalDays,
    easeFactor = state.memory.easeFactor,
    leitnerBox = state.memory.leitnerBox,
    fsrsStability = state.memory.fsrs?.stability,
    fsrsDifficulty = state.memory.fsrs?.difficulty,
    updatedAt = updatedAt.toString(),
)

// ── Respuesta ──

// Lee el cuerpo de un 200; null si no se puede leer (JSON roto, falta un campo obligatorio, tipo
// equivocado, fecha inválida o invariante del dominio roto). SerializationException y
// DateTimeFormatException heredan de IllegalArgumentException; nunca sale una excepción hacia fuera.
internal fun decodeSyncResponse(body: String): SyncResponse? = try {
    progressJson.decodeFromString<SyncResponseDto>(body).toSyncResponse()
} catch (_: IllegalArgumentException) {
    null
}

private fun SyncResponseDto.toSyncResponse() = SyncResponse(
    remote = ProgressSnapshot(
        enrollments = enrollments.map { it.toSnapshot() },
        reminderSettings = reminderSettings?.toDomain(),
    ),
    skipped = skipped.map { it.toSkipped() },
)

private fun ReminderSettingsDto.toDomain() = ReminderSettings(
    algorithm = ReminderAlgorithm.valueOf(algorithm),
    time = ReminderTime(hour = hour, minute = minute),
    updatedAt = Instant.parse(updatedAt).truncateToMicros(),
)

private fun EnrollmentDto.toSnapshot() = EnrollmentSnapshot(
    enrollment = Enrollment(courseId = courseId, enrolledAt = Instant.parse(enrolledAt)),
    mastered = mastered.map { MasteredModule(moduleId = it.moduleId, masteredAt = Instant.parse(it.masteredAt)) },
    pause = pause?.let { EnrollmentPause(paused = it.paused, updatedAt = Instant.parse(it.updatedAt)) },
    reminder = reminder?.toDomain(courseId),
)

private fun ReminderDto.toDomain(courseId: String) = CourseReminder(
    courseId = courseId,
    enabled = enabled,
    state = ReminderState(
        nextDueAt = Instant.parse(nextDueAt),
        lastReviewedAt = lastReviewedAt?.let(Instant::parse),
        memory = MemoryState(
            repetitions = repetitions,
            lapses = lapses,
            intervalDays = intervalDays,
            easeFactor = easeFactor,
            leitnerBox = leitnerBox,
            fsrs = FsrsMemory.ofNullable(fsrsStability, fsrsDifficulty),
        ),
    ),
    updatedAt = Instant.parse(updatedAt),
)

// Sin moduleId (ausente o null) = inscripción entera; con moduleId, tal cual (también « »).
private fun SkippedDto.toSkipped(): SkippedProgress =
    if (moduleId == null) SkippedProgress.WholeEnrollment(courseId, code)
    else SkippedProgress.SingleModule(courseId, moduleId, code)
