package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import es.ulpgc.pamn.dominio.data.AppContainer

// Trabajo de WorkManager que hace sonar la alarma de recordatorios (recordatorios.md, D7). Toda la
// lógica está en NotifyDueReminders.
//
// No captura excepciones: un fallo de Room o de la sesión sale de doWork() y WorkManager marca el
// trabajo FAILED. La alarma se vuelve a programar la próxima vez que se abra la app (paso 4c).
class ReminderWorker internal constructor(
    appContext: Context,
    params: WorkerParameters,
    private val notifyDueReminders: NotifyDueReminders,
) : CoroutineWorker(appContext, params) {

    // Constructor estándar que usa la WorkerFactory por defecto de WorkManager en producción.
    constructor(appContext: Context, params: WorkerParameters) : this(
        appContext = appContext,
        params = params,
        notifyDueReminders = AppContainer.notifyDueReminders,
    )

    override suspend fun doWork(): Result {
        notifyDueReminders.run()
        return Result.success()
    }

    companion object {
        // Factory Method para pruebas: inyecta un NotifyDueReminders con fakes sin tocar AppContainer.
        fun factory(notifyDueReminders: NotifyDueReminders): WorkerFactory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? =
                if (workerClassName == ReminderWorker::class.java.name) {
                    ReminderWorker(appContext, workerParameters, notifyDueReminders)
                } else {
                    null
                }
        }
    }
}
