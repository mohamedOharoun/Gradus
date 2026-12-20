package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

// Ayudas de los tests de sincronización: construir snapshots y compararlos sin depender del orden.

internal fun snapshot(vararg enrollments: EnrollmentSnapshot) = ProgressSnapshot(enrollments.toList())

// Una inscripción con sus módulos dominados: enrollment("grafos", START, "bfs" to START + 1.minutes).
// La pausa y el recordatorio van por nombre y, si no se dan, viajan como null.
internal fun enrollment(
    courseId: String,
    at: Instant,
    vararg mastered: Pair<String, Instant>,
    pause: EnrollmentPause? = null,
    reminder: CourseReminder? = null,
) = EnrollmentSnapshot(Enrollment(courseId, at), mastered.map { (moduleId, date) -> MasteredModule(moduleId, date) }, pause, reminder)

// Las listas del snapshot no tienen orden garantizado: se comparan como inscripción → (conjunto de
// módulos, pausa, recordatorio).
internal fun ProgressSnapshot.normalized(): Map<Enrollment, NormalizedEnrollment> =
    enrollments.associate { it.enrollment to NormalizedEnrollment(it.mastered.toSet(), it.pause, it.reminder) }

internal data class NormalizedEnrollment(
    val mastered: Set<MasteredModule>,
    val pause: EnrollmentPause?,
    val reminder: CourseReminder?,
)

internal fun assertSameSnapshot(expected: ProgressSnapshot, actual: ProgressSnapshot) =
    assertEquals(expected.normalized(), actual.normalized())

// Invariante: un módulo solo puede estar pendiente si está dominado (pendingModules ⊆ mastered.keys).
internal fun assertPendingWithinMastered(user: UserProgress) = user.courses.forEach { (courseId, course) ->
    assertTrue(course.mastered.keys.containsAll(course.pendingModules), "pending modules outside mastered in $courseId")
}

// Sube lo pendiente y el servidor responde con eso mismo: deja la cola vacía.
internal suspend fun ProgressFixture.uploadAll(userId: String = "ana") {
    val sent = store.pending(userId)
    store.settle(userId, sent, remote = sent)
}
