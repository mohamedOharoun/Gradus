package es.ulpgc.pamn.dominio.data.reminder

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.data.progress.EnrollmentEntity
import es.ulpgc.pamn.dominio.data.progress.RoomProgressRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

// CourseReminderDao (3a): @Upsert inserta y reescribe la fila entera; la clave foránea exige la
// inscripción y, con ON DELETE CASCADE, la baja borra el recordatorio.
@RunWith(AndroidJUnit4::class)
class CourseReminderDaoTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val reminders get() = progress.database.courseReminderDao()

    private val first = CourseReminderEntity(
        userId = USER,
        courseId = COURSE,
        enabled = true,
        nextDueAt = Instant.parse("2026-12-20T09:00:00.123456789Z"),
        lastReviewedAt = null,
        repetitions = 0,
        lapses = 0,
        intervalDays = 1,
        easeFactor = 2.5,
        leitnerBox = 0,
        fsrsStability = null,
        fsrsDifficulty = null,
        updatedAt = REMINDER_EDITED_AT,
    )

    private suspend fun enroll() =
        progress.dao.insertEnrollment(EnrollmentEntity(USER, COURSE, Instant.parse("2026-12-01T10:00:00Z"), pending = false))

    @Test
    fun upsert_inserts_and_then_rewrites_the_whole_row() = runTest {
        enroll()
        reminders.upsert(first)
        assertEquals(first, reminders.reminder(USER, COURSE))

        val second = first.copy(
            enabled = false,
            nextDueAt = Instant.parse("2026-12-27T09:00:00.000000001Z"),
            lastReviewedAt = Instant.parse("2026-12-20T18:30:45.999999999Z"),
            repetitions = 1,
            lapses = 2,
            intervalDays = 7,
            easeFactor = 2.36,
            leitnerBox = 2,
            fsrsStability = 7.25,
            fsrsDifficulty = 5.5,
        )
        reminders.upsert(second)

        assertEquals(second, reminders.reminder(USER, COURSE))
        assertEquals(1, progress.rowCount("course_reminders"))
    }

    @Test
    fun upsert_without_enrollment_throws_constraint_exception() = runTest {
        val failure = runCatching { reminders.upsert(first) }.exceptionOrNull()

        assertEquals("llegó $failure", SQLiteConstraintException::class.java, failure?.javaClass)
        assertEquals(0, progress.rowCount("course_reminders"))
    }

    @Test
    fun deleting_the_enrollment_deletes_its_reminder() = runTest {
        enroll()
        reminders.upsert(first)

        progress.dao.deleteEnrollment(USER, COURSE)

        assertNull(reminders.reminder(USER, COURSE))
    }

    // El init de la entidad también se ejecuta al leer: una fila con solo una columna de FSRS (escrita
    // por fuera de Room) no llega al dominio.
    @Test
    fun reading_a_row_with_only_fsrs_stability_throws() = runTest {
        enroll()
        insertRawRow(fsrsStability = 3.0, fsrsDifficulty = null)

        val failure = runCatching { reminders.reminder(USER, COURSE) }.exceptionOrNull()

        assertEquals("llegó $failure", IllegalArgumentException::class.java, failure?.javaClass)
    }

    @Test
    fun reading_a_row_with_only_fsrs_difficulty_throws() = runTest {
        enroll()
        insertRawRow(fsrsStability = null, fsrsDifficulty = 5.0)

        val failure = runCatching { reminders.reminder(USER, COURSE) }.exceptionOrNull()

        assertEquals("llegó $failure", IllegalArgumentException::class.java, failure?.javaClass)
    }

    @Test
    fun delete_reminders_removes_only_rows_of_the_requested_user_and_keeps_enrollments() = runTest {
        val enrolledAt = Instant.parse("2026-12-01T10:00:00Z")
        progress.dao.insertEnrollment(EnrollmentEntity(USER, COURSE, enrolledAt, pending = false))
        progress.dao.insertEnrollment(EnrollmentEntity(USER, OTHER_COURSE, enrolledAt, pending = false))
        progress.dao.insertEnrollment(EnrollmentEntity(OTHER_USER, COURSE, enrolledAt, pending = false))

        val anaSecond = first.copy(courseId = OTHER_COURSE)
        val beto = first.copy(userId = OTHER_USER, nextDueAt = Instant.parse("2026-12-22T09:00:00Z"))
        reminders.upsert(first)
        reminders.upsert(anaSecond)
        reminders.upsert(beto)

        reminders.deleteReminders(USER)

        assertNull(reminders.reminder(USER, COURSE))
        assertNull(reminders.reminder(USER, OTHER_COURSE))
        assertEquals(beto, reminders.reminder(OTHER_USER, COURSE))
        assertTrue(reminders.isEnrolled(USER, COURSE))
        assertTrue(reminders.isEnrolled(USER, OTHER_COURSE))
    }

    // SQL directo, sin pasar por el constructor de la entidad.
    private fun insertRawRow(fsrsStability: Double?, fsrsDifficulty: Double?) =
        progress.database.openHelper.writableDatabase.execSQL(
            "INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, last_reviewed_at, " +
                "repetitions, lapses, interval_days, ease_factor, leitner_box, fsrs_stability, fsrs_difficulty) " +
                "VALUES (?, ?, 1, 0, NULL, 0, 0, 1, 2.5, 0, ?, ?)",
            arrayOf<Any?>(USER, COURSE, fsrsStability, fsrsDifficulty),
        )

    private companion object {
        const val USER = "ana"
        const val OTHER_USER = "beto"
        const val COURSE = "graphs"
        const val OTHER_COURSE = "trees"
    }
}
