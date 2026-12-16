package es.ulpgc.pamn.dominio.ui.screens.settings

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.components.SettingsDivider
import es.ulpgc.pamn.dominio.ui.components.SettingsRow
import es.ulpgc.pamn.dominio.ui.components.SettingsSection
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.util.Locale

// «Recordatorios» en Ajustes: el algoritmo de repaso y la hora preferida. Cada fila abre su diálogo.
// `is24Hour` y `locale` salen del móvil y de la app (la app puede tener su propio idioma); se pasan
// por parámetro para poder forzarlos en tests y previews.
@Composable
internal fun RemindersSection(
    state: SettingsScreenState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
    locale: Locale = LocalConfiguration.current.locales[0],
) {
    SettingsSection(title = stringResource(R.string.settings_section_reminders), modifier = modifier) {
        SettingsRow(
            icon = R.drawable.ic_repeat,
            label = stringResource(R.string.reminder_algorithm_label),
            value = state.reminderAlgorithm.title().asString(),
            onClick = actions.onChooseReminderAlgorithm,
        )
        SettingsDivider()
        SettingsRow(
            icon = R.drawable.ic_schedule,
            label = stringResource(R.string.reminder_time_label),
            value = formatReminderTime(state.reminderTime, is24Hour, locale),
            onClick = actions.onChooseReminderTime,
        )
    }
}

@LightDarkPreviews
@Composable
private fun RemindersSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            RemindersSection(
                state = SettingsScreenState("Ana Ruiz", "ana@ejemplo.com", darkMode = false, reminderAlgorithm = ReminderAlgorithm.FSRS, reminderTime = ReminderTime(7, 30)),
                actions = SettingsActions(onDarkModeChange = {}, onLogOut = {}),
                is24Hour = true,
                locale = Locale.forLanguageTag("es-ES"),
            )
        }
    }
}
