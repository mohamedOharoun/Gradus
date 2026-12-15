package es.ulpgc.pamn.dominio.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Elegir la hora preferida de los avisos. Reloj (TimePicker) o teclado (TimeInput), con un botón ENCIMA para
// cambiar de uno a otro: en pantallas bajas, con letra grande y con TalkBack el reloj es difícil.
// Los dos comparten el mismo `TimePickerState`, así que cambiar de modo conserva la hora. La hora a medio
// elegir y el modo sobreviven al giro (rememberTimePickerState y rememberSaveable). El estado solo guarda
// horas 0..23 y minutos 0..59, de modo que ReminderTime (que lo valida) nunca recibe una hora mala.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimeDialog(
    initial: ReminderTime,
    is24Hour: Boolean,
    onSave: (ReminderTime) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = is24Hour)
    var typing by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.reminder_time_label)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // El texto del botón ya dice lo que hará: no necesita contentDescription.
                TextButton(onClick = { typing = !typing }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (typing) R.string.reminder_mode_clock else R.string.reminder_mode_type))
                }
                if (typing) TimeInput(state) else TimePicker(state, layoutType = TimePickerLayoutType.Vertical)
                Text(
                    stringResource(R.string.reminder_time_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(ReminderTime(state.hour, state.minute)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@LightDarkPreviews
@Composable
private fun ReminderTimeDialogPreview() {
    GradusTheme {
        Surface { ReminderTimeDialog(initial = ReminderTime(19, 0), is24Hour = true, onSave = {}, onDismiss = {}) }
    }
}
