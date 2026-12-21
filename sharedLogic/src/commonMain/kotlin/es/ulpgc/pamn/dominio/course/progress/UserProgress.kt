package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import kotlin.time.Instant

// El progreso de un curso: la inscripción y, dentro de ella, lo dominado (como en el contrato con
// el servidor). Al estar anidado, no puede existir un módulo dominado sin inscripción: lo impone
// la propia estructura.
// Lo pendiente de subir (estado interno, no va en Enrollment ni en MasteredModule):
// - enrollmentPending: la inscripción falta por subir.
// - pendingModules: ids de los módulos que faltan por subir. Invariante: pendingModules ⊆ mastered.keys.
// - pausePending / reminderPending: la pausa / el recordatorio falta por subir.
//   Invariante: pausePending ⇒ pause != null y reminderPending ⇒ reminder != null.
// Por defecto nada está pendiente (así entra lo que llega del servidor); lo que se hace en el
// móvil (enrolledIn, masteredIn, withPause, withReminder) lo marca.
// La pausa y el recordatorio viven dentro del curso (agregado con CourseProgress como raíz), como en
// el contrato y en la clave ajena con ON DELETE CASCADE: quitar el curso los quita a ellos.
internal data class CourseProgress(
    val enrollment: Enrollment,
    val mastered: Map<String, MasteredModule> = emptyMap(),
    val enrollmentPending: Boolean = false,
    val pendingModules: Set<String> = emptySet(),
    val pause: EnrollmentPause? = null,
    val pausePending: Boolean = false,
    val reminder: CourseReminder? = null,
    val reminderPending: Boolean = false,
) {
    // Consulta derivada: sin pausa guardada, el curso no está pausado.
    val paused: Boolean get() = pause?.paused == true

    // Si hay algo de este curso que falte por subir.
    val hasPending: Boolean get() = enrollmentPending || pendingModules.isNotEmpty() || pausePending || reminderPending
}

// Todo el progreso de un usuario: courseId → su progreso en ese curso, más sus preferencias de
// recordatorios (algoritmo y hora) y si están pendientes de subir.
// Valor inmutable: cada función devuelve una copia nueva (o this si no hay nada que cambiar),
// así que se puede usar dentro de MutableStateFlow.update sin efectos secundarios.
// Invariante: reminderSettingsPending ⇒ reminderSettings != null && reminderSettings.updatedAt != null.
internal data class UserProgress(
    val courses: Map<String, CourseProgress> = emptyMap(),
    val reminderSettings: ReminderSettings? = null,
    val reminderSettingsPending: Boolean = false,
) {

    // Inscribe en el curso y deja la inscripción pendiente de subir.
    // Si ya estaba, devuelve this: se conserva la primera fecha.
    fun enrolledIn(courseId: String, at: Instant): UserProgress =
        if (courseId in courses) this
        else copy(courses = courses + (courseId to CourseProgress(Enrollment(courseId, at), enrollmentPending = true)))

    // Apunta el módulo como dominado y pendiente de subir. Si el curso no está inscrito, lanza IllegalStateException.
    // Si el módulo ya estaba dominado, devuelve this: se conserva la primera fecha.
    fun masteredIn(courseId: String, moduleId: String, at: Instant): UserProgress {
        val course = checkNotNull(courses[courseId]) {
            "Cannot master a module of $courseId: the student is not enrolled in that course"
        }
        if (moduleId in course.mastered) return this
        val updated = course.copy(
            mastered = course.mastered + (moduleId to MasteredModule(moduleId, at)),
            pendingModules = course.pendingModules + moduleId,
        )
        return copy(courses = courses + (courseId to updated))
    }

    // Quita el curso completo (inscripción, módulos dominados y marcas pendientes) sin mutar este valor.
    // Si no estaba inscrito, devuelve this.
    fun withoutCourse(courseId: String): UserProgress =
        if (courseId !in courses) this else copy(courses = courses - courseId)

    // Guarda la pausa y la deja pendiente de subir, sin tocar inscripción ni módulos dominados.
    // Si no está inscrito o ya tenía ese estado (la fecha no cuenta), devuelve this: no se copia ni
    // queda nada pendiente. Sin pausa guardada, reanudar no escribe nada.
    fun withPause(courseId: String, pause: EnrollmentPause): UserProgress {
        val course = courses[courseId] ?: return this
        if (course.paused == pause.paused) return this
        return copy(courses = courses + (courseId to course.copy(pause = pause, pausePending = true)))
    }

    // Guarda el recordatorio y lo deja pendiente de subir. Si no está inscrito o es igual al que
    // tenía, devuelve this. Si el recordatorio es de otro curso, lanza IllegalArgumentException.
    fun withReminder(courseId: String, reminder: CourseReminder): UserProgress {
        require(reminder.courseId == courseId) { "The reminder of ${reminder.courseId} cannot be stored in $courseId" }
        val course = courses[courseId] ?: return this
        if (course.reminder == reminder) return this
        return copy(courses = courses + (courseId to course.copy(reminder = reminder, reminderPending = true)))
    }

    // Guarda el algoritmo y lo deja pendiente de subir. Si el algoritmo efectivo no cambia, devuelve this.
    fun withReminderAlgorithm(algorithm: ReminderAlgorithm, updatedAt: Instant): UserProgress {
        val current = reminderSettings ?: ReminderSettings.DEFAULT
        if (current.algorithm == algorithm) return this
        return copy(
            reminderSettings = current.copy(algorithm = algorithm, updatedAt = updatedAt.truncateToMicros()),
            reminderSettingsPending = true,
        )
    }

    // Guarda la hora preferida y la deja pendiente de subir. Si la hora efectiva no cambia, devuelve this.
    fun withReminderTime(time: ReminderTime, updatedAt: Instant): UserProgress {
        val current = reminderSettings ?: ReminderSettings.DEFAULT
        if (current.time == time) return this
        return copy(
            reminderSettings = current.copy(time = time, updatedAt = updatedAt.truncateToMicros()),
            reminderSettingsPending = true,
        )
    }

    fun effectiveReminderSettings(): ReminderSettings = reminderSettings ?: ReminderSettings.DEFAULT

    fun isEnrolledIn(courseId: String): Boolean = courseId in courses

    // Los ids de todos los cursos en los que está inscrito.
    fun enrolledCourseIds(): Set<String> = courses.keys

    fun masteredIds(courseId: String): Set<String> = courses[courseId]?.mastered?.keys.orEmpty()

    fun isPaused(courseId: String): Boolean = courses[courseId]?.paused == true

    fun pausedCourseIds(): Set<String> = courses.filterValues { it.paused }.keys

    fun reminderOf(courseId: String): CourseReminder? = courses[courseId]?.reminder

    // Todos los recordatorios (también los desactivados), ordenados por curso.
    fun reminders(): List<CourseReminder> = courses.values.mapNotNull { it.reminder }.sortedBy { it.courseId }
}
