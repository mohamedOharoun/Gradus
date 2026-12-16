package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// ReminderWorker con TestListenableWorkerBuilder y ReminderWorker.factory(...): no toca AppContainer.
@RunWith(AndroidJUnit4::class)
class ReminderWorkerTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun buildWorker(fixture: ReminderWorkFixture): ReminderWorker =
        TestListenableWorkerBuilder<ReminderWorker>(context)
            .setWorkerFactory(ReminderWorker.factory(fixture.notify))
            .build()

    @Test
    fun with_due_reminders_it_notifies_and_succeeds() = runBlocking {
        val fixture = ReminderWorkFixture(MutableTestClock(NOW)).loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours)

        val result = buildWorker(fixture).doWork()

        assertEquals(Result.success(), result)
        assertEquals(listOf(listOf(ReminderNotice("graphs", null))), fixture.notified)
    }

    @Test
    fun without_session_it_does_not_notify_and_succeeds() = runBlocking {
        val fixture = ReminderWorkFixture(MutableTestClock(NOW)).loggedIn()
        fixture.remind("graphs", due = NOW - 1.hours)
        fixture.sessions.clear()

        val result = buildWorker(fixture).doWork()

        assertEquals(Result.success(), result)
        assertTrue(fixture.notified.isEmpty())
    }

    // Documentado en ReminderWorker: no captura excepciones, así WorkManager marca el trabajo FAILED.
    @Test
    fun a_store_failure_comes_out_of_do_work() = runBlocking {
        val broken = IllegalStateException("room broke")
        val fixture = ReminderWorkFixture(MutableTestClock(NOW), reminderStore = { BrokenReminderStore(broken) })
            .loggedIn()

        val failure = runCatching { buildWorker(fixture).doWork() }.exceptionOrNull()

        assertSame(broken, failure)
        assertTrue(fixture.notified.isEmpty())
    }
}

private val NOW = Instant.parse("2026-12-15T10:00:00Z")

private class BrokenReminderStore(private val failure: Throwable) : ReminderStore {
    override fun reminders(): Flow<List<CourseReminder>> = flow { throw failure }
    override fun reminder(courseId: String): Flow<CourseReminder?> = flow { throw failure }
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) = throw failure
}
