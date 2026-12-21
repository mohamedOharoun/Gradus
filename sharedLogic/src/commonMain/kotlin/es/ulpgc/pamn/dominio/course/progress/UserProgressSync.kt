package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.mergeReminder
import es.ulpgc.pamn.dominio.course.reminder.remoteWins
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import kotlin.time.Instant

// Transformaciones puras de UserProgress para la sincronización (las usa ProgressSyncStore).
// Devuelven copias nuevas, así que se pueden usar dentro de MutableStateFlow.update.

// Lo pendiente con la forma del contrato: cada curso con algo pendiente, con solo sus módulos
// pendientes, su pausa y su recordatorio solo si están pendientes (si no, null), y las
// preferencias de recordatorios del usuario solo si están pendientes.
internal fun UserProgress.pending(): ProgressSnapshot = ProgressSnapshot(
    enrollments = courses.values.filter { it.hasPending }.map { it.pendingSnapshot() },
    reminderSettings = reminderSettings.takeIf { reminderSettingsPending },
)

// settle: primero sale de la cola lo enviado, después se fusiona lo del servidor.
internal fun UserProgress.settled(sent: ProgressSnapshot, remote: ProgressSnapshot): UserProgress =
    withoutQueued(sent).mergedWith(remote)

private fun CourseProgress.pendingSnapshot() = EnrollmentSnapshot(
    enrollment = enrollment,
    mastered = pendingModules.map { mastered.getValue(it) },
    pause = pause.takeIf { pausePending },
    reminder = reminder.takeIf { reminderPending },
)

// Inscripción y módulos, por clave, nunca por fecha. La pausa, el recordatorio y las preferencias
// de recordatorios, solo si se enviaron y su fecha de edición local sigue siendo la enviada
// (D2/D3: una edición durante el viaje sigue pendiente). Un curso enviado que el móvil no tiene se ignora.
private fun UserProgress.withoutQueued(sent: ProgressSnapshot): UserProgress {
    val unqueuedCourses = sent.enrollments.fold(courses) { all, course ->
        val local = all[course.enrollment.courseId] ?: return@fold all
        val unqueued = local.copy(
            enrollmentPending = false,
            pendingModules = local.pendingModules - course.mastered.map { it.moduleId }.toSet(),
            pausePending = stillPending(local.pausePending, local.pause?.updatedAt, course.pause?.updatedAt),
            reminderPending = stillPending(local.reminderPending, local.reminder?.updatedAt, course.reminder?.updatedAt),
        )
        all + (course.enrollment.courseId to unqueued)
    }
    return copy(
        courses = unqueuedCourses,
        reminderSettingsPending = stillPending(
            reminderSettingsPending,
            reminderSettings?.updatedAt?.truncateToMicros(),
            sent.reminderSettings?.updatedAt?.truncateToMicros(),
        ),
    )
}

private fun stillPending(pending: Boolean, localEdit: Instant?, sentEdit: Instant?): Boolean =
    pending && (sentEdit == null || localEdit != sentEdit)

// Unión: lo que no estaba entra sin quedar pendiente (valores por defecto de CourseProgress).
private fun UserProgress.mergedWith(remote: ProgressSnapshot): UserProgress {
    val mergedCourses = remote.enrollments.fold(courses) { all, course ->
        val courseId = course.enrollment.courseId
        val local = all[courseId] ?: CourseProgress(course.enrollment)
        all + (courseId to local.mergedWith(course))
    }
    return copy(courses = mergedCourses).withRemoteReminderSettings(remote.reminderSettings)
}

private fun UserProgress.withRemoteReminderSettings(remote: ReminderSettings?): UserProgress =
    if (remote != null && remoteWins(reminderSettings, remote)) {
        copy(
            reminderSettings = remote.copy(updatedAt = remote.updatedAt?.truncateToMicros()),
            reminderSettingsPending = false,
        )
    } else {
        this
    }

// En la inscripción y los módulos gana la fecha más antigua y sus marcas de pendiente no se tocan.
// La pausa y el recordatorio se fusionan con LWW (D3).
private fun CourseProgress.mergedWith(remote: EnrollmentSnapshot): CourseProgress = copy(
    enrollment = enrollment.copy(enrolledAt = minOf(enrollment.enrolledAt, remote.enrollment.enrolledAt)),
    mastered = remote.mastered.fold(mastered) { all, module ->
        val local = all[module.moduleId]
        all + (module.moduleId to if (local == null || module.masteredAt < local.masteredAt) module else local)
    },
).withRemotePause(remote.pause).withRemoteReminder(remote.reminder)

// Si el resultado de la LWW es el local, no se toca nada (ni el valor ni su marca de pendiente).
// Si no, gana el remoto: se sobrescribe y deja de estar pendiente (el servidor ya lo tiene).
private fun CourseProgress.withRemotePause(remote: EnrollmentPause?): CourseProgress {
    val merged = mergePause(pause, remote)
    return if (merged == pause) this else copy(pause = merged, pausePending = false)
}

private fun CourseProgress.withRemoteReminder(remote: CourseReminder?): CourseProgress {
    val merged = mergeReminder(reminder, remote)
    return if (merged == reminder) this else copy(reminder = merged, reminderPending = false)
}
