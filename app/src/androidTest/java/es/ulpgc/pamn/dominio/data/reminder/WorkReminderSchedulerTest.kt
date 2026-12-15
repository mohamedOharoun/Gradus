package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// WorkReminderScheduler con WorkManagerTestInitHelper, como WorkSyncRequesterTest. El cálculo del
// retraso se prueba en la JVM (WorkReminderDelayTest); aquí, que llega al trabajo encolado.
// Ningún trabajo llega a ejecutarse: el retraso no se cumple nunca en estos tests.
@RunWith(AndroidJUnit4::class)
class WorkReminderSchedulerTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkReminderScheduler

    @Before
    fun setUp() {
        val fixture = ReminderWorkFixture(MutableTestClock(NOW))
        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(ReminderWorker.factory(fixture.notify))
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        scheduler = WorkReminderScheduler(workManager, MutableTestClock(NOW))
    }

    @After
    fun tearDown() {
        workManager.cancelAllWork().result.get()
    }

    private fun uniqueWorkInfos(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkReminderScheduler.WORK_NAME).get()

    @Test
    fun schedule_enqueues_the_unique_work_without_network_and_with_the_delay() {
        scheduler.schedule(NOW + 2.hours)

        val info = uniqueWorkInfos().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.NOT_REQUIRED, info.constraints.requiredNetworkType)
        assertEquals(2.hours.inWholeMilliseconds, info.initialDelayMillis)
    }

    @Test
    fun two_schedules_leave_a_single_work_the_last_one() {
        scheduler.schedule(NOW + 2.hours)
        val firstId = uniqueWorkInfos().single().id

        scheduler.schedule(NOW + 5.hours)

        val pending = uniqueWorkInfos().filter { it.state == WorkInfo.State.ENQUEUED }
        val last = pending.single()
        assertNotEquals(firstId, last.id)
        assertEquals(5.hours.inWholeMilliseconds, last.initialDelayMillis)
    }

    @Test
    fun cancel_removes_the_pending_work() {
        scheduler.schedule(NOW + 2.hours)

        scheduler.cancel()

        assertTrue(uniqueWorkInfos().none { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun cancel_without_work_does_nothing() {
        scheduler.cancel()

        assertTrue(uniqueWorkInfos().isEmpty())
    }
}

private val NOW = Instant.parse("2026-12-15T10:00:00Z")
