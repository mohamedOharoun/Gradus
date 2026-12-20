package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.testing.ENGLISH_STRINGS_PATH
import es.ulpgc.pamn.dominio.ui.testing.SPANISH_STRINGS_PATH
import es.ulpgc.pamn.dominio.ui.testing.loadStrings
import es.ulpgc.pamn.dominio.ui.testing.readStringResource
import es.ulpgc.pamn.dominio.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale
import kotlin.time.Instant

// Los textos de la tarjeta del recordatorio (recordatorios.md, paso 6c): cada línea de estado y la próxima
// fecha («hoy», «mañana», otro día u otro año) con su hora en 12 o 24 h, en español e inglés.
// Las fechas son de Madrid en invierno (UTC + 1). El 15 de diciembre de 2026 es martes.
class CourseReminderTextsTest {

    private val madrid = ZoneId.of("Europe/Madrid")

    // Los patrones de strings.xml (home_date_pattern y reminder_date_year_pattern) en cada idioma.
    private val spanish = ReminderDateFormat(
        zone = madrid,
        is24Hour = true,
        locale = Locale.forLanguageTag("es-ES"),
        sameYearPattern = "EEEE, d 'de' MMMM",
        otherYearPattern = "d 'de' MMMM 'de' yyyy",
    )
    private val english = ReminderDateFormat(
        zone = madrid,
        is24Hour = false,
        locale = Locale.forLanguageTag("en-US"),
        sameYearPattern = "EEEE, MMMM d",
        otherYearPattern = "MMMM d, yyyy",
    )

    // Martes 15 de diciembre de 2026, 11:00 en Madrid.
    private val now = Instant.parse("2026-12-15T10:00:00Z")

    private fun at(text: String) = Instant.parse(text)

    private fun day(text: String) = UiText.raw(text)

    private val today = UiText.of(R.string.reminder_today)
    private val tomorrow = UiText.of(R.string.reminder_tomorrow)

    // ── Línea de estado ──

    @Test
    fun `off says how it works`() {
        assertEquals(UiText.of(R.string.reminder_course_off), CourseReminderStatus.Off.text(now, spanish))
    }

    @Test
    fun `muted says it is paused`() {
        assertEquals(UiText.of(R.string.reminder_course_muted), CourseReminderStatus.Muted.text(now, spanish))
    }

    @Test
    fun `due says it is time to practice`() {
        assertEquals(UiText.of(R.string.reminder_course_due), CourseReminderStatus.Due.text(now, spanish))
    }

    @Test
    fun `next joins the day and the time`() {
        assertEquals(
            UiText.of(R.string.reminder_course_next, tomorrow, "19:00"),
            CourseReminderStatus.Next(at("2026-12-16T18:00:00Z")).text(now, spanish),
        )
    }

    // ── El día ──

    @Test
    fun `later the same day is today`() {
        assertEquals(today, reminderDayText(at("2026-12-15T22:00:00Z"), now, spanish))
    }

    @Test
    fun `the next calendar day is tomorrow`() {
        assertEquals(tomorrow, reminderDayText(at("2026-12-16T18:00:00Z"), now, spanish))
    }

    // A las 23:30, las 08:00 siguientes están a menos de 24 horas y ya son «mañana».
    @Test
    fun `less than 24 hours away on the next day is already tomorrow`() {
        val lateNight = at("2026-12-15T22:30:00Z")
        assertEquals(tomorrow, reminderDayText(at("2026-12-16T07:00:00Z"), lateNight, spanish))
    }

    // Y al revés: a menos de 48 horas, pero dos días de calendario después, ya es una fecha.
    @Test
    fun `two calendar days away is a date even if less than 48 hours`() {
        assertEquals(day("jueves, 17 de diciembre"), reminderDayText(at("2026-12-17T07:00:00Z"), now, spanish))
    }

    @Test
    fun `another day of the same year starts in lower case in spanish`() {
        assertEquals(day("martes, 22 de diciembre"), reminderDayText(at("2026-12-22T18:00:00Z"), now, spanish))
    }

    @Test
    fun `another day of the same year in english`() {
        assertEquals(day("Tuesday, December 22"), reminderDayText(at("2026-12-22T18:00:00Z"), now, english))
    }

    @Test
    fun `another year shows the year in spanish`() {
        assertEquals(day("5 de enero de 2027"), reminderDayText(at("2027-01-05T18:00:00Z"), now, spanish))
    }

    @Test
    fun `another year shows the year in english`() {
        assertEquals(day("January 5, 2027"), reminderDayText(at("2027-01-05T18:00:00Z"), now, english))
    }

    // Los intervalos pueden pasar de un año (FSRS y SM-2).
    @Test
    fun `more than a year away shows its year`() {
        assertEquals(day("5 de enero de 2028"), reminderDayText(at("2028-01-05T18:00:00Z"), now, spanish))
    }

    @Test
    fun `tomorrow wins over a change of year`() {
        val newYearsEve = at("2026-12-31T10:00:00Z")
        assertEquals(tomorrow, reminderDayText(at("2027-01-01T18:00:00Z"), newYearsEve, spanish))
    }

    // El día es el de la zona local: las 23:30 UTC ya son las 00:30 del día siguiente en Madrid.
    @Test
    fun `the day depends on the time zone`() {
        val nearMidnight = at("2026-12-15T23:30:00Z")
        assertEquals(tomorrow, reminderDayText(nearMidnight, now, spanish))
        assertEquals(today, reminderDayText(nearMidnight, now, spanish.copy(zone = ZoneId.of("UTC"))))
    }

    // ── La hora ──

    @Test
    fun `24 hour clock`() {
        assertEquals("19:00", reminderTimeText(at("2026-12-16T18:00:00Z"), spanish))
        assertEquals("08:05", reminderTimeText(at("2026-12-16T07:05:00Z"), spanish))
    }

