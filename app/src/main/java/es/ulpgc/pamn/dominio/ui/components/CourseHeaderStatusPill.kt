package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.screens.course.CourseHeaderPill
import es.ulpgc.pamn.dominio.ui.screens.course.description
import es.ulpgc.pamn.dominio.ui.screens.course.label
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.text.asString

internal const val COURSE_HEADER_PILL_CHEVRON_TAG = "course_header_pill_chevron"

// Píldora clicable bajo la barra de progreso: el dibujo abraza el contenido (sin estirarse a todo el
// ancho con letra normal) dentro de una zona táctil de al menos 48 dp, como BackButton.
@Composable
fun CourseHeaderStatusPill(
    pill: CourseHeaderPill,
    dateFormat: ReminderDateFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(20.dp)
    val labelText = pill.label(dateFormat).asString()
    val accessibleText = pill.description(dateFormat).asString()
    val leadingIcon = when (pill) {
        CourseHeaderPill.Paused -> R.drawable.ic_pause
        CourseHeaderPill.Due, is CourseHeaderPill.Next -> R.drawable.ic_notifications
    }
    val iconTint = when (pill) {
        CourseHeaderPill.Due -> MaterialTheme.colorScheme.primary
        CourseHeaderPill.Paused, is CourseHeaderPill.Next -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val interactionSource = remember { MutableInteractionSource() }

    // El Box mantiene la zona táctil ≥ 48 dp y fusiona la semántica como un único botón con frase limpia
    // para TalkBack; el ripple se dibuja ajustado a la Surface visible compartiendo interactionSource.
    Box(
        modifier = modifier
            .widthIn(min = 48.dp)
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
        Surface(
            modifier = Modifier
                .clip(pillShape)
                .indication(interactionSource, ripple()),
            shape = pillShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(leadingIcon),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = iconTint,
                )
                // weight(1f, fill = false): con letra 1× abraza el texto; con letra 2× cede el ancho para
                // que el chevron nunca se monte ni se salga (hasta 2 líneas antes de elipsis).
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .testTag(COURSE_HEADER_PILL_CHEVRON_TAG),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
