package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
    val status = state.status(paused)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            SettingsSwitchRow(
                icon = R.drawable.ic_notifications,
                label = stringResource(R.string.reminder_course_label),
                checked = state.enabled,
                onCheckedChange = actions.onToggle,
            )
            // Sangría de 56 dp (16 + icono de 24 + 16): el texto queda alineado con la etiqueta.
            Column(
                modifier = Modifier.padding(start = 56.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = status.text(state.now, format).asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (status.showsSettingsLink) {
                    ReviewMethodSettingsLink(onClick = actions.onOpenSettingsTab)
                }
                state.notice(paused)?.let { PermissionNotice(it, actions) }
            }
        }
    }
}

// Línea secundaria clicable bajo la fecha: explica de dónde sale el cálculo y lleva a Ajustes.
// Patrón de CourseHeaderStatusPill: Box ≥ 48 dp con rol de botón y frase limpia para TalkBack,
// sin clearAndSetSemantics; el ripple se recorta al texto compartiendo interactionSource.
@Composable
private fun ReviewMethodSettingsLink(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val linkShape = RoundedCornerShape(8.dp)
    val actionText = reminderMethodActionText().asString()
    val fullText = reminderMethodLinkText().asString()
    val accessibleText = reminderMethodDescription().asString()
    val primaryColor = MaterialTheme.colorScheme.primary
    val styledText = buildAnnotatedString {
        append(fullText)
        val actionStart = fullText.indexOf(actionText)
        if (actionStart >= 0) {
            addStyle(
                style = SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium),
                start = actionStart,
                end = actionStart + actionText.length,
            )
        }
    }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = accessibleText
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .clip(linkShape)
                .indication(interactionSource, ripple())
                .padding(vertical = 4.dp),
        ) {
            Text(
                text = styledText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    Column(modifier = Modifier.padding(top = 4.dp)) {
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
