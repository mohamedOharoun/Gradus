package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// De extremo a extremo (recordatorios.md, 4b): WorkReminderScheduler real, ReminderWorker dentro del
// trabajo único y un reloj compartido que el test mueve. El worker reprograma con REPLACE el mismo
// trabajo que está ejecutando: comprueba que eso no pierde el aviso ni la alarma siguiente.
@RunWith(AndroidJUnit4::class)
class ReminderEndToEndTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var workManager: WorkManager

    @After
    fun tearDown() {
        if (::workManager.isInitialized) workManager.cancelAllWork().result.get()
    }

    @Test
    fun the_worker_notifies_once_and_leaves_a_new_work_for_the_next_due_date() = runBlocking {
        val clock = MutableTestClock(T0)
        // La configuración necesita el worker antes de que exista WorkManager: la alarma delega
        // en el scheduler real, que se crea justo después.
        lateinit var scheduler: WorkReminderScheduler
        val alarm = object : ReminderAlarmScheduler {
            override fun schedule(at: Instant) = scheduler.schedule(at)
            override fun cancel() = scheduler.cancel()
        }
        val fixture = ReminderWorkFixture(clock, alarm).loggedIn()
        fixture.remind("a-course", due = T1)
        fixture.remind("b-course", due = T2)

        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(ReminderWorker.factory(fixture.notify))
            .setClock { clock.now().toEpochMilliseconds() }
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        val testDriver = requireNotNull(WorkManagerTestInitHelper.getTestDriver(context))
        scheduler = WorkReminderScheduler(workManager, clock)

        // t0: la alarma queda para t1.
        fixture.sync.sync()
        val first = workManager.getWorkInfosForUniqueWork(WorkReminderScheduler.WORK_NAME).get().single()
        assertEquals((T1 - T0).inWholeMilliseconds, first.initialDelayMillis)

        // t1: suena la alarma.
        clock.current = T1
        testDriver.setInitialDelayMet(first.id)

        val next = withTimeout(5.seconds) {
            workManager.getWorkInfosForUniqueWorkFlow(WorkReminderScheduler.WORK_NAME)
                .first { infos -> infos.any { it.id != first.id && it.state == WorkInfo.State.ENQUEUED } }
                .single { it.id != first.id && it.state == WorkInfo.State.ENQUEUED }
        }

        assertEquals(listOf(listOf(ReminderNotice("a-course", null))), fixture.notified)
        assertNotEquals(first.id, next.id)
        assertEquals((T2 - T1).inWholeMilliseconds, next.initialDelayMillis)
    }
}

private val T0 = Instant.parse("2026-12-15T10:00:00Z")
private val T1 = T0 + 3.hours
private val T2 = T0 + 2.days
