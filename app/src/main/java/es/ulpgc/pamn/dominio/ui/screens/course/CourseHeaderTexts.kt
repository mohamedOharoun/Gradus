package es.ulpgc.pamn.dominio.ui.screens.course

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.reminderDayText
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.reminderTimeText
import es.ulpgc.pamn.dominio.ui.text.UiText

// Textos visibles y descripciones de TalkBack para la píldora de la cabecera del curso
// (docs/tareas/mejoras-recordatorios.md, paso 3). Funciones puras: se prueban en JVM sin Android.

fun CourseHeaderPill.label(format: ReminderDateFormat): UiText = when (this) {
    CourseHeaderPill.Paused -> UiText.of(R.string.course_paused)
    CourseHeaderPill.Due -> UiText.of(R.string.course_header_reminder_due)
    is CourseHeaderPill.Next -> UiText.of(
        R.string.course_header_reminder_next,
        reminderDayText(at, now, format, capitalized = false),
        reminderTimeText(at, format),
    )
}

// Frase entera para TalkBack, sin símbolos («·», «›», «:»), indicando que abre la ficha del curso.
fun CourseHeaderPill.description(format: ReminderDateFormat): UiText = when (this) {
    CourseHeaderPill.Paused -> UiText.of(R.string.course_header_pill_paused_description)
    CourseHeaderPill.Due -> UiText.of(R.string.course_header_pill_due_description)
    is CourseHeaderPill.Next -> UiText.of(
        R.string.course_header_pill_next_description,
        reminderDayText(at, now, format, capitalized = false),
        reminderTimeText(at, format),
    )
}
