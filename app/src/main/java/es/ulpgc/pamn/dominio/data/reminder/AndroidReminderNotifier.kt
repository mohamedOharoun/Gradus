package es.ulpgc.pamn.dominio.data.reminder

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

// Muestra el aviso de repaso. Siempre usa el mismo id: una notificación nueva sustituye a la anterior.
class AndroidReminderNotifier(
    private val context: Context,
    private val factory: ReminderNotificationFactory = ReminderNotificationFactory(context),
) : ReminderNotifier {

    // Sin avisos o sin permiso, no hace nada ni lanza. checkSelfPermission responde también antes de
    // Android 13: con API < 33 mira si las notificaciones de la app están activadas.
    override fun notify(notices: List<ReminderNotice>) {
        if (notices.isEmpty()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, factory.build(notices))
    }

    companion object {
        const val NOTIFICATION_ID = 1
    }
}
