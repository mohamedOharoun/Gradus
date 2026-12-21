package es.ulpgc.pamn.dominio.data.reminder

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.data.progress.EnrollmentEntity
import es.ulpgc.pamn.dominio.data.progress.RoomProgressRule
import es.ulpgc.pamn.dominio.data.progress.RoomProgressStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Clock
import kotlin.time.Instant

// UserRemindersCleaner (recordatorios.md, 4c) con Room en memoria: borra solo los recordatorios del
// usuario pedido, conserva sus inscripciones y los recordatorios de otros usuarios, y sincroniza la alarma.
@RunWith(AndroidJUnit4::class)
class UserRemindersCleanerTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val dao get() = progress.database.courseReminderDao()
    private val settingsDao get() = progress.database.userReminderSettingsDao()

    private val clock = object : Clock {
        override fun now(): Instant = NOW
    }

    @Test
    fun clearForUser_deletes_only_that_users_reminders_and_settings_keeps_enrollments_and_cancels_alarm() = runTest {
        val sessions = InMemorySessionStore().apply { save(REMINDER_TEST_SESSION) }
        val alarm = RecordingAlarm()
        val store = RoomReminderStore(dao, sessions)
        val pauses = RoomProgressStore(progress.dao, sessions, clock)
        val sync = SyncReminderSchedule(store, pauses, alarm, clock)
        val cleaner = UserRemindersCleaner(dao, sync)

        enroll(ANA, GRAPHS)
        enroll(ANA, TREES)
        enroll(BETO, GRAPHS)

        val anaGraphs = reminderEntity(ANA, GRAPHS, ANA_DUE)
        val anaTrees = reminderEntity(ANA, TREES, ANA_SECOND_DUE)
        val betoGraphs = reminderEntity(BETO, GRAPHS, BETO_DUE)
        dao.upsert(anaGraphs)
        dao.upsert(anaTrees)
        dao.upsert(betoGraphs)

        val anaSettings = UserReminderSettingsEntity(ANA, "FSRS", 8, 30, REMINDER_EDITED_AT, pending = true)
        val betoSettings = UserReminderSettingsEntity(BETO, "LEITNER", 21, 15, REMINDER_EDITED_AT, pending = false)
        settingsDao.upsert(anaSettings)
        settingsDao.upsert(betoSettings)

        // Comprobamos antes que la alarma de Ana estaba programada con su fecha futura.
        sync.sync()
        assertEquals(listOf<Any>(Scheduled(ANA_DUE)), alarm.events)

        cleaner.clearForUser(ANA)

        assertNull(dao.reminder(ANA, GRAPHS))
        assertNull(dao.reminder(ANA, TREES))
        assertNull(settingsDao.find(ANA))
        assertTrue(dao.isEnrolled(ANA, GRAPHS))
        assertTrue(dao.isEnrolled(ANA, TREES))
        assertEquals(betoGraphs, dao.reminder(BETO, GRAPHS))
        assertEquals(betoSettings, settingsDao.find(BETO))
        assertEquals(Cancelled, alarm.events.last())
        assertEquals(listOf<Any>(Scheduled(ANA_DUE), Cancelled), alarm.events)
    }

    private suspend fun enroll(userId: String, courseId: String) =
        progress.dao.insertEnrollment(EnrollmentEntity(userId, courseId, ENROLLED_AT, pending = false))

    private fun reminderEntity(userId: String, courseId: String, due: Instant) = CourseReminderEntity(
        userId = userId,
        courseId = courseId,
        enabled = true,
        nextDueAt = due,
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

    private companion object {
        const val ANA = "ana"
        const val BETO = "beto"
        const val GRAPHS = "graphs"
        const val TREES = "trees"

        val ENROLLED_AT = Instant.parse("2025-03-01T10:00:00Z")
        val NOW = Instant.parse("2025-03-10T10:00:00Z")
        val ANA_DUE = Instant.parse("2025-03-11T18:00:00Z")
        val ANA_SECOND_DUE = Instant.parse("2025-03-12T18:00:00Z")
        val BETO_DUE = Instant.parse("2025-03-14T18:00:00Z")
    }
}
