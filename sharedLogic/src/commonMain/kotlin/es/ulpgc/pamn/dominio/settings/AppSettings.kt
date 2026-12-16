package es.ulpgc.pamn.dominio.settings

import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime

// Las preferencias de la app que se cambian en Ajustes (docs/tareas/ajustes.md y
// docs/tareas/recordatorios.md): el modo oscuro, las etiquetas preferidas y las opciones de
// recordatorios (algoritmo y hora). El idioma no va aquí: lo guarda Android (LocaleManager).
// `darkMode`: null = el del sistema (decisión B: mientras no se toque el interruptor).
data class AppSettings(
    val darkMode: Boolean? = null,
    val preferredTags: PreferredTags = PreferredTags(),
    val reminderAlgorithm: ReminderAlgorithm = ReminderAlgorithm.DEFAULT,
    val reminderTime: ReminderTime = ReminderTime.DEFAULT,
) {
    fun isDark(systemDark: Boolean): Boolean = darkMode ?: systemDark
}