    @Test
    fun `12 hour clock`() {
        assertEquals("7:00 PM", reminderTimeText(at("2026-12-16T18:00:00Z"), english))
        assertEquals("8:05 AM", reminderTimeText(at("2026-12-16T07:05:00Z"), english))
    }

    // La hora es la del aviso en la zona local, no la hora preferida: en verano Madrid es UTC + 2.
    @Test
    fun `the time is the local time of the reminder`() {
        assertEquals("20:00", reminderTimeText(at("2027-07-01T18:00:00Z"), spanish))
    }

    @Test
    fun `next in english with a 12 hour clock`() {
        assertEquals(
            UiText.of(R.string.reminder_course_next, day("Tuesday, December 22"), "7:00 PM"),
            CourseReminderStatus.Next(at("2026-12-22T18:00:00Z")).text(now, english),
        )
    }

    @Test
    fun `next today in spanish`() {
        assertEquals(
            UiText.of(R.string.reminder_course_next, today, "19:00"),
            CourseReminderStatus.Next(at("2026-12-15T18:00:00Z")).text(now, spanish),
        )
    }

    // ── Con mayúscula inicial (etiquetas independientes) ──

    @Test
    fun `capitalized today uses the capitalized resource`() {
        assertEquals(
            UiText.of(R.string.reminder_today_capitalized),
            reminderDayText(at("2026-12-15T22:00:00Z"), now, spanish, capitalized = true),
        )
        assertEquals(
            UiText.of(R.string.reminder_today_capitalized),
            reminderDayText(at("2026-12-15T22:00:00Z"), now, english, capitalized = true),
        )
    }

    @Test
    fun `capitalized tomorrow uses the capitalized resource`() {
        assertEquals(
            UiText.of(R.string.reminder_tomorrow_capitalized),
            reminderDayText(at("2026-12-16T18:00:00Z"), now, spanish, capitalized = true),
        )
        assertEquals(
            UiText.of(R.string.reminder_tomorrow_capitalized),
            reminderDayText(at("2026-12-16T18:00:00Z"), now, english, capitalized = true),
        )
    }

    @Test
    fun `capitalized date in spanish starts with an upper case letter`() {
        assertEquals(
            day("Martes, 22 de diciembre"),
            reminderDayText(at("2026-12-22T18:00:00Z"), now, spanish, capitalized = true),
        )
    }

    @Test
    fun `capitalized date in english stays upper case`() {
        assertEquals(
            day("Tuesday, December 22"),
            reminderDayText(at("2026-12-22T18:00:00Z"), now, english, capitalized = true),
        )
    }

    @Test
    fun `capitalized date in another year keeps digits and english month`() {
        assertEquals(
            day("5 de enero de 2027"),
            reminderDayText(at("2027-01-05T18:00:00Z"), now, spanish, capitalized = true),
        )
        assertEquals(
            day("January 5, 2027"),
            reminderDayText(at("2027-01-05T18:00:00Z"), now, english, capitalized = true),
        )
    }

    // ── Enlace secundario a Ajustes ──

    @Test
    fun `settings link texts use the expected string resources`() {
        assertEquals(UiText.of(R.string.reminder_method_hint), reminderMethodHintText())
        assertEquals(UiText.of(R.string.reminder_method_action), reminderMethodActionText())
        assertEquals(
            UiText.of(R.string.reminder_method_link, reminderMethodHintText(), reminderMethodActionText()),
            reminderMethodLinkText(),
        )
        assertEquals(UiText.of(R.string.reminder_method_description), reminderMethodDescription())
    }

    @Test
    fun `settings link strings exist in Spanish and English and TalkBack has no spoken symbols`() {
        assertEquals("Lo calcula tu método de repaso", readStringResource(SPANISH_STRINGS_PATH, "reminder_method_hint"))
        assertEquals("Cambiar en Ajustes ›", readStringResource(SPANISH_STRINGS_PATH, "reminder_method_action"))
        assertEquals("%1\$s · %2\$s", readStringResource(SPANISH_STRINGS_PATH, "reminder_method_link"))
        val esDesc = readStringResource(SPANISH_STRINGS_PATH, "reminder_method_description")
        assertEquals("Lo calcula tu método de repaso. Cambiar en Ajustes", esDesc)

        assertEquals("Set by your review method", readStringResource(ENGLISH_STRINGS_PATH, "reminder_method_hint"))
        assertEquals("Change in Settings ›", readStringResource(ENGLISH_STRINGS_PATH, "reminder_method_action"))
        assertEquals("%1\$s · %2\$s", readStringResource(ENGLISH_STRINGS_PATH, "reminder_method_link"))
        val enDesc = readStringResource(ENGLISH_STRINGS_PATH, "reminder_method_description")
        assertEquals("Set by your review method. Change in Settings", enDesc)

        listOf(esDesc, enDesc).forEach { phrase ->
            assertFalse("No debe incluir '·': $phrase", '·' in phrase)
            assertFalse("No debe incluir '›': $phrase", '›' in phrase)
            assertFalse("No debe incluir ':': $phrase", ':' in phrase)
        }
    }

    @Test
    fun `formatted settings link contains the exact action text in Spanish and English so highlighting works`() {
        listOf(SPANISH_STRINGS_PATH, ENGLISH_STRINGS_PATH).forEach { path ->
            val strings = loadStrings(path)
            val hint = strings.getValue("reminder_method_hint")
            val action = strings.getValue("reminder_method_action")
            val template = strings.getValue("reminder_method_link")
            val formatted = String.format(Locale.ROOT, template, hint, action)

            assertTrue("El enlace formateado debe contener la acción en $path: $formatted", action in formatted)
        }
    }
}
