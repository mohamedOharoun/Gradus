package es.ulpgc.pamn.dominio.data.progress

import androidx.room.ColumnInfo
import androidx.room.Entity
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import kotlin.time.Instant

// Fila de la tabla `enrollments`: un usuario inscrito en un curso (C-4). Una sola fila por usuario y
// curso. `pending` = todavía no se ha subido al servidor.
// Pausa (v5, sincronizacion-recordatorios.md): `paused` + `paused_updated_at` forman un
// EnrollmentPause (value object) y `pause_pending` dice si falta por subir. Con `paused_updated_at`
// nulo no hay pausa guardada y el `paused` (columna de v4, que SQLite 3.22 no deja borrar) se ignora.
@Entity(tableName = "enrollments", primaryKeys = ["user_id", "course_id"])
data class EnrollmentEntity(
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "course_id") val courseId: String,
    @ColumnInfo(name = "enrolled_at") val enrolledAt: Instant,
    val pending: Boolean,
    @ColumnInfo(defaultValue = "0") val paused: Boolean = false,
    @ColumnInfo(name = "paused_updated_at") val pausedUpdatedAt: Instant? = null,
    @ColumnInfo(name = "pause_pending", defaultValue = "0") val pausePending: Boolean = false,
) {
    // La pausa del dominio, o null si no hay fecha de edición (sin pausa guardada).
    fun pause(): EnrollmentPause? = pausedUpdatedAt?.let { EnrollmentPause(paused, it) }
}
