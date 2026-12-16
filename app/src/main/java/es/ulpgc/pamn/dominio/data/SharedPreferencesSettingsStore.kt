package es.ulpgc.pamn.dominio.data

import android.content.SharedPreferences
import androidx.core.content.edit
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.settings.AppSettings
import es.ulpgc.pamn.dominio.settings.PreferredTags
import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

// Adaptador del puerto SettingsStore (ajustes.md, decisión D): guarda las preferencias en el
// móvil con SharedPreferences, que viene con Android. Lee el fichero una vez al crearse; después,
// cada cambio se escribe en el fichero y se avisa por el StateFlow (la app cambia el tema al momento).
class SharedPreferencesSettingsStore(private val prefs: SharedPreferences) : SettingsStore {

    private val state = MutableStateFlow(read())

    override val settings: StateFlow<AppSettings> = state

    override suspend fun setDarkMode(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply()
        state.update { it.copy(darkMode = dark) }
    }

    // Fase 3: una etiqueta por línea. No se usa putStringSet porque un Set no guarda el orden, y las
    // etiquetas se ven en el orden en que se añadieron. Una etiqueta nunca lleva un salto de línea:
    // PreferredTags las normaliza con searchKey(), que convierte cualquier espacio en « ».
    override suspend fun setPreferredTags(tags: PreferredTags) {
        prefs.edit().putString(KEY_PREFERRED_TAGS, tags.values.joinToString(SEPARATOR)).apply()
        state.update { it.copy(preferredTags = tags) }
    }

    override suspend fun setReminderAlgorithm(algorithm: ReminderAlgorithm) {
        prefs.edit { putString(KEY_REMINDER_ALGORITHM, algorithm.name) }
        state.update { it.copy(reminderAlgorithm = algorithm) }
    }

    override suspend fun setReminderTime(time: ReminderTime) {
        prefs.edit {
            putInt(KEY_REMINDER_HOUR, time.hour)
            putInt(KEY_REMINDER_MINUTE, time.minute)
        }
        state.update { it.copy(reminderTime = time) }
    }

    // Sin la clave = nunca se ha tocado el interruptor = null (sigue al sistema, decisión B).
    // Las etiquetas vuelven a pasar por las reglas al leerlas (PreferredTags.of): nunca entra basura.
    private fun read(): AppSettings = AppSettings(
        darkMode = if (prefs.contains(KEY_DARK_MODE)) prefs.getBoolean(KEY_DARK_MODE, false) else null,
        preferredTags = PreferredTags.of(prefs.getString(KEY_PREFERRED_TAGS, "").orEmpty().split(SEPARATOR)),
        reminderAlgorithm = readReminderAlgorithm(),
        reminderTime = readReminderTime(),
    )

    private fun readReminderAlgorithm(): ReminderAlgorithm {
        val saved = prefs.getString(KEY_REMINDER_ALGORITHM, null) ?: return ReminderAlgorithm.DEFAULT
        return ReminderAlgorithm.entries.firstOrNull { it.name == saved } ?: ReminderAlgorithm.DEFAULT
    }

    // Las dos claves van juntas: si falta alguna o ReminderTime rechaza los valores, vuelve al defecto.
    private fun readReminderTime(): ReminderTime {
        if (!prefs.contains(KEY_REMINDER_HOUR) || !prefs.contains(KEY_REMINDER_MINUTE)) {
            return ReminderTime.DEFAULT
        }
        return try {
            ReminderTime(prefs.getInt(KEY_REMINDER_HOUR, -1), prefs.getInt(KEY_REMINDER_MINUTE, -1))
        } catch (_: IllegalArgumentException) {
            ReminderTime.DEFAULT
        }
    }

    private companion object {
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_PREFERRED_TAGS = "preferred_tags"
        const val KEY_REMINDER_ALGORITHM = "reminder_algorithm"
        const val KEY_REMINDER_HOUR = "reminder_hour"
        const val KEY_REMINDER_MINUTE = "reminder_minute"
        const val SEPARATOR = "\n"
    }
}
