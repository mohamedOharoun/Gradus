package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.ProgressFixture
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// Ayudas comunes de los tests de recordatorios.

internal val EIGHT: ReminderTime = ReminderTime(hour = 8, minute = 0)

internal fun at(iso: String): Instant = Instant.parse(iso)

// Desfase de la hora local respecto a UTC, en segundos (+2 h, -5 h…).
internal fun offset(hours: Int): Long = hours.hours.inWholeSeconds

internal fun reminderOf(
    courseId: String,
    dueAt: Instant,
    enabled: Boolean = true,
    lastReviewedAt: Instant? = null,
    memory: MemoryState = MemoryState(),
    updatedAt: Instant = REMINDER_EDITED_AT,
) = CourseReminder(courseId, enabled, ReminderState(dueAt, lastReviewedAt, memory), updatedAt)

// Fecha de edición por defecto de reminderOf: fija para que dos recordatorios iguales sean iguales.
internal val REMINDER_EDITED_AT: Instant = Instant.parse("2026-11-01T00:00:00Z")

// Reloj local falso (patrón Fake): una zona horaria con desfase fijo, calculada sobre segundos.
// floorDiv (y no /) para que los instantes anteriores a 1970 caigan en su día.
internal class FakeLocalReminderClock(private val offsetSeconds: Long = 0) : LocalReminderClock {
    override fun dueAt(from: Instant, days: Int, time: ReminderTime): Instant {
        val localDay = (from.epochSeconds + offsetSeconds).floorDiv(SECONDS_PER_DAY)
        val localResult = (localDay + days) * SECONDS_PER_DAY + time.hour * 3_600L + time.minute * 60L
        return Instant.fromEpochSeconds(localResult - offsetSeconds)
    }

    private companion object {
        const val SECONDS_PER_DAY = 86_400L
    }
}

internal sealed interface AlarmCall {
    data class Scheduled(val at: Instant) : AlarmCall
    data object Cancelled : AlarmCall
}

// Alarma falsa (patrón Spy): anota cada llamada para que el test compruebe la última.
internal class FakeAlarm : ReminderAlarmScheduler {
    val calls = mutableListOf<AlarmCall>()
    val last: AlarmCall? get() = calls.lastOrNull()

    override fun schedule(at: Instant) {
        calls += AlarmCall.Scheduled(at)
    }

    override fun cancel() {
        calls += AlarmCall.Cancelled
    }
}

// Decorador para el test del Mutex: la primera lectura de reminders() lee el valor y se queda
// esperando antes de entregarlo, hasta que el test abre la puerta.
internal class GatedReminderStore(private val delegate: ReminderStore) : ReminderStore by delegate {
    val gate = CompletableDeferred<Unit>()
    private var readings = 0

    override fun reminders(): Flow<List<CourseReminder>> = flow {
        val value = delegate.reminders().first()
        if (readings++ == 0) gate.await()
        emit(value)
    }
}

// Decorador que ejecuta `interfere` justo antes de la primera escritura: simula otra escritura que
// llega entre la lectura y el update de un caso de uso.
internal class InterferingReminderStore(
    private val delegate: ReminderStore,
    private val interfere: suspend () -> Unit,
) : ReminderStore by delegate {
    private var interfered = false

    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        if (!interfered) {
            interfered = true
            interfere()
        }
        delegate.update(courseId, change)
    }
}

// Decorador para simular un reintento del bucle CAS: ejecuta `change(stale)` descartando el
// resultado antes de delegar en el almacén real con el valor definitivo.
internal class RetryingReminderStore(
    private val delegate: ReminderStore,
    private val stale: CourseReminder?,
) : ReminderStore by delegate {

    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        change(stale)
        delegate.update(courseId, change)
    }
}

// Disparador falso de sincronización (patrón Spy): cuenta cuántas veces se pide subir progreso.
internal class FakeProgressSyncTrigger : ProgressSyncTrigger {
    var calls: Int = 0
        private set

    override fun requestSync() {
        calls++
    }

    fun reset() {
        calls = 0
    }
}

// Todo montado con dobles: sesiones, reloj e inscripciones de ProgressFixture, más recordatorios,
// ajustes, reloj local con el desfase dado y alarma falsa. Los casos de uso comparten un solo
// SyncReminderSchedule, como en la app.
internal class ReminderFixture(offsetSeconds: Long = 0) {
    val progress = ProgressFixture()
    val clock = progress.clock
    val store = InMemoryReminderStore(progress.sessions)
    val settings: ReminderSettingsStore = progress.store
    val localClock = FakeLocalReminderClock(offsetSeconds)
    val alarm = FakeAlarm()
    val progressSync = FakeProgressSyncTrigger()
    val sync = SyncReminderSchedule(store, progress.store, alarm, clock)
    val toggle = ToggleCourseReminder(store, progress.store, settings, localClock, sync, progressSync, clock)
    val practice = RecordCoursePractice(store, settings, localClock, sync, progressSync, clock)
    val changeTime = ChangeReminderTime(store, settings, localClock, sync, progressSync, clock)
    val changeAlgorithm = ChangeReminderAlgorithm(settings, progressSync, clock)
    val pause = ToggleCoursePause(progress.store, sync, progressSync, clock)

    suspend fun enrolledIn(vararg courseIds: String): ReminderFixture {
        progress.enrolledIn(*courseIds)
        return this
    }

    suspend fun reminder(courseId: String): CourseReminder? = store.reminder(courseId).first()

    suspend fun reminders(): List<CourseReminder> = store.reminders().first()

    // Escribe el recordatorio tal cual, sin pasar por los casos de uso.
    suspend fun put(reminder: CourseReminder) = store.update(reminder.courseId) { reminder }
}
