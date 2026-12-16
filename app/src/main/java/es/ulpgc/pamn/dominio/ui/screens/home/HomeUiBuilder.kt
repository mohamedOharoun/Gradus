package es.ulpgc.pamn.dominio.ui.screens.home

import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.dueReminders
import es.ulpgc.pamn.dominio.home.EnrolledCourse
import es.ulpgc.pamn.dominio.home.homeSummary
import kotlin.time.Instant

// El saludo de Inicio: el primer nombre (o null) y las iniciales del avatar.
internal data class Header(val name: String?, val initials: String)

// Lo que sale de los tres almacenes cada vez que cambia algo: las inscripciones con lo dominado, los ids de
// los cursos pausados y los recordatorios. HomeViewModel lo guarda para poder recalcular sin volver a leer.
internal data class HomeData(
    val enrollments: List<EnrollmentSnapshot>,
    val pausedCourseIds: Set<String>,
    val reminders: List<CourseReminder>,
)

// Función pura (enfoque funcional): de lo que hay en los almacenes y los cursos ya descargados sale lo que
// pinta Inicio. Las reglas son las de sharedLogic (homeSummary y dueReminders); aquí solo se juntan.
// - `courses`: los cursos ya descargados, por id. Una inscripción sin curso no se pinta y cuenta en `unavailable`.
// - `now` entra por parámetro: un recordatorio vence con el reloj, no con un cambio en los almacenes.
// - `dueCourses` sigue el orden de dueReminders (el más atrasado primero). Un recordatorio de un curso que no
//   está en `summary.courses` (sin cargar, o sin inscripción) no sale. Los terminados sí.
internal fun buildHomeUi(header: Header, data: HomeData, courses: Map<String, Course>, now: Instant): HomeUiState {
    val summary = homeSummary(data.known(courses), data.pausedCourseIds)
    val byId = summary.courses.associateBy { it.course.id }
    return HomeUiState(
        name = header.name,
        initials = header.initials,
        summary = summary,
        unavailable = data.enrollments.count { it.enrollment.courseId !in courses },
        dueCourses = dueReminders(data.reminders, data.pausedCourseIds, now).mapNotNull { byId[it.courseId] },
    )
}

private fun HomeData.known(courses: Map<String, Course>): List<EnrolledCourse> = enrollments.mapNotNull { snapshot ->
    courses[snapshot.enrollment.courseId]?.let { EnrolledCourse(it, snapshot.enrollment, snapshot.mastered) }
}
