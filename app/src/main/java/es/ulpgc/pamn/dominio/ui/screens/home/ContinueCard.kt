package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.ui.components.CourseInitialTile
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.components.TileTone
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.deviceReminderDateFormat
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// «Continúa donde lo dejaste» (Figma «Inicio»): el título de la sección y la tarjeta del curso. Solo se
// pinta con un curso que tenga siguiente módulo (homeSummary ya lo elige así: continueWith).
@Composable
fun ContinueSection(
    course: HomeCourse,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    reminder: ContinueReminder? = null,
    dateFormat: ReminderDateFormat = deviceReminderDateFormat(),
) {
    HomeSection(stringResource(R.string.home_continue_title), modifier) {
        ContinueCard(course, onContinue, reminder = reminder, dateFormat = dateFormat)
    }
}

// La tarjeta: inicial grande, título y autor, «12 de 20 conceptos dominados» con su recordatorio a la derecha
// si está activo, la barra, «• Siguiente: …» y «Continuar ›». Toda la tarjeta se toca. Para TalkBack es un
// solo botón con la frase entera y la acción «Continuar» (la barra, la campana y la flecha son decorativas).
@Composable
fun ContinueCard(
    course: HomeCourse,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    reminder: ContinueReminder? = null,
    dateFormat: ReminderDateFormat = deviceReminderDateFormat(),
) {
    val title = course.course.title
    val author = course.course.publication?.author?.name
    val next = course.next?.title.orEmpty()
    val reminderLabel = continueReminderText(reminder, dateFormat)?.asString()
    val reminderSpoken = continueReminderDescription(reminder, dateFormat)
    // Fuera de semantics {}: ahí no se puede leer strings.xml.
    val description = continueDescription(title, author, course.masteredCount, course.total, next, reminderSpoken).asString()
    val continueLabel = stringResource(R.string.action_continue)
    Surface(
        onClick = onContinue,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = continueLabel) { onContinue(); true }
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CourseTitle(course, title, author)
            // FlowRow coloca el contador y el recordatorio en una sola fila con letra normal; con letra
            // grande o fechas largas, el recordatorio baja a la siguiente línea sin recortar el contador.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = masteredOfText(course.masteredCount, course.total).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (reminderLabel != null) Modifier.padding(end = 8.dp) else Modifier,
                )
                if (reminderLabel != null) {
                    ReminderLabel(reminderLabel)
                }
            }
            LinearProgressIndicator(
                progress = { if (course.total == 0) 0f else course.masteredCount.toFloat() / course.total },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                // outlineVariant (el borde de la tarjeta): en oscuro, surfaceVariant es el mismo color que la
                // tarjeta y la pista no se vería.
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            // La caja ocupa todo lo que deja «Continuar ›» (que así queda a la derecha); dentro, la etiqueta
            // mide lo que su texto y solo se corta si de verdad no cabe.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(end = 12.dp)) { NextModuleLabel(next) }
                ContinueLabel(continueLabel)
            }
        }
    }
}

// Campana decorativa + etiqueta corta del recordatorio («Toca hoy», «Hoy · 19:00»…).
@Composable
private fun ReminderLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_notifications),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CourseTitle(course: HomeCourse, title: String, author: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        CourseInitialTile(courseInitial(title), TileTone.of(course.course.id), size = 56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (author != null) {
                Text(author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// «• Siguiente: Grafos» en ámbar (el color de la frontera en el camino: lo que toca estudiar).
@Composable
private fun NextModuleLabel(moduleTitle: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
        Text(
            text = nextModuleText(moduleTitle).asString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// «Continuar ›»: parece un enlace, pero el toque lo recoge toda la tarjeta.
@Composable
private fun ContinueLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

@LightDarkPreviews
@Composable
private fun ContinueSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomePreviewData.summary.continueWith?.let {
                ContinueSection(it, onContinue = {}, modifier = Modifier.padding(16.dp))
            }
        }
    }
}
