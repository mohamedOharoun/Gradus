package es.ulpgc.pamn.dominio.ui.navigation

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.screens.settings.ReminderAlgorithmDialog
import es.ulpgc.pamn.dominio.ui.screens.settings.ReminderPicker
import es.ulpgc.pamn.dominio.ui.screens.settings.ReminderTimeDialog

// El diálogo de recordatorios que toque encima de Ajustes (o ninguno). Sale de SettingsRoute para que ese
// fichero no crezca: aquí solo se elige cuál enseñar.
@Composable
internal fun RemindersDialogs(
    picker: ReminderPicker?,
    algorithm: ReminderAlgorithm,
    time: ReminderTime,
    onAlgorithmChosen: (ReminderAlgorithm) -> Unit,
    onTimeChosen: (ReminderTime) -> Unit,
    onDismiss: () -> Unit,
) {
    when (picker) {
        null -> Unit
        ReminderPicker.ALGORITHM -> ReminderAlgorithmDialog(selected = algorithm, onChoose = onAlgorithmChosen, onDismiss = onDismiss)
        ReminderPicker.TIME -> ReminderTimeDialog(
            initial = time,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
            onSave = onTimeChosen,
            onDismiss = onDismiss,
        )
    }
}
