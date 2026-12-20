package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.InMemoryReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Instant

// Tests JVM de ReminderSyncLauncher (recordatorios.md, 4c): lanza sync() en appScope sin bloquear
// a quien lo pide, descarta Exception del almacén sin romper el scope ni bloquear el Mutex para
// peticiones siguientes, y siempre relanza CancellationException.
@OptIn(ExperimentalCoroutinesApi::class)
class ReminderSyncLauncherTest {

    private val now = Instant.parse("2026-12-15T10:00:00Z")
    private val tomorrow = Instant.parse("2026-12-16T18:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val reminder = CourseReminder("graphs", enabled = true, state = ReminderState(nextDueAt = tomorrow), updatedAt = REMINDER_EDITED_AT)

    @Test
    fun `requestSync schedules the alarm for the next future reminder`() = runTest {
        val alarm = TestAlarm()
        val store = ControlledReminderStore { listOf(reminder) }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), alarm, clock)
        val launcher = ReminderSyncLauncher(sync, this)

        launcher.requestSync()
        runCurrent()

        assertEquals(listOf<Any>(TestScheduled(tomorrow)), alarm.events)
    }

    @Test
    fun `requestSync cancels the alarm when there are no future reminders`() = runTest {
        val alarm = TestAlarm()
        val store = ControlledReminderStore { emptyList() }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), alarm, clock)
        val launcher = ReminderSyncLauncher(sync, this)

        launcher.requestSync()
        runCurrent()

        assertEquals(listOf<Any>(TestCancelled), alarm.events)
    }

    @Test
    fun `requestSync does not wait for sync to finish`() = runTest {
        val gate = CompletableDeferred<List<CourseReminder>>()
        val alarm = TestAlarm()
        val store = ControlledReminderStore { gate.await() }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), alarm, clock)
        val launcher = ReminderSyncLauncher(sync, this)

        launcher.requestSync()
        runCurrent()

        assertTrue(alarm.events.isEmpty())

        gate.complete(listOf(reminder))
        runCurrent()

        assertEquals(listOf<Any>(TestScheduled(tomorrow)), alarm.events)
    }

    // Usa el MISMO launcher y el MISMO SyncReminderSchedule: demuestra también que el Mutex de sync()
    // queda libre tras el fallo y que el ámbito sigue activo para peticiones posteriores.
    @Test
    fun `a store failure does not escape the scope and a later request still works`() = runTest {
        val uncaught = mutableListOf<Throwable>()
        val handler = CoroutineExceptionHandler { _, error -> uncaught += error }
        val alarm = TestAlarm()
        var attempts = 0
        val store = ControlledReminderStore {
            if (attempts++ == 0) throw IllegalStateException("database closed")
            listOf(reminder)
        }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), alarm, clock)
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob() + handler)
        val launcher = ReminderSyncLauncher(sync, launcherScope)

        launcher.requestSync()
        runCurrent()

        assertTrue(uncaught.isEmpty())
        assertTrue(launcherScope.isActive)
        assertTrue(alarm.events.isEmpty())

        launcher.requestSync()
        runCurrent()

        assertEquals(2, attempts)
        assertEquals(listOf<Any>(TestScheduled(tomorrow)), alarm.events)
        launcherScope.cancel()
    }

    // Si el almacén lanza CancellationException, no se traga en el catch(Exception):
    // la corrutina hija acaba cancelada y el SupervisorJob deja vivo el ámbito.
    @Test
    fun `CancellationException from reminder store is rethrown and not swallowed`() = runTest {
        val gate = CompletableDeferred<List<CourseReminder>>()
        val alarm = TestAlarm()
        val store = ControlledReminderStore { gate.await() }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), alarm, clock)
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val launcher = ReminderSyncLauncher(sync, launcherScope)

        launcher.requestSync()
        runCurrent()
        val childJob = launcherScope.coroutineContext.job.children.single()

        gate.cancel(CancellationException("cancelled"))
        runCurrent()

        assertTrue(childJob.isCancelled)
        assertTrue(launcherScope.isActive)
        assertTrue(alarm.events.isEmpty())
        launcherScope.cancel()
    }

    @Test
    fun `cancelling the launcher scope cancels an in-flight sync`() = runTest {
        val gate = CompletableDeferred<List<CourseReminder>>()
        var sawCancellation = false
        val store = ControlledReminderStore {
            try {
                gate.await()
            } catch (e: CancellationException) {
                sawCancellation = true
                throw e
            }
        }
        val sync = SyncReminderSchedule(store, InMemoryProgressStore(InMemorySessionStore()), TestAlarm(), clock)
        val launcherScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val launcher = ReminderSyncLauncher(sync, launcherScope)

        launcher.requestSync()
        runCurrent()
        val childJob = launcherScope.coroutineContext.job.children.single()

        launcherScope.cancel()
        runCurrent()

        assertTrue(sawCancellation)
        assertTrue(childJob.isCancelled)
    }
}

private data class TestScheduled(val at: Instant)
private data object TestCancelled

private class TestAlarm : ReminderAlarmScheduler {
    val events = mutableListOf<Any>()

    override fun schedule(at: Instant) {
        events += TestScheduled(at)
    }

    override fun cancel() {
        events += TestCancelled
    }
}

private class ControlledReminderStore(
    private val delegate: ReminderStore = InMemoryReminderStore(InMemorySessionStore()),
    private val onReminders: suspend () -> List<CourseReminder>,
) : ReminderStore by delegate {
    override fun reminders(): Flow<List<CourseReminder>> = flow { emit(onReminders()) }
}
