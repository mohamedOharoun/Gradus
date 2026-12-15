package es.ulpgc.pamn.dominio.data.reminder

import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

// El canal de los avisos de repaso (recordatorios.md, D8).
@RunWith(AndroidJUnit4::class)
class ReminderNotificationChannelTest {

    private val context = ReminderNotificationTestSupport.context
    private val manager = NotificationManagerCompat.from(context)

    @Test
    fun the_channel_exists_with_its_id_and_default_importance() {
        ReminderNotificationChannel.ensure(context)

        val channel = manager.getNotificationChannelCompat("gradus_course_reminders")

        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel!!.importance)
    }

    @Test
    fun creating_the_channel_twice_leaves_only_one() {
        ReminderNotificationChannel.ensure(context)
        ReminderNotificationChannel.ensure(context)

        val ours = manager.notificationChannelsCompat.filter { it.id == "gradus_course_reminders" }

        assertEquals(1, ours.size)
    }

    @Test
    fun the_channel_has_a_name_and_a_description() {
        ReminderNotificationChannel.ensure(context)

        val channel = manager.getNotificationChannelCompat("gradus_course_reminders")!!

        assertEquals(context.getString(es.ulpgc.pamn.dominio.R.string.reminder_channel_name), channel.name)
        assertEquals(
            context.getString(es.ulpgc.pamn.dominio.R.string.reminder_channel_description),
            channel.description,
        )
    }
}
