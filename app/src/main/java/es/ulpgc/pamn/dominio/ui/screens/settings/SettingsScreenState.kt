package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.settings.AppLanguage

// Lo que enseña la pantalla de Ajustes (ajustes.md, tarea 5). A Ajustes solo se llega con la
// sesión iniciada, así que siempre hay nombre y correo.
// `darkMode`: cómo está ahora la app (lo elegido o, si no se ha tocado, el del sistema; decisión B).
data class SettingsScreenState(
    val name: String,
    val email: String,
    val darkMode: Boolean,
    // Fase 3: las etiquetas preferidas, en su orden.
    val preferredTags: List<String> = emptyList(),
    // Fase 3b: el idioma de la app y si se puede elegir (Android 13+; decisión V).
    val language: AppLanguage = AppLanguage.SYSTEM,
    val canChooseLanguage: Boolean = true,
    // Recordatorios (recordatorios.md, paso 5): el algoritmo de repaso y la hora preferida de los avisos.
    val reminderAlgorithm: ReminderAlgorithm = ReminderAlgorithm.DEFAULT,
    val reminderTime: ReminderTime = ReminderTime.DEFAULT,
)

// Lo que se puede hacer en Ajustes.
class SettingsActions(
    val onDarkModeChange: (Boolean) -> Unit,
    val onLogOut: () -> Unit,
    // Fase 2: abren «Editar perfil», «Cambiar contraseña» y el diálogo «Eliminar cuenta».
    val onEditProfile: () -> Unit = {},
    val onChangePassword: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    // Fase 3: abre «Etiquetas preferidas».
    val onEditTags: () -> Unit = {},
    // Fase 3b: abre la elección de idioma.
    val onChooseLanguage: () -> Unit = {},
    // Recordatorios: abren la elección de algoritmo y de hora.
    val onChooseReminderAlgorithm: () -> Unit = {},
    val onChooseReminderTime: () -> Unit = {},
)
