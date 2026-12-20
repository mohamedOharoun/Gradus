package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.time.ZoneId
import java.util.Locale
import kotlin.time.Instant

// Previews de CourseReminderCard, una por estado. Fecha, zona y formato fijos: no dependen del ordenador.

private val now = Instant.parse("2026-12-15T10:00:00Z")
private val tomorrow = Instant.parse("2026-12-16T18:00:00Z")
private val format = ReminderDateFormat(
    zone = ZoneId.of("Europe/Madrid"),
    is24Hour = true,
    locale = Locale.forLanguageTag("es-ES"),
    sameYearPattern = "EEEE, d 'de' MMMM",
    otherYearPattern = "d 'de' MMMM 'de' yyyy",
)
private val englishFormat = ReminderDateFormat(
    zone = ZoneId.of("Europe/Madrid"),
    is24Hour = false,
    locale = Locale.forLanguageTag("en-US"),
    sameYearPattern = "EEEE, MMMM d",
    otherYearPattern = "MMMM d, yyyy",
)

@Composable
private fun CardPreview(
    state: CourseReminderState,
    paused: Boolean = false,
    cardFormat: ReminderDateFormat = format,
) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CourseReminderCard(
                state = state,
                paused = paused,
                actions = CourseReminderActions.Empty,
                format = cardFormat,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun OffPreview() = CardPreview(CourseReminderState(enabled = false, nextDueAt = null, now = now))

@LightDarkPreviews
@Composable
private fun NextPreview() = CardPreview(CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now))

@LightDarkPreviews
@Composable
private fun DuePreview() =
    CardPreview(CourseReminderState(enabled = true, nextDueAt = Instant.parse("2026-12-14T18:00:00Z"), now = now))

@LightDarkPreviews
@Composable
private fun MutedPreview() =
    CardPreview(CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now), paused = true)

@LightDarkPreviews
@Composable
private fun AskPermissionPreview() = CardPreview(
    CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now, notifications = NotificationAccess.REQUESTABLE),
)

@LightDarkPreviews
@Composable
private fun OpenSettingsPreview() = CardPreview(
    CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now, notifications = NotificationAccess.SETTINGS_ONLY),
)

@Preview(name = "Next EN 2x", locale = "en", fontScale = 2f)
@Composable
private fun NextEnglishLargeFontPreview() = CardPreview(
    state = CourseReminderState(enabled = true, nextDueAt = tomorrow, now = now),
    cardFormat = englishFormat,
)
