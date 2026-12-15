package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.http.CourseDecoding
import es.ulpgc.pamn.dominio.course.http.decodeCourseVersion

// Lee el curso guardado en el móvil, sin red. Null si no hay copia o si no se puede leer (JSON roto
// o formato que esta versión no conoce). Los fallos del propio almacén se propagan.
// Así `app` lee copias sin que decodeCourseVersion deje de ser internal.
suspend fun CourseCopyStore.loadCourse(courseId: String): Course? {
    val json = load(courseId) ?: return null
    return when (val decoded = decodeCourseVersion(json)) {
        is CourseDecoding.Decoded -> decoded.course
        is CourseDecoding.Malformed,
        is CourseDecoding.UnsupportedFormat,
        -> null
    }
}
