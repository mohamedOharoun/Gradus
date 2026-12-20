package es.ulpgc.pamn.dominio.ui.screens.course

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.text.StringResolver
import es.ulpgc.pamn.dominio.ui.text.resolve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.time.Instant

// Textos visibles y frases de TalkBack de la píldora de cabecera (mejoras-recordatorios.md, paso 3),
// resueltos con los ficheros reales strings.xml (ES y EN) para atrapar erratas o símbolos sobrantes.
class CourseHeaderTextsTest {

    private val spanishStrings = loadStrings("src/main/res/values/strings.xml")
    private val englishStrings = loadStrings("src/main/res/values-en/strings.xml")

    private val spanish = xmlResolver(spanishStrings)
    private val english = xmlResolver(englishStrings)

    private val spanishFormat = ReminderDateFormat(
        zone = ZoneId.of("UTC"),
        is24Hour = true,
        locale = Locale.forLanguageTag("es"),
        sameYearPattern = spanishStrings.getValue("home_date_pattern"),
        otherYearPattern = spanishStrings.getValue("reminder_date_year_pattern"),
    )

    private val englishFormat = ReminderDateFormat(
        zone = ZoneId.of("UTC"),
        is24Hour = false,
        locale = Locale.ENGLISH,
        sameYearPattern = englishStrings.getValue("home_date_pattern"),
        otherYearPattern = englishStrings.getValue("reminder_date_year_pattern"),
    )

    private val now = Instant.parse("2026-12-16T10:00:00Z")

    @Test
    fun `paused label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Paused
        assertEquals("Pausado", pill.label(spanishFormat).resolve(spanish))
        assertEquals("Curso pausado. Abrir información del curso", pill.description(spanishFormat).resolve(spanish))
        assertEquals("Paused", pill.label(englishFormat).resolve(english))
        assertEquals("Course paused. Open course info", pill.description(englishFormat).resolve(english))
    }

    @Test
    fun `due label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Due
        assertEquals("Recordatorio: toca hoy", pill.label(spanishFormat).resolve(spanish))
        assertEquals(
            "Recordatorio pendiente para hoy. Abrir información del curso",
            pill.description(spanishFormat).resolve(spanish),
        )
        assertEquals("Reminder: due today", pill.label(englishFormat).resolve(english))
        assertEquals("Reminder due today. Open course info", pill.description(englishFormat).resolve(english))
    }

    @Test
    fun `next today label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-16T19:00:00Z"), now = now)
        assertEquals("Recordatorio: hoy · 19:00", pill.label(spanishFormat).resolve(spanish))
        assertEquals(
            "Recordatorio hoy a las 19:00. Abrir información del curso",
            pill.description(spanishFormat).resolve(spanish),
        )
        assertEquals("Reminder: today · 7:00 PM", pill.label(englishFormat).resolve(english))
        assertEquals("Reminder today at 7:00 PM. Open course info", pill.description(englishFormat).resolve(english))
    }

    @Test
    fun `next tomorrow label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-17T19:00:00Z"), now = now)
        assertEquals("Recordatorio: mañana · 19:00", pill.label(spanishFormat).resolve(spanish))
        assertEquals(
            "Recordatorio mañana a las 19:00. Abrir información del curso",
            pill.description(spanishFormat).resolve(spanish),
        )
        assertEquals("Reminder: tomorrow · 7:00 PM", pill.label(englishFormat).resolve(english))
        assertEquals(
            "Reminder tomorrow at 7:00 PM. Open course info",
            pill.description(englishFormat).resolve(english),
        )
    }

    @Test
    fun `next other date same year label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-22T19:00:00Z"), now = now)
        assertEquals("Recordatorio: martes, 22 de diciembre · 19:00", pill.label(spanishFormat).resolve(spanish))
        assertEquals(
            "Recordatorio martes, 22 de diciembre a las 19:00. Abrir información del curso",
            pill.description(spanishFormat).resolve(spanish),
        )
        assertEquals("Reminder: Tuesday, December 22 · 7:00 PM", pill.label(englishFormat).resolve(english))
        assertEquals(
            "Reminder Tuesday, December 22 at 7:00 PM. Open course info",
            pill.description(englishFormat).resolve(english),
        )
    }

    @Test
    fun `next other year label and talkback description in spanish and english`() {
        val pill = CourseHeaderPill.Next(at = Instant.parse("2028-01-05T08:30:00Z"), now = now)
        assertEquals("Recordatorio: 5 de enero de 2028 · 08:30", pill.label(spanishFormat).resolve(spanish))
        assertEquals(
            "Recordatorio 5 de enero de 2028 a las 08:30. Abrir información del curso",
            pill.description(spanishFormat).resolve(spanish),
        )
        assertEquals("Reminder: January 5, 2028 · 8:30 AM", pill.label(englishFormat).resolve(english))
        assertEquals(
            "Reminder January 5, 2028 at 8:30 AM. Open course info",
            pill.description(englishFormat).resolve(english),
        )
    }

    @Test
    fun `talkback descriptions never contain decorative symbols`() {
        val pills = listOf(
            CourseHeaderPill.Paused,
            CourseHeaderPill.Due,
            CourseHeaderPill.Next(Instant.parse("2026-12-16T19:00:00Z"), now),
            CourseHeaderPill.Next(Instant.parse("2026-12-17T19:00:00Z"), now),
            CourseHeaderPill.Next(Instant.parse("2026-12-22T19:00:00Z"), now),
            CourseHeaderPill.Next(Instant.parse("2028-01-05T08:30:00Z"), now),
        )
        val decorativeSymbols = listOf("·", "›", ": ")
        for (pill in pills) {
            val es = pill.description(spanishFormat).resolve(spanish)
            val en = pill.description(englishFormat).resolve(english)
            for (symbol in decorativeSymbols) {
                assertFalse("ES contains '$symbol': $es", symbol in es)
                assertFalse("EN contains '$symbol': $en", symbol in en)
            }
        }
    }

    private fun xmlResolver(strings: Map<String, String>): StringResolver {
        val idToName = mapOf(
            R.string.course_paused to "course_paused",
            R.string.course_header_reminder_due to "course_header_reminder_due",
            R.string.course_header_reminder_next to "course_header_reminder_next",
            R.string.course_header_pill_paused_description to "course_header_pill_paused_description",
            R.string.course_header_pill_due_description to "course_header_pill_due_description",
            R.string.course_header_pill_next_description to "course_header_pill_next_description",
            R.string.reminder_today to "reminder_today",
            R.string.reminder_tomorrow to "reminder_tomorrow",
        )
        return object : StringResolver {
            override fun string(id: Int, args: List<Any>): String {
                val pattern = strings.getValue(idToName.getValue(id))
                return if (args.isEmpty()) pattern else String.format(Locale.ROOT, pattern, *args.toTypedArray())
            }

            override fun plural(id: Int, count: Int, args: List<Any>): String =
                error("No plurals expected in CourseHeaderTextsTest")
        }
    }

    private fun loadStrings(relativePath: String): Map<String, String> {
        val file = File(relativePath).takeIf(File::isFile) ?: File("app", relativePath)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i)
                val name = element.attributes.getNamedItem("name").nodeValue
                put(name, element.textContent.replace("\\'", "'"))
            }
        }
    }
}
