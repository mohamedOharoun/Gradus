package es.ulpgc.pamn.dominio.data.reminder

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import es.ulpgc.pamn.dominio.R

// El canal de los avisos de repaso (recordatorios.md, D8). Desde Android 8 toda notificación va en un
// canal, y es el usuario quien decide en Ajustes del sistema cómo suena cada uno.
object ReminderNotificationChannel {

    const val ID = "gradus_course_reminders"

    // Crear un canal con un id que ya existe no duplica nada: se puede llamar varias veces.
    fun ensure(context: Context) {
        val channel = NotificationChannelCompat.Builder(ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.getString(R.string.reminder_channel_name))
            .setDescription(context.getString(R.string.reminder_channel_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }
}
