package es.ulpgc.pamn.dominio.data.reminder

import android.app.Notification
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// El contenido del aviso, sin publicarlo (recordatorios.md, paso 4a). Cada texto, en los dos idiomas.
@RunWith(AndroidJUnit4::class)
class ReminderNotificationFactoryTest {

    private fun build(language: String, vararg notices: ReminderNotice): Notification =
        ReminderNotificationFactory(ReminderNotificationTestSupport.contextIn(language)).build(notices.toList())

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    private fun Notification.lines() =
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }

    // ── Un curso ──

    @Test
    fun one_course_in_spanish_says_its_title() {
        val notification = build("es", ReminderNotice("a", "Álgebra"))

        assertEquals("Toca repasar «Álgebra»", notification.title())
        assertEquals("Unos minutos hoy ayudan a que no se olvide.", notification.text())
    }

    @Test
    fun one_course_in_english_says_its_title() {
        val notification = build("en", ReminderNotice("a", "Algebra"))

        assertEquals("Time to review “Algebra”", notification.title())
        assertEquals("A few minutes today help it stick.", notification.text())
    }

    // El título lo escribe el autor: va como dato, aunque lleve símbolos como % o $.
    @Test
    fun the_course_title_goes_in_as_data() {
        val notification = build("es", ReminderNotice("a", "100 % %1\$s"))

        assertEquals("Toca repasar «100 % %1\$s»", notification.title())
    }

    @Test
    fun one_course_without_title_in_spanish_uses_the_generic_text() {
        val notification = build("es", ReminderNotice("a", null))

        assertEquals("Toca repasar un curso", notification.title())
    }

    @Test
    fun one_course_without_title_in_english_uses_the_generic_text() {
        val notification = build("en", ReminderNotice("a", null))

        assertEquals("Time to review a course", notification.title())
    }

    // ── Varios cursos ──

    @Test
    fun several_courses_in_spanish_give_one_notice_with_the_count_and_the_list() {
        val notification = build(
            "es",
            ReminderNotice("a", "Álgebra"), ReminderNotice("b", null), ReminderNotice("c", "Cálculo"),
        )

        assertEquals("Toca repasar 3 cursos", notification.title())
        assertEquals(listOf("Álgebra", "Un curso", "Cálculo"), notification.lines())
    }

    @Test
    fun several_courses_in_english_give_one_notice_with_the_count_and_the_list() {
        val notification = build(
            "en",
            ReminderNotice("a", "Algebra"), ReminderNotice("b", null), ReminderNotice("c", "Calculus"),
        )

        assertEquals("Time to review 3 courses", notification.title())
        assertEquals(listOf("Algebra", "A course", "Calculus"), notification.lines())
    }

    @Test
    fun one_course_has_no_list() {
        assertNull(build("es", ReminderNotice("a", "Álgebra")).lines())
    }

    // ── Rasgos comunes ──

    @Test
    fun the_notice_has_the_reminder_look() {
        val notification = build("es", ReminderNotice("a", "Álgebra"))

        assertEquals(ReminderNotificationChannel.ID, notification.channelId)
        assertEquals(Notification.CATEGORY_REMINDER, notification.category)
        assertEquals(R.drawable.ic_schedule, notification.smallIcon.resId)
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertNotNull(notification.contentIntent)
    }

    @Test(expected = IllegalArgumentException::class)
    fun building_without_notices_is_rejected() {
        ReminderNotificationFactory(ReminderNotificationTestSupport.context).build(emptyList())
    }
}
