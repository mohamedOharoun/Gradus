package es.ulpgc.pamn.dominio.ui.screens.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.deviceReminderDateFormat
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

// Las previews de Inicio con recordatorios y cursos pausados. Aparte de ScreenHome.kt y ContinueCard.kt para
// que esos ficheros no crezcan.
private val previewDay = LocalDate.of(2026, 10, 28)
private val previewNow = Instant.parse("2026-10-28T10:00:00Z")
private val previewMadrid = ZoneId.of("Europe/Madrid")

// Recordatorios, Continúa y Cursos pausados a la vez (con pocos cursos, para que quepa en el recorte).
@LightDarkPreviews
@Composable
private fun ScreenHomeWithRemindersAndPausedPreview() {
    GradusTheme {
        ScreenHome(
            state = HomeScreenState.Ready(
                HomeUiState(
                    name = "Nombre",
                    initials = "NM",
                    summary = HomePreviewData.previewSummary,
                    dueCourses = HomePreviewData.previewDueCourses,
                    continueReminder = ContinueReminder(CourseReminderStatus.Due, previewNow),
                ),
            ),
            today = previewDay,
            actions = HomeActions(),
        )
    }
}

// Todos los cursos pausados: ni «Continúa» ni «Tus cursos», pero tampoco el aviso de «sin cursos».
@LightDarkPreviews
@Composable
private fun ScreenHomeOnlyPausedPreview() {
    GradusTheme {
        ScreenHome(
            state = HomeScreenState.Ready(HomeUiState("Nombre", "NM", HomePreviewData.allPausedSummary)),
            today = previewDay,
            actions = HomeActions(),
        )
    }
}

@Composable
private fun ContinueReminderPreview(reminder: ContinueReminder, is24Hour: Boolean = true) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomePreviewData.summary.continueWith?.let { course ->
                ContinueSection(
                    course = course,
                    onContinue = {},
                    modifier = Modifier.padding(16.dp),
                    reminder = reminder,
                    dateFormat = deviceReminderDateFormat().copy(zone = previewMadrid, is24Hour = is24Hour),
                )
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun ContinueSectionWithReminderTodayPreview() {
    // 18:00 UTC en octubre (horario de invierno en Madrid, UTC+1) = 19:00.
    ContinueReminderPreview(ContinueReminder(CourseReminderStatus.Next(Instant.parse("2026-10-28T18:00:00Z")), previewNow))
}

@LightDarkPreviews
@Composable
private fun ContinueSectionWithFutureReminderPreview() {
    ContinueReminderPreview(ContinueReminder(CourseReminderStatus.Next(Instant.parse("2026-10-29T18:00:00Z")), previewNow))
}

@LightDarkPreviews
@Composable
private fun ContinueSectionWithDueReminderPreview() {
    ContinueReminderPreview(ContinueReminder(CourseReminderStatus.Due, previewNow))
}

@Preview(name = "Claro (EN · 2x)", showBackground = true, locale = "en", fontScale = 2f)
@Preview(name = "Oscuro (EN · 2x)", showBackground = true, locale = "en", fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ContinueSectionWithLongReminderLargeFontPreview() {
    ContinueReminderPreview(
        reminder = ContinueReminder(CourseReminderStatus.Next(Instant.parse("2027-09-28T18:00:00Z")), previewNow),
        is24Hour = false,
    )
}
