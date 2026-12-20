package es.ulpgc.pamn.dominio.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.screens.course.CourseHeaderPill
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.ReminderDateFormat
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.deviceReminderDateFormat
import es.ulpgc.pamn.dominio.ui.theme.EstadoDominado
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant

// Cabecera del camino de un curso: atrás, botón de información «ⓘ», título, progreso y píldora
// clicable opcional de pausa o recordatorio. Va al principio del camino y se desplaza con él.
@Composable
fun CourseHeader(
    title: String,
    masteredCount: Int,
    total: Int,
    onBack: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
    pill: CourseHeaderPill? = null,
    dateFormat: ReminderDateFormat = deviceReminderDateFormat(),
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            // Edge-to-edge: deja sitio a la barra de estado (y a los lados, en horizontal).
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onClick = onBack)
            CircleIconButton(
                iconRes = R.drawable.ic_info,
                contentDescription = stringResource(R.string.course_info_description),
                onClick = onOpenDetail,
            )
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            stringResource(R.string.course_progress, masteredCount, total),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Misma información que el texto de encima: TalkBack ya la lee ahí.
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else masteredCount.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
            color = EstadoDominado,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            drawStopIndicator = {},
        )
        if (pill != null) {
            CourseHeaderStatusPill(
                pill = pill,
                dateFormat = dateFormat,
                onClick = onOpenDetail,
            )
        }
    }
}

private val previewNow = Instant.parse("2026-12-16T10:00:00Z")

@LightDarkPreviews
@Composable
private fun CourseHeaderNoPillPreview() {
    GradusTheme {
        CourseHeader(
            title = "Estructuras de datos",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseHeaderReminderTodayPreview() {
    GradusTheme {
        CourseHeader(
            title = "Estructuras de datos",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
            pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-16T19:00:00Z"), now = previewNow),
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseHeaderReminderFuturePreview() {
    GradusTheme {
        CourseHeader(
            title = "Estructuras de datos",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
            pill = CourseHeaderPill.Next(at = Instant.parse("2026-12-22T19:00:00Z"), now = previewNow),
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseHeaderReminderDuePreview() {
    GradusTheme {
        CourseHeader(
            title = "Estructuras de datos",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
            pill = CourseHeaderPill.Due,
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseHeaderPausedPreview() {
    GradusTheme {
        CourseHeader(
            title = "Estructuras de datos",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
            pill = CourseHeaderPill.Paused,
        )
    }
}

@Preview(name = "EN 2x · Claro", locale = "en", fontScale = 2f, widthDp = 360)
@Preview(name = "EN 2x · Oscuro", locale = "en", fontScale = 2f, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CourseHeaderLongEnglish2xPreview() {
    GradusTheme {
        CourseHeader(
            title = "Data Structures",
            masteredCount = 3,
            total = 10,
            onBack = {},
            onOpenDetail = {},
            pill = CourseHeaderPill.Next(at = Instant.parse("2026-09-30T19:00:00Z"), now = Instant.parse("2026-09-01T10:00:00Z")),
        )
    }
}
