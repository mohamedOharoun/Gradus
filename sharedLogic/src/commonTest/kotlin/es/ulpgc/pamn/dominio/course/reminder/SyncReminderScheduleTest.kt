package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.START
import es.ulpgc.pamn.dominio.course.progress.pauseOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

// SyncReminderSchedule: una sola alarma para el siguiente vencimiento futuro (recordatorios.md, D7).
class SyncReminderScheduleTest {

    @Test
    fun `schedules the earliest future reminder`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles")
        fixture.put(reminderOf("grafos", START + 2.days))
        fixture.put(reminderOf("arboles", START + 1.days))

        fixture.sync.sync()

        assertEquals(listOf<AlarmCall>(AlarmCall.Scheduled(START + 1.days)), fixture.alarm.calls)
    }

    @Test
    fun `ignores disabled and paused reminders`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos", "arboles", "listas")
        fixture.put(reminderOf("grafos", START + 1.days, enabled = false))
        fixture.put(reminderOf("arboles", START + 2.days))
        fixture.put(reminderOf("listas", START + 3.days))
        fixture.progress.store.setPause("arboles", pauseOf(true))

        fixture.sync.sync()

        assertEquals(AlarmCall.Scheduled(START + 3.days), fixture.alarm.last)
    }

    @Test
    fun `cancels without reminders`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        fixture.sync.sync()

        assertEquals(listOf<AlarmCall>(AlarmCall.Cancelled), fixture.alarm.calls)
    }

    @Test
    fun `cancels when every reminder is due`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", START - 1.hours))

        fixture.sync.sync()

        assertEquals(listOf<AlarmCall>(AlarmCall.Cancelled), fixture.alarm.calls)
    }

    @Test
    fun `cancels without session`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", START + 1.days))
        fixture.progress.sessions.clear()

        fixture.sync.sync()

        assertEquals(listOf<AlarmCall>(AlarmCall.Cancelled), fixture.alarm.calls)
    }

    // La primera llamada lee los datos viejos y se queda bloqueada; mientras, cambian los datos y
    // empieza la segunda. Sin el Mutex, la segunda programaría los nuevos y la primera, al
    // desbloquearse, los pisaría con los viejos.
    @Test
    fun `two overlapping syncs leave the alarm of the latest data`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.put(reminderOf("grafos", START + 1.days))
        val gated = GatedReminderStore(fixture.store)
        val sync = SyncReminderSchedule(gated, fixture.progress.store, fixture.alarm, fixture.clock)

        launch { sync.sync() }
        testScheduler.runCurrent()
        fixture.put(reminderOf("grafos", START + 2.days))
        launch { sync.sync() }
        testScheduler.runCurrent()
        gated.gate.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertEquals(
            listOf<AlarmCall>(AlarmCall.Scheduled(START + 1.days), AlarmCall.Scheduled(START + 2.days)),
            fixture.alarm.calls,
        )
    }
}
