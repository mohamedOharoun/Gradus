package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.InMemoryCourseCopyStore
import es.ulpgc.pamn.dominio.course.progress.FakeProgressGateway
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.data.progress.ProgressDatabase
import es.ulpgc.pamn.dominio.data.progress.ProgressModule
import es.ulpgc.pamn.dominio.settings.InMemorySettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant

// ReminderModule con una base en memoria y una alarma falsa: los casos de uso comparten el mismo
// almacén y el mismo SyncReminderSchedule.
@RunWith(AndroidJUnit4::class)
class ReminderModuleTest {

    private lateinit var database: ProgressDatabase
    private val sessions = InMemorySessionStore()
    private val alarm = RecordingAlarm()
    private lateinit var progress: ProgressModule
    private lateinit var module: ReminderModule

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ProgressDatabase::class.java,
        ).build()
        sessions.save(REMINDER_TEST_SESSION)
        progress = ProgressModule(database, sessions, FakeProgressGateway())
        module = ReminderModule(
            database = database,
            sessions = sessions,
            settings = InMemorySettingsStore(),
            enrolled = progress.enrolledCourses,
            pauses = progress.coursePauseStore,
            copies = InMemoryCourseCopyStore(),
            alarm = alarm,
            localClock = AndroidLocalReminderClock { ZoneId.of("Europe/Madrid") },
            notifier = {},
            clock = object : Clock {
                override fun now(): Instant = NOW
            },
        )
        progress.enrollmentStore.enroll(COURSE)
    }

    @After
    fun tearDown() {
        database.close()
    }

    // Fecha literal: mañana a las 19:00 (hora por defecto) en Madrid, calculada desde NOW. Si
    // ReminderModule no pasara su `clock` a los casos de uso, saldría otra fecha.
    @Test
    fun enabling_a_reminder_is_seen_in_the_store_and_schedules_the_alarm() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)

        val reminder = requireNotNull(module.reminderStore.reminder(COURSE).first())
        assertTrue(reminder.enabled)
        assertEquals(TOMORROW_AT_SEVEN_PM, reminder.state.nextDueAt)
        assertEquals(listOf<Any>(Scheduled(TOMORROW_AT_SEVEN_PM)), alarm.events)
    }

    @Test
    fun pausing_the_course_removes_the_alarm() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)

        module.toggleCoursePause.setPaused(COURSE, paused = true)

        assertTrue(progress.coursePauseStore.paused(COURSE).first())
        assertEquals(Cancelled, alarm.events.last())
    }
}

private const val COURSE = "graphs"
private val NOW = Instant.parse("2025-03-10T10:00:00Z")
private val TOMORROW_AT_SEVEN_PM = Instant.parse("2025-03-11T18:00:00Z")

private data class Scheduled(val at: Instant)
private data object Cancelled

private class RecordingAlarm : ReminderAlarmScheduler {
    val events = mutableListOf<Any>()

    override fun schedule(at: Instant) {
        events += Scheduled(at)
    }

    override fun cancel() {
        events += Cancelled
    }
}
