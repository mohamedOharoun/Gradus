package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.SettingsSwitchRow
import es.ulpgc.pamn.dominio.ui.text.asString
import java.time.ZoneId

// La tarjeta «Recordarme este curso» de la ficha (recordatorios.md, paso 6c). Sin estado: pinta
// CourseReminderState y avisa con las acciones. `paused` viene de la ficha (CourseDetailState.Ready).
// `format` sale del móvil y de la app; se pasa por parámetro para fijarlo en tests y previews.
// Las previews están en CourseReminderCardPreviews.kt.
@Composable
fun CourseReminderCard(
    state: CourseReminderState,
    paused: Boolean,
    actions: CourseReminderActions,
    modifier: Modifier = Modifier,
    format: ReminderDateFormat = deviceReminderDateFormat(),
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            SettingsSwitchRow(
                icon = R.drawable.ic_schedule,
                label = stringResource(R.string.reminder_course_label),
                checked = state.enabled,
                onCheckedChange = actions.onToggle,
            )
            // Sangría de 56 dp (16 + icono de 24 + 16): el texto queda alineado con la etiqueta.
            Column(
                modifier = Modifier.padding(start = 56.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.status(paused).text(state.now, format).asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.notice(paused)?.let { PermissionNotice(it, actions) }
            }
        }
    }
}

// La explicación y su botón: volver a pedir el permiso o abrir los ajustes del móvil.
@Composable
private fun PermissionNotice(notice: ReminderNotice, actions: CourseReminderActions) {
    val (message, button, onClick) = when (notice) {
        ReminderNotice.ASK ->
            Triple(R.string.reminder_permission_ask, R.string.reminder_allow_notifications, actions.onAllowNotifications)
        ReminderNotice.SETTINGS ->
            Triple(R.string.reminder_permission_settings, R.string.reminder_open_settings, actions.onOpenSettings)
    }
    Column {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        // offset: compensa los 12 dp de relleno interno del botón para que su texto quede alineado con el párrafo.
        TextButton(onClick = onClick, modifier = Modifier.offset(x = (-12).dp).heightIn(min = 48.dp)) {
            Text(stringResource(button))
        }
    }
}

// El formato del móvil y de la app: zona del sistema, reloj de 12 o 24 h del móvil e idioma de la app.
// LocalConfiguration hace que se vuelva a leer si cambia el idioma.
@Composable
internal fun deviceReminderDateFormat(): ReminderDateFormat = ReminderDateFormat(
    zone = ZoneId.systemDefault(),
    is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    locale = LocalConfiguration.current.locales[0],
    sameYearPattern = stringResource(R.string.home_date_pattern),
    otherYearPattern = stringResource(R.string.reminder_date_year_pattern),
)
