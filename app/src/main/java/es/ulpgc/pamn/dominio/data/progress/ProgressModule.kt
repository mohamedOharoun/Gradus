package es.ulpgc.pamn.dominio.data.progress

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentsReader
import es.ulpgc.pamn.dominio.course.progress.ProgressGateway
import es.ulpgc.pamn.dominio.course.progress.ProgressStore
import es.ulpgc.pamn.dominio.course.progress.ProgressSync
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncStore
import es.ulpgc.pamn.dominio.course.progress.SessionProgressSync
import es.ulpgc.pamn.dominio.course.progress.UnenrollFromCourse

// Facade: una sola puerta al progreso guardado en el móvil. Crea UN RoomProgressStore y lo enseña
// por sus puertos, que por tanto son el mismo objeto (si fueran dos, inscribirse no abriría
// nada). Recibe la base ya creada, y no el Context, para poder probarlo con una base en memoria.
class ProgressModule(database: ProgressDatabase, sessions: SessionStore, gateway: ProgressGateway) {

    private val store = RoomProgressStore(database.progressDao(), sessions)

    val progressStore: ProgressStore get() = store
    val enrollmentStore: EnrollmentStore get() = store
    val enrolledCourses: EnrolledCourses get() = store
    val syncStore: ProgressSyncStore get() = store
    // Todas las inscripciones con lo dominado, para Inicio (docs/tareas/inicio.md, paso 4d).
    val enrollmentsReader: EnrollmentsReader get() = store
    // Cursos pausados en este móvil (docs/tareas/recordatorios.md, D6 / 3b).
    val coursePauseStore: CoursePauseStore get() = store

    // La sincronización usa el MISMO store: lo fusionado se ve por los demás puertos.
    val sync = ProgressSync(store, gateway)

    // Sincroniza con la sesión guardada y trata el 401 (lo usa ProgressSyncWorker).
    val sessionSync = SessionProgressSync(sessions, sync)

    // Baja en línea de un curso usando el MISMO store local y la misma pasarela HTTP.
    val unenroll = UnenrollFromCourse(sessions, gateway, store)
}
