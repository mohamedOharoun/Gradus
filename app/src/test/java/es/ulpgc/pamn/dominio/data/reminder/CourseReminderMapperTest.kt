package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.time.Instant

class CourseReminderMapperTest {

    private val nextDueAt = Instant.parse("2026-12-20T09:00:00.123456789Z")
    private val lastReviewedAt = Instant.parse("2026-12-15T18:30:45.000000001Z")

    private fun rawEntity(
        intervalDays: Int = 5,
        fsrsStability: Double? = null,
        fsrsDifficulty: Double? = null,
    ) = CourseReminderEntity(
        userId = USER,
        courseId = COURSE,
        enabled = true,
        nextDueAt = nextDueAt,
        lastReviewedAt = null,
        repetitions = 1,
        lapses = 0,
        intervalDays = intervalDays,
        easeFactor = 2.5,
        leitnerBox = 1,
        fsrsStability = fsrsStability,
        fsrsDifficulty = fsrsDifficulty,
        updatedAt = REMINDER_EDITED_AT,
    )

    @Test
    fun `round trips every field and nanoseconds`() {
        val reminder = CourseReminder(
            courseId = COURSE,
            enabled = false,
            state = ReminderState(
                nextDueAt = nextDueAt,
                lastReviewedAt = lastReviewedAt,
                memory = MemoryState(
                    repetitions = 4,
                    lapses = 2,
                    intervalDays = 17,
                    easeFactor = 2.36,
                    leitnerBox = 3,
                    fsrs = FsrsMemory(stability = 12.75, difficulty = 6.4),
                ),
            ),
            updatedAt = REMINDER_EDITED_AT,
        )

        // Construida a mano y con valores distintos: un cruce entre dos campos no pasaría.
        val expected = CourseReminderEntity(
            userId = USER,
            courseId = COURSE,
            enabled = false,
            nextDueAt = nextDueAt,
            lastReviewedAt = lastReviewedAt,
            repetitions = 4,
            lapses = 2,
            intervalDays = 17,
            easeFactor = 2.36,
            leitnerBox = 3,
            fsrsStability = 12.75,
            fsrsDifficulty = 6.4,
            updatedAt = REMINDER_EDITED_AT,
        )

        assertEquals(expected, reminder.toEntity(USER))
        assertEquals(reminder, expected.toDomain())
    }

    @Test
    fun `round trips a reminder without last review and without fsrs`() {
        val reminder = CourseReminder(COURSE, enabled = true, state = ReminderState(nextDueAt), updatedAt = REMINDER_EDITED_AT)
        // Los valores iniciales de MemoryState; los cruces los detecta el caso anterior.
        val expected = CourseReminderEntity(
            userId = USER,
            courseId = COURSE,
            enabled = true,
            nextDueAt = nextDueAt,
            lastReviewedAt = null,
            repetitions = 0,
            lapses = 0,
            intervalDays = 1,
            easeFactor = MemoryState.INITIAL_EASE_FACTOR,
            leitnerBox = 0,
            fsrsStability = null,
            fsrsDifficulty = null,
            updatedAt = REMINDER_EDITED_AT,
        )

        assertEquals(expected, reminder.toEntity(USER))
        assertEquals(reminder, expected.toDomain())
    }

    @Test
    fun `a row with only stability throws`() {
        assertThrows(IllegalArgumentException::class.java) { rawEntity(fsrsStability = 3.0) }
    }

    @Test
    fun `a row with only difficulty throws`() {
        assertThrows(IllegalArgumentException::class.java) { rawEntity(fsrsDifficulty = 5.0) }
    }

    // El rango lo valida el dominio (MemoryState) al leer, no la entidad.
    @Test
    fun `reading a row with an out of range value throws`() {
        val entity = rawEntity(intervalDays = 0)

        assertThrows(IllegalArgumentException::class.java) { entity.toDomain() }
    }

    // updatedAt es la fecha de edición de la LWW: ida y vuelta exacta, con nanosegundos.
    @Test
    fun `round trips the edit date with nanoseconds`() {
        val editedAt = Instant.parse("2026-12-16T07:05:09.987654321Z")
        val reminder = CourseReminder(COURSE, enabled = true, state = ReminderState(nextDueAt), updatedAt = editedAt)

        val entity = reminder.toEntity(USER)

        assertEquals(editedAt, entity.updatedAt)
        assertEquals(reminder, entity.toDomain())
    }

    // Lo que escribe el estudiante va pendiente; lo que llega del servidor (valor por defecto), no.
    @Test
    fun `to entity is not pending by default and pending when asked`() {
        val reminder = CourseReminder(COURSE, enabled = true, state = ReminderState(nextDueAt), updatedAt = REMINDER_EDITED_AT)

        assertEquals(false, reminder.toEntity(USER).pending)
        assertEquals(true, reminder.toEntity(USER, pending = true).pending)
    }

    // `pending` no es del dominio: pasar de la fila al dominio y volver no lo arrastra.
    @Test
    fun `pending does not leak into the domain model`() {
        val reminder = CourseReminder(COURSE, enabled = true, state = ReminderState(nextDueAt), updatedAt = REMINDER_EDITED_AT)

        assertEquals(reminder, reminder.toEntity(USER, pending = true).toDomain())
    }

    private companion object {
        const val USER = "ana"
        const val COURSE = "graphs"
    }
}
