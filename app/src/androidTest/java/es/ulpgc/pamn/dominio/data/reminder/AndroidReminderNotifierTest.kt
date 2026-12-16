package es.ulpgc.pamn.dominio.data.reminder

import android.app.Notification
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.data.reminder.ReminderNotificationTestSupport as Support
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Mostrar el aviso de forma segura (recordatorios.md, paso 4a). El permiso real se concede siempre:
// así, el test «sin permiso» solo pasa si el código de verdad lo comprueba.
@RunWith(AndroidJUnit4::class)
class AndroidReminderNotifierTest {

    private val context = Support.context

    // Responde PERMISSION_DENIED a cualquier permiso, sin tocar el permiso real (revocarlo
    // haría que Android matara el proceso del test).
    private class DeniedPermissionContext(base: Context) : ContextWrapper(base) {
        override fun checkPermission(permission: String, pid: Int, uid: Int) = PackageManager.PERMISSION_DENIED
    }

    @Before
    fun setUp() {
        Support.grantNotifications()
        ReminderNotificationChannel.ensure(context)
        Support.clear()
    }

    @After
    fun tearDown() = Support.clear()

    private fun titleOfShown(): String? =
        Support.reminders().singleOrNull()?.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    @Test
    fun with_permission_the_notice_appears() {
        AndroidReminderNotifier(context).notify(listOf(ReminderNotice("a", "Álgebra")))

        Support.awaitUntil { Support.reminders().size == 1 }
    }

    @Test
    fun a_second_notice_replaces_the_first() {
        val notifier = AndroidReminderNotifier(context)

        notifier.notify(listOf(ReminderNotice("a", "Primero")))
        Support.awaitUntil { Support.reminders().size == 1 }
        notifier.notify(listOf(ReminderNotice("b", "Segundo")))
        Support.awaitUntil { titleOfShown()?.contains("Segundo") == true }

        assertEquals(1, Support.reminders().size)
    }

    @Test
    fun an_empty_list_shows_nothing() {
        AndroidReminderNotifier(context).notify(emptyList())
        Support.awaitProcessed()

        assertTrue(Support.reminders().isEmpty())
    }

    // Con el permiso real concedido, solo el ContextWrapper dice «denegado»: si faltara la
    // comprobación en el código, el aviso aparecería y el test fallaría.
    // Antes de Android 13 checkSelfPermission no pregunta al Context (mira si las notificaciones
    // están activadas), así que el wrapper no sirve y el test no aplica.
    @Test
    fun without_permission_it_shows_nothing_and_does_not_throw() {
        assumeTrue(Build.VERSION.SDK_INT >= 33)

        AndroidReminderNotifier(DeniedPermissionContext(context))
            .notify(listOf(ReminderNotice("a", "Álgebra")))
        Support.awaitProcessed()

        assertTrue(Support.reminders().isEmpty())
    }
}
