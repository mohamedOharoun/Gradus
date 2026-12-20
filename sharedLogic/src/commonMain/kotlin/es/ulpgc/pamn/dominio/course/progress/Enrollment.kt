package es.ulpgc.pamn.dominio.course.progress

import kotlin.time.Instant

// Un estudiante inscrito en un curso, y desde cuándo.
data class Enrollment(val courseId: String, val enrolledAt: Instant)

// Si el estudiante pausó el curso y cuándo lo decidió (value object). La fecha es la de la última
// edición: la usa la fusión LWW para saber qué dispositivo decidió después.
data class EnrollmentPause(val paused: Boolean, val updatedAt: Instant)

// Fusión LWW de la pausa (sincronizacion-recordatorios.md, D3), idéntica a la del servidor. Pura y
// pública: la reutiliza el almacén Room del módulo app.
// - null pierde contra cualquier pausa (nadie borra una pausa por no enviarla).
// - Gana la fecha de edición mayor.
// - En empate exacto, paused = existing.paused || incoming.paused (conmutativo e idempotente). Si
//   el resultado coincide con el existente, se devuelve el existente.
fun mergePause(existing: EnrollmentPause?, incoming: EnrollmentPause?): EnrollmentPause? = when {
    existing == null -> incoming
    incoming == null -> existing
    incoming.updatedAt > existing.updatedAt -> incoming
    incoming.updatedAt < existing.updatedAt -> existing
    existing.paused || !incoming.paused -> existing
    else -> incoming
}
