package es.ulpgc.pamn.dominio.data.reminder

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// El Intent que abre la app desde el aviso (recordatorios.md, D9).
@RunWith(AndroidJUnit4::class)
class ReminderIntentsTest {

    private val context = ReminderNotificationTestSupport.context

    @Test
    fun one_course_carries_the_extra_with_its_id() {
        val intent = reminderIntent(context, courseId = "algebra")

        assertEquals("algebra", intent.getStringExtra(EXTRA_REMINDER_COURSE_ID))
    }

    @Test
    fun several_courses_carry_no_extra() {
        val intent = reminderIntent(context, courseId = null)

        assertFalse(intent.hasExtra(EXTRA_REMINDER_COURSE_ID))
    }

    @Test
    fun the_intent_opens_main_activity() {
        val intent = reminderIntent(context, courseId = "algebra")

        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    // NEW_TASK lo pide PendingIntent.getActivity al abrir desde fuera de una actividad;
    // CLEAR_TOP + SINGLE_TOP reutilizan la MainActivity que ya esté abierta.
    @Test
    fun the_intent_has_the_new_task_clear_top_and_single_top_flags() {
        val flags = reminderIntent(context, courseId = "algebra").flags

        assertTrue(flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
        assertTrue(flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
    }
}
