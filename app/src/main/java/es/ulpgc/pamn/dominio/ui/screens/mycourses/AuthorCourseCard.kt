package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.publication.AuthorCourseItem
import es.ulpgc.pamn.dominio.course.publication.CourseDraft
import es.ulpgc.pamn.dominio.course.publication.DraftStatus
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Tarjeta de un curso creado por el usuario en «Mis cursos». Representa tanto cursos publicados
// como borradores (nuevos o de nueva versión) en una sola tarjeta, sin estado propio.
@Composable
fun AuthorCourseCard(
    item: AuthorCourseItem,
    actions: MyCoursesActions,
    modifier: Modifier = Modifier,
    metrics: AuthorCourseMetrics? = null,
) {
    val draft = item.draft
    val status = draft?.status
    val title = item.titleText().asString()
    val borderColor = if (status is DraftStatus.Rejected) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val hasActions = status !is DraftStatus.Pending
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = if (draft != null) 6.dp else 16.dp,
                bottom = if (hasActions) 8.dp else 16.dp,
            ),
        ) {
            AuthorCourseHeader(
                title = title,
                status = status,
                draft = draft,
                onRequestDiscard = actions.onRequestDiscard,
            )
            CourseMetricsLine(metrics)
            if (draft == null) Spacer(Modifier.height(6.dp))
            AuthorCourseBody(item = item, status = status)
            if (hasActions) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(4.dp))
                AuthorCourseActionsRow(item = item, status = status, actions = actions)
            }
        }
    }
}

@Composable
private fun AuthorCourseHeader(
    title: String,
    status: DraftStatus?,
    draft: CourseDraft?,
    onRequestDiscard: (CourseDraft) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        StatusBadge(status = status)
        if (draft != null) {
            IconButton(
                onClick = { onRequestDiscard(draft) },
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.my_courses_discard_description, title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: DraftStatus?) {
    val (container, content) = statusBadgeColors(status)
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = status.statusBadgeText().asString(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun statusBadgeColors(status: DraftStatus?): Pair<Color, Color> = when (status) {
    null -> GradusTheme.colors.publishedContainer to GradusTheme.colors.onPublishedContainer
    is DraftStatus.Accepted ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    is DraftStatus.Pending ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    is DraftStatus.Rejected ->
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
}

// Hueco reservado para futuras métricas de estudiantes/valoración: no dibuja nada cuando es null.
@Composable
private fun CourseMetricsLine(metrics: AuthorCourseMetrics?) {
    if (metrics == null) return
}
