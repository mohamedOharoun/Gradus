package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings

// Lo que se envía al servidor o se recibe de él en una sincronización, con la forma del contrato
// (backend/docs/api-progreso.md): inscripciones con lo dominado dentro y preferencias de
// recordatorios del usuario. Las listas no tienen un orden garantizado: nadie debe depender de él.
data class ProgressSnapshot(
    val enrollments: List<EnrollmentSnapshot>,
    val reminderSettings: ReminderSettings? = null,
) {

    // Sin inscripciones ni preferencias de recordatorios: en lo pendiente, no hay nada que subir.
    // ProgressSync llama al servidor igual (B-10: así trae lo del servidor); sirve a quien quiera
    // decidir si merece la pena sincronizar (D13).
    val isEmpty: Boolean get() = enrollments.isEmpty() && reminderSettings == null
}

// Una inscripción con sus módulos dominados, su pausa y su recordatorio (en lo pendiente, solo lo que
// falta por subir; null es «sin cambio que subir» o «no tiene»). Sin valores por defecto: quien la
// construye decide siempre la pausa y el recordatorio. El recordatorio, si viene, es el de este curso.
data class EnrollmentSnapshot(
    val enrollment: Enrollment,
    val mastered: List<MasteredModule>,
    val pause: EnrollmentPause?,
    val reminder: CourseReminder?,
) {
    init {
        require(reminder == null || reminder.courseId == enrollment.courseId) {
            "The reminder of ${reminder?.courseId} cannot travel in the enrollment of ${enrollment.courseId}"
        }
    }
}
