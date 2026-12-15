package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.text.UiText
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Los textos de los recordatorios (recordatorios.md, paso 5). El Paso 6 reutiliza formatReminderTime.

fun ReminderAlgorithm.title(): UiText = UiText.of(
    when (this) {
        ReminderAlgorithm.SM2 -> R.string.reminder_algorithm_sm2_name
        ReminderAlgorithm.LEITNER -> R.string.reminder_algorithm_leitner_name
        ReminderAlgorithm.FSRS -> R.string.reminder_algorithm_fsrs_name
    },
)

fun ReminderAlgorithm.description(): UiText = UiText.of(
    when (this) {
        ReminderAlgorithm.SM2 -> R.string.reminder_algorithm_sm2_description
        ReminderAlgorithm.LEITNER -> R.string.reminder_algorithm_leitner_description
        ReminderAlgorithm.FSRS -> R.string.reminder_algorithm_fsrs_description
    },
)

// La hora como la escribe el móvil: «19:05» con el reloj de 24 h, «7:05 PM» (o «7:05 p. m.») con el de 12 h.
// Función pura: `is24Hour` y `locale` los decide quien llama (el móvil o la app), para poder probarla.
fun formatReminderTime(time: ReminderTime, is24Hour: Boolean, locale: Locale): String {
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, locale).format(LocalTime.of(time.hour, time.minute))
}
