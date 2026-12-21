package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.InMemoryCourseCopyStore
import es.ulpgc.pamn.dominio.course.progress.FakeProgressGateway
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.course.reminder.ReviewGrade
import es.ulpgc.pamn.dominio.data.progress.ProgressDatabase
import es.ulpgc.pamn.dominio.data.progress.ProgressModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Clock
import kotlin.time.Instant

// ReminderModule con una base en memoria y una alarma falsa: los casos de uso comparten el mismo
// almacén y el mismo SyncReminderSchedule.
@RunWith(AndroidJUnit4::class)
class ReminderModuleTest {

    private lateinit var database: ProgressDatabase
    private val sessions = InMemorySessionStore()
    private val alarm = RecordingAlarm()

    // Cuenta cuántas veces los casos de uso piden sincronizar el progreso (el ProgressSyncTrigger).
    private val syncRequests = AtomicInteger()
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
            enrolled = progress.enrolledCourses,
            pauses = progress.coursePauseStore,
            copies = InMemoryCourseCopyStore(),
            alarm = alarm,
            localClock = AndroidLocalReminderClock { ZoneId.of("Europe/Madrid") },
            notifier = {},
            progressSync = { syncRequests.incrementAndGet() },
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

    @Test
    fun switching_from_ana_to_beto_schedules_betos_future_reminder() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        assertEquals(Scheduled(TOMORROW_AT_SEVEN_PM), alarm.events.last())

        // Preparamos el recordatorio futuro de Beto con una fecha distinta a la de Ana.
        sessions.save(REMINDER_TEST_SESSION_BETO)
        progress.enrollmentStore.enroll(BETO_COURSE)
        module.reminderStore.update(BETO_COURSE) {
            CourseReminder(BETO_COURSE, enabled = true, state = ReminderState(nextDueAt = BETO_DUE), updatedAt = REMINDER_EDITED_AT)
        }

        // Volvemos a Ana y confirmamos que la alarma es la de Ana antes del cambio de sesión.
        sessions.save(REMINDER_TEST_SESSION)
        module.syncReminderSchedule.sync()
        assertEquals(Scheduled(TOMORROW_AT_SEVEN_PM), alarm.events.last())

        // Al cambiar de Ana a Beto, sync() programa exactamente la fecha de Beto.
        sessions.save(REMINDER_TEST_SESSION_BETO)
        module.syncReminderSchedule.sync()
        assertEquals(Scheduled(BETO_DUE), alarm.events.last())
    }

    // --- El disparador de sincronización (reminders sync, paso 5b): una vez si cambia algo, ninguna si no. ---

    @Test
    fun toggleCourseReminder_requests_a_sync_once_when_it_changes_and_never_when_it_does_not() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        assertEquals(1, syncRequests.get())

        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        assertEquals(1, syncRequests.get())
    }

    @Test
    fun toggleCoursePause_requests_a_sync_once_when_it_changes_and_never_when_it_does_not() = runBlocking {
        module.toggleCoursePause.setPaused(COURSE, paused = true)
        assertEquals(1, syncRequests.get())

        module.toggleCoursePause.setPaused(COURSE, paused = true)
        assertEquals(1, syncRequests.get())
    }

    @Test
    fun recordCoursePractice_requests_a_sync_once_when_it_changes_and_never_when_it_does_not() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        val before = syncRequests.get()

        module.recordCoursePractice.record(COURSE, ReviewGrade.GOOD)
        assertEquals(before + 1, syncRequests.get())

        // Un curso sin recordatorio no se toca.
        module.recordCoursePractice.record(BETO_COURSE, ReviewGrade.GOOD)
        assertEquals(before + 1, syncRequests.get())
    }

    @Test
    fun changeReminderAlgorithm_persists_in_store_and_requests_sync_only_when_it_changes() = runBlocking {
        module.changeReminderAlgorithm.change(ReminderAlgorithm.DEFAULT)
        assertEquals(0, syncRequests.get())

        module.changeReminderAlgorithm.change(ReminderAlgorithm.FSRS)
        assertEquals(1, syncRequests.get())
        assertEquals(ReminderAlgorithm.FSRS, module.reminderSettingsStore.settings().first().algorithm)

        module.changeReminderAlgorithm.change(ReminderAlgorithm.FSRS)
        assertEquals(1, syncRequests.get())
    }

    @Test
    fun changeReminderTime_requests_a_sync_whenever_time_changes_and_never_when_repeated() = runBlocking {
        // Incluso sin cursos con recordatorio, cambiar la hora pide sync (D4).
        module.changeReminderTime.change(ReminderTime(21, 0))
        assertEquals(1, syncRequests.get())
        assertEquals(ReminderTime(21, 0), module.reminderSettingsStore.settings().first().time)

        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        val before = syncRequests.get()

        module.changeReminderTime.change(ReminderTime(22, 0))
        assertEquals(before + 1, syncRequests.get())

        module.changeReminderTime.change(ReminderTime(22, 0))
        assertEquals(before + 1, syncRequests.get())
    }

    @Test
    fun clearUserReminders_removes_the_users_reminders_and_settings_and_cancels_the_alarm() = runBlocking {
        module.toggleCourseReminder.setEnabled(COURSE, enabled = true)
        module.changeReminderAlgorithm.change(ReminderAlgorithm.FSRS)
        assertEquals(Scheduled(TOMORROW_AT_SEVEN_PM), alarm.events.last())

        module.clearUserReminders.clearForUser(REMINDER_TEST_SESSION.account.id)

        assertNull(module.reminderStore.reminder(COURSE).first())
        assertEquals(ReminderSettings.DEFAULT, module.reminderSettingsStore.settings().first())
        assertEquals(Cancelled, alarm.events.last())
    }
}

private const val COURSE = "graphs"
private const val BETO_COURSE = "trees"
private val NOW = Instant.parse("2025-03-10T10:00:00Z")
private val TOMORROW_AT_SEVEN_PM = Instant.parse("2025-03-11T18:00:00Z")
private val BETO_DUE = Instant.parse("2025-03-14T18:00:00Z")
