package es.ulpgc.pamn.dominio.data.reminder

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // ── reminderCourseId: lo que MainActivity lee del Intent ──

    @Test
    fun reminderCourseId_returns_the_extra() {
        assertEquals("algebra", reminderIntent(context, courseId = "algebra").reminderCourseId())
    }

    @Test
    fun reminderCourseId_is_null_without_the_extra() {
        assertNull(reminderIntent(context, courseId = null).reminderCourseId())
    }

    // Con un id vacío la ruta del curso podría fallar.
    @Test
    fun reminderCourseId_is_null_when_the_extra_is_empty_or_blank() {
        assertNull(reminderIntent(context, courseId = "").reminderCourseId())
        assertNull(reminderIntent(context, courseId = "   ").reminderCourseId())
    }

    // MainActivity está exportada: solo se aceptan ids con la forma de los nuestros ([A-Za-z0-9-]{1,64}).
    @Test
    fun reminderCourseId_accepts_a_uuid_a_slug_and_a_64_character_id() {
        val ids = listOf("3f2b8c1e-9a4d-4e7b-8c55-0d1f6a7b9e21", "teoria-de-grafos", "a".repeat(64))

        for (id in ids) {
            assertEquals(id, reminderIntent(context, courseId = id).reminderCourseId())
        }
    }

    @Test
    fun reminderCourseId_rejects_ids_that_do_not_look_like_ours() {
        val ids = listOf("..", ".", "a/b", "a b", "a?b", "algebra\n", "a".repeat(65))

        for (id in ids) {
            assertNull("«$id» debería rechazarse", reminderIntent(context, courseId = id).reminderCourseId())
        }
    }

    // Al abrir la app desde «Recientes», Android puede repetir el Intent de un aviso antiguo: ya se atendió.
    @Test
    fun reminderCourseId_is_null_when_launched_from_recents() {
        val intent = reminderIntent(context, courseId = "algebra").apply {
            addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        }

        assertNull(intent.reminderCourseId())
    }
}
