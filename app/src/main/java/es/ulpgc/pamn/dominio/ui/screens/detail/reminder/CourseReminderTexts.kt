package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.screens.settings.formatReminderTime
import es.ulpgc.pamn.dominio.ui.text.UiText
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant
import kotlin.time.toJavaInstant

// Los textos de la tarjeta del recordatorio, como funciones puras (se prueban en CourseReminderTextsTest).

// Todo lo que hace falta para escribir una fecha (objeto de parámetros). Lo decide quien llama: el móvil y
// la app en la tarjeta, valores fijos en tests y previews.
// - `sameYearPattern`: home_date_pattern («martes, 22 de diciembre»).
// - `otherYearPattern`: reminder_date_year_pattern («5 de enero de 2028»).
data class ReminderDateFormat(
    val zone: ZoneId,
    val is24Hour: Boolean,
    val locale: Locale,
    val sameYearPattern: String,
    val otherYearPattern: String,
)

fun CourseReminderStatus.text(now: Instant, format: ReminderDateFormat): UiText = when (this) {
    CourseReminderStatus.Off -> UiText.of(R.string.reminder_course_off)
    CourseReminderStatus.Muted -> UiText.of(R.string.reminder_course_muted)
    CourseReminderStatus.Due -> UiText.of(R.string.reminder_course_due)
    // «Próximo recordatorio: mañana · 19:00».
    is CourseReminderStatus.Next ->
        UiText.of(R.string.reminder_course_next, reminderDayText(at, now, format), reminderTimeText(at, format))
}

// «hoy» y «mañana» son días del calendario local, no 24 horas: a las 23:30, las 08:00 siguientes ya son
// «mañana». Otro día va con el patrón del año en curso o, si cambia el año, con el que lo incluye. Con
// `capitalized = true` (etiquetas sueltas) usa los recursos con mayúscula y `titlecase(format.locale)` en fechas.
fun reminderDayText(
    at: Instant,
    now: Instant,
    format: ReminderDateFormat,
    capitalized: Boolean = false,
): UiText {
    val day = at.localDate(format.zone)
    val today = now.localDate(format.zone)
    return when (day) {
        today -> UiText.of(if (capitalized) R.string.reminder_today_capitalized else R.string.reminder_today)
        today.plusDays(1) -> UiText.of(if (capitalized) R.string.reminder_tomorrow_capitalized else R.string.reminder_tomorrow)
        else -> {
            val pattern = if (day.year == today.year) format.sameYearPattern else format.otherYearPattern
            val formatted = DateTimeFormatter.ofPattern(pattern, format.locale).format(day)
            UiText.raw(if (capitalized) formatted.replaceFirstChar { it.titlecase(format.locale) } else formatted)
        }
    }
}

// La hora local del aviso (no la hora preferida: tras un cambio de zona o de horario manda la alarma),
// escrita como en Ajustes.
fun reminderTimeText(at: Instant, format: ReminderDateFormat): String {
    val local = at.toJavaInstant().atZone(format.zone).toLocalTime()
    return formatReminderTime(ReminderTime(local.hour, local.minute), format.is24Hour, format.locale)
}

// Textos del enlace secundario a Ajustes bajo la fecha del recordatorio (mejoras-recordatorios.md, paso 4b).
fun reminderMethodHintText(): UiText = UiText.of(R.string.reminder_method_hint)

fun reminderMethodActionText(): UiText = UiText.of(R.string.reminder_method_action)

fun reminderMethodLinkText(): UiText =
    UiText.of(R.string.reminder_method_link, reminderMethodHintText(), reminderMethodActionText())

fun reminderMethodDescription(): UiText = UiText.of(R.string.reminder_method_description)

private fun Instant.localDate(zone: ZoneId): LocalDate = toJavaInstant().atZone(zone).toLocalDate()
