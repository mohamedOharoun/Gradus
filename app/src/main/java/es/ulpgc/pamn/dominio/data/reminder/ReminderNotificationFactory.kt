package es.ulpgc.pamn.dominio.data.reminder

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import es.ulpgc.pamn.dominio.R

// Factory Method: construye la Notification sin publicarla, para comprobar su contenido en un test.
// Quien la muestra es AndroidReminderNotifier. Los textos salen del Context recibido, así que
// salen en el idioma de ese Context.
class ReminderNotificationFactory(private val context: Context) {

    // Un curso: su título y, al tocarla, abre su curso. Varios: una sola notificación con el número
    // de cursos y la lista de títulos; al tocarla, solo abre la app. `notices` no puede estar vacía.
    fun build(notices: List<ReminderNotice>): Notification {
        require(notices.isNotEmpty()) { "Hace falta al menos un aviso." }
        val single = notices.singleOrNull()

        val builder = NotificationCompat.Builder(context, ReminderNotificationChannel.ID)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentText(context.getString(R.string.reminder_notice_body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(courseId = single?.courseId))

        if (single != null) {
            builder.setContentTitle(singleTitle(single))
        } else {
            builder.setContentTitle(
                context.resources.getQuantityString(
                    R.plurals.reminder_notice_title_many, notices.size, notices.size,
                ),
            )
            builder.setStyle(
                NotificationCompat.InboxStyle().also { style ->
                    notices.forEach { style.addLine(listTitle(it)) }
                },
            )
        }
        return builder.build()
    }

    private fun singleTitle(notice: ReminderNotice): String =
        if (notice.title == null) {
            context.getString(R.string.reminder_notice_title_untitled)
        } else {
            context.getString(R.string.reminder_notice_title, notice.title)
        }

    private fun listTitle(notice: ReminderNotice): String =
        notice.title ?: context.getString(R.string.reminder_notice_list_untitled)

    // PendingIntent: un permiso que le damos al sistema para abrir la app más tarde, como si
    // fuéramos nosotros. IMMUTABLE: el sistema no puede cambiar el Intent. UPDATE_CURRENT: si ya hay
    // uno igual, se reemplaza su contenido, para que no quede el curso de un aviso anterior.
    private fun openApp(courseId: String?): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            reminderIntent(context, courseId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
