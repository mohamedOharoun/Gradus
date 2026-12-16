package es.ulpgc.pamn.dominio.data.reminder

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import es.ulpgc.pamn.dominio.R
import java.util.Locale

// Piezas comunes de los tests de avisos (docs/tareas/recordatorios.md, paso 4a).
internal object ReminderNotificationTestSupport {

    // Un `id` distinto al del aviso de repaso: sirve para saber que el sistema ya ha procesado
    // todo lo anterior (ver awaitProcessed).
    private const val SENTINEL_ID = 9_999

    val context: Context get() = ApplicationProvider.getApplicationContext()

    private val manager: NotificationManager
        get() = context.getSystemService(NotificationManager::class.java)

    // Un Context con los textos en el idioma pedido ("es" o "en"), sin cambiar el del móvil.
    fun contextIn(languageTag: String): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(languageTag))
        return context.createConfigurationContext(configuration)
    }

    // Concede el permiso real. En Android 12 o anterior no hay permiso que conceder.
    // No se revoca nunca: Android mata el proceso del test si se revoca el permiso en marcha.
    fun grantNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun reminders(): List<StatusBarNotification> =
        manager.activeNotifications.filter { it.id == AndroidReminderNotifier.NOTIFICATION_ID }

    // Cancelar también es asíncrono: se espera a que no quede nada, para que un test no vea restos
    // del anterior y pase sin motivo.
    fun clear() {
        manager.cancelAll()
        awaitUntil { manager.activeNotifications.isEmpty() }
    }

    // Espera, sin una pausa fija, a que se cumpla la condición. Falla si no ocurre en `timeoutMs`.
    fun awaitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val limit = SystemClock.elapsedRealtime() + timeoutMs
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < limit) { "No ocurrió en $timeoutMs ms" }
            Thread.sleep(POLL_MS)
        }
    }

    // Comprobar que algo NO aparece no se puede esperar. Se publica una notificación de control
    // después y, cuando aparece, las publicadas antes ya se han procesado (el sistema las atiende en orden).
    fun awaitProcessed() {
        val notification = NotificationCompat.Builder(context, ReminderNotificationChannel.ID)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentTitle("control")
            .build()
        manager.notify(SENTINEL_ID, notification)
        awaitUntil { manager.activeNotifications.any { it.id == SENTINEL_ID } }
        manager.cancel(SENTINEL_ID)
        // Cancelar es asíncrono: sin esperar, la de control podría verse en el test siguiente.
        awaitUntil { manager.activeNotifications.none { it.id == SENTINEL_ID } }
    }

    private const val POLL_MS = 50L
}
