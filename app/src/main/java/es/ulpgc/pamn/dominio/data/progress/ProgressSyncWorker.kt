package es.ulpgc.pamn.dominio.data.progress

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import es.ulpgc.pamn.dominio.course.progress.BackgroundSyncDecision
import es.ulpgc.pamn.dominio.course.progress.SessionProgressSync
import es.ulpgc.pamn.dominio.course.progress.SessionSyncResult
import es.ulpgc.pamn.dominio.course.progress.SyncOutcome
import es.ulpgc.pamn.dominio.course.progress.backgroundSyncDecision
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.data.AppContainer

// Trabajo en segundo plano de WorkManager (CoroutineWorker): sincroniza el progreso con la sesión
// guardada (SessionProgressSync) y traduce la política pura (backgroundSyncDecision) a Result.
//
// No captura excepciones:
// - Los fallos de red/servidor nunca lanzan (llegan como SyncOutcome).
// - Un fallo del almacén (Room o lectura de sesión) se propaga y WorkManager marca el trabajo FAILED.
// - Una cancelación (CancellationException) se propaga limpiamente; como settle es atómico, lo
//   pendiente queda intacto para la siguiente ejecución.
//
// Tras un Synced, la fusión puede haber cambiado una pausa o un recordatorio (los del servidor ganan
// si son más nuevos), así que se reprograma la alarma con syncReminderSchedule.sync(). Va DESPUÉS de
// run(): settle ya está guardado. Si sync() lanza, la excepción se propaga igual que las del almacén
// (el trabajo queda FAILED); lo sincronizado no se pierde y la alarma se corrige en la siguiente
// llamada a sync() (arranque, cambio de sesión o cualquier edición de recordatorio o pausa).
class ProgressSyncWorker internal constructor(
    appContext: Context,
    params: WorkerParameters,
    private val sessionSync: SessionProgressSync,
    private val syncReminderSchedule: SyncReminderSchedule,
) : CoroutineWorker(appContext, params) {

    // Constructor estándar que usa la WorkerFactory por defecto de WorkManager en producción
    // (así no hace falta tocar AndroidManifest.xml ni desactivar el inicializador por defecto).
    constructor(appContext: Context, params: WorkerParameters) : this(
        appContext = appContext,
        params = params,
        sessionSync = AppContainer.sessionProgressSync,
        syncReminderSchedule = AppContainer.syncReminderSchedule,
    )

    override suspend fun doWork(): Result {
        val result = sessionSync.run()
        if (result.isSynced()) syncReminderSchedule.sync()
        return backgroundSyncDecision(result, runAttemptCount).toWorkResult()
    }

    companion object {
        // Factory Method para pruebas (TestListenableWorkerBuilder y WorkManagerTestInitHelper):
        // inyecta un SessionProgressSync y un SyncReminderSchedule controlados sin tocar el AppContainer real.
        fun factory(
            sessionSync: SessionProgressSync,
            syncReminderSchedule: SyncReminderSchedule,
        ): WorkerFactory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? =
                if (workerClassName == ProgressSyncWorker::class.java.name) {
                    ProgressSyncWorker(appContext, workerParameters, sessionSync, syncReminderSchedule)
                } else {
                    null
                }
        }
    }
}

// Solo un Synced pudo cambiar pausas o recordatorios locales: el resto de desenlaces no fusiona nada.
private fun SessionSyncResult.isSynced(): Boolean =
    this is SessionSyncResult.Finished && outcome is SyncOutcome.Synced

internal fun BackgroundSyncDecision.toWorkResult(): ListenableWorker.Result = when (this) {
    BackgroundSyncDecision.Done -> ListenableWorker.Result.success()
    BackgroundSyncDecision.Retry -> ListenableWorker.Result.retry()
    BackgroundSyncDecision.GiveUp -> ListenableWorker.Result.failure()
}
