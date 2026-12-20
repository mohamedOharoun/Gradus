package es.ulpgc.pamn.dominio.settings

// Las preferencias del móvil que se cambian en Ajustes (docs/tareas/ajustes.md): el modo oscuro
// y las etiquetas preferidas. El idioma lo guarda Android (LocaleManager) y las preferencias de
// recordatorios (algoritmo y hora) viven por cuenta en ReminderSettingsStore.
// `darkMode`: null = el del sistema (decisión B: mientras no se toque el interruptor).
data class AppSettings(
    val darkMode: Boolean? = null,
    val preferredTags: PreferredTags = PreferredTags(),
) {
    fun isDark(systemDark: Boolean): Boolean = darkMode ?: systemDark
}
