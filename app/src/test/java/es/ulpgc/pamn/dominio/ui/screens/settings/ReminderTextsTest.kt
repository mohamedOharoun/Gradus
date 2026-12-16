package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

// Los textos de «Recordatorios» (recordatorios.md, paso 5): nombre y descripción de cada algoritmo, y la hora
// escrita como el móvil (24 h o 12 h).
class ReminderTextsTest {

    private val spanish = Locale.forLanguageTag("es-ES")
    private val english = Locale.forLanguageTag("en-US")

    // ── Algoritmos ──

    @Test
    fun `each algorithm has its own name`() {
        assertEquals(UiText.of(R.string.reminder_algorithm_sm2_name), ReminderAlgorithm.SM2.title())
        assertEquals(UiText.of(R.string.reminder_algorithm_leitner_name), ReminderAlgorithm.LEITNER.title())
        assertEquals(UiText.of(R.string.reminder_algorithm_fsrs_name), ReminderAlgorithm.FSRS.title())
    }

    @Test
    fun `each algorithm has its own description`() {
        assertEquals(UiText.of(R.string.reminder_algorithm_sm2_description), ReminderAlgorithm.SM2.description())
        assertEquals(UiText.of(R.string.reminder_algorithm_leitner_description), ReminderAlgorithm.LEITNER.description())
        assertEquals(UiText.of(R.string.reminder_algorithm_fsrs_description), ReminderAlgorithm.FSRS.description())
    }

    @Test
    fun `no two algorithms share a name or a description`() {
        val algorithms = ReminderAlgorithm.entries
        assertEquals(algorithms.size, algorithms.map { it.title() }.toSet().size)
        assertEquals(algorithms.size, algorithms.map { it.description() }.toSet().size)
    }

    // ── La hora en 24 h ──

    @Test
    fun `24 hour clock writes the hour with two digits`() {
        assertEquals("19:00", formatReminderTime(ReminderTime(19, 0), is24Hour = true, locale = spanish))
        assertEquals("07:30", formatReminderTime(ReminderTime(7, 30), is24Hour = true, locale = spanish))
    }

    @Test
    fun `24 hour clock midnight is 00 00`() {
        assertEquals("00:00", formatReminderTime(ReminderTime(0, 0), is24Hour = true, locale = english))
    }

    @Test
    fun `24 hour clock noon is 12 00`() {
        assertEquals("12:00", formatReminderTime(ReminderTime(12, 0), is24Hour = true, locale = english))
    }

    @Test
    fun `24 hour clock minutes below 10 have a leading zero`() {
        assertEquals("19:05", formatReminderTime(ReminderTime(19, 5), is24Hour = true, locale = spanish))
    }

    // ── La hora en 12 h ──
    // Java escribe el espacio antes de AM/PM como espacio fino no separable (U+202F) desde su versión 20;
    // se compara con el espacio que devuelva la versión que ejecuta el test, no con uno fijo.

    private val englishSpace = formatReminderTime(ReminderTime(19, 0), is24Hour = false, locale = english)[4].toString()

    @Test
    fun `12 hour clock in english uses AM and PM`() {
        assertEquals("7:00${englishSpace}PM", formatReminderTime(ReminderTime(19, 0), is24Hour = false, locale = english))
        assertEquals("7:30${englishSpace}AM", formatReminderTime(ReminderTime(7, 30), is24Hour = false, locale = english))
    }

    @Test
    fun `12 hour clock midnight is 12 00 AM`() {
        assertEquals("12:00${englishSpace}AM", formatReminderTime(ReminderTime(0, 0), is24Hour = false, locale = english))
    }

    @Test
    fun `12 hour clock noon is 12 00 PM`() {
        assertEquals("12:00${englishSpace}PM", formatReminderTime(ReminderTime(12, 0), is24Hour = false, locale = english))
    }

    @Test
    fun `12 hour clock minutes below 10 have a leading zero`() {
        assertEquals("7:05${englishSpace}PM", formatReminderTime(ReminderTime(19, 5), is24Hour = false, locale = english))
    }

    // En español el marcador lleva espacios especiales («p. m.»): solo se comprueba lo que no depende de ellos.
    @Test
    fun `12 hour clock in spanish writes the hour without leading zero and a p m marker`() {
        val text = formatReminderTime(ReminderTime(19, 5), is24Hour = false, locale = spanish)
        val plain = text.replace(Regex("[\\u00A0\\u202F]"), " ")
        assertEquals(text, "7:05 p. m.", plain)
    }
}
