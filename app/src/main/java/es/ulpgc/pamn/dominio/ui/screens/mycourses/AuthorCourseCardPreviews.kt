package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.CourseSummary
import es.ulpgc.pamn.dominio.course.publication.AuthorCourseItem
import es.ulpgc.pamn.dominio.course.publication.CourseDraft
import es.ulpgc.pamn.dominio.course.publication.CourseIssue
import es.ulpgc.pamn.dominio.course.publication.CourseReport
import es.ulpgc.pamn.dominio.course.publication.DraftRejection
import es.ulpgc.pamn.dominio.course.publication.DraftStatus
import es.ulpgc.pamn.dominio.course.publication.PendingAction
import es.ulpgc.pamn.dominio.course.publication.PendingNotice
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import kotlin.time.Instant

private val previewInstant = Instant.parse("2026-11-27T18:00:00Z")
private val previewAuthor = Author(id = "user-1", name = "Ana Ruiz")

private fun previewSummary(
    id: String,
    title: String,
    moduleCount: Int,
    version: Int = 1,
    rating: CourseRating = CourseRating.NONE,
) = CourseSummary(
    id = id,
    version = version,
    author = previewAuthor,
    publishedAt = "2026-11-20T10:00:00Z",
    title = title,
    description = "",
    language = "es",
    tags = emptyList(),
    moduleCount = moduleCount,
    rating = rating,
)

private fun previewDraft(
    id: String,
    title: String,
    moduleCount: Int?,
    status: DraftStatus,
    targetCourseId: String? = null,
) = CourseDraft(
    id = id,
    userId = previewAuthor.id,
    targetCourseId = targetCourseId,
    filePath = "$id.json",
    title = title,
    moduleCount = moduleCount,
    status = status,
    updatedAt = previewInstant,
)

private val previewWarningsReport = CourseReport(
    warnings = listOf(
        CourseIssue(
            code = "REMOVED_IDS",
            path = "/modules",
            message = "Se han eliminado módulos respecto a la versión anterior.",
        ),
        CourseIssue(
            code = "SHORT_DESCRIPTION",
            path = "/description",
            message = "La descripción es muy breve.",
        ),
    ),
)

@LightDarkPreviews
@Composable
private fun AuthorCourseCardPrimaryStatesPreview() {
    val items = listOf(
        AuthorCourseItem(
            published = previewSummary(
                id = "c-1",
                title = "Kotlin para Android",
                moduleCount = 18,
                rating = CourseRating(average = 4.6, count = 12),
            ),
        ),
        AuthorCourseItem(
            draft = previewDraft(
                id = "d-1",
                title = "Sistemas operativos",
                moduleCount = 9,
                status = DraftStatus.Accepted(previewWarningsReport),
            ),
        ),
        AuthorCourseItem(
            draft = previewDraft(
                id = "d-2",
                title = "Redes de computadores",
                moduleCount = 12,
                status = DraftStatus.Pending(PendingAction.VALIDATING),
            ),
        ),
        AuthorCourseItem(
            draft = previewDraft(
                id = "d-3",
                title = "Bases de datos",
                moduleCount = 11,
                status = DraftStatus.Rejected(
                    DraftRejection.ValidationReport(
                        CourseReport(
                            errors = listOf(
                                CourseIssue(
                                    code = "MISSING_FIELD",
                                    path = "/modules/0/title",
                                    message = "Falta el título del módulo.",
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEach { AuthorCourseCard(item = it, actions = MyCoursesActions()) }
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun AuthorCourseCardVariantsPreview() {
    val items = listOf(
        AuthorCourseItem(
            draft = previewDraft(
                id = "d-4",
                title = "Algoritmos y grafos",
                moduleCount = 14,
                status = DraftStatus.Accepted(),
            ),
        ),
        AuthorCourseItem(
            published = previewSummary(
                id = "c-2",
                title = "Programación funcional",
                moduleCount = 10,
                version = 2,
                rating = CourseRating(average = 4.3, count = 8),
            ),
            draft = previewDraft(
                id = "d-5",
                title = "Programación funcional",
                moduleCount = 12,
                status = DraftStatus.Accepted(),
                targetCourseId = "c-2",
            ),
        ),
        AuthorCourseItem(
            draft = previewDraft(
                id = "d-6",
                title = "Compiladores",
                moduleCount = 8,
                status = DraftStatus.Pending(
                    action = PendingAction.PUBLISHING,
                    notice = PendingNotice.NETWORK,
                ),
            ),
        ),
        AuthorCourseItem(
            published = previewSummary(
                id = "c-3",
                title = "Estructuras de datos",
                moduleCount = 20,
                version = 3,
            ),
            draft = previewDraft(
                id = "d-7",
                title = "Estructuras de datos",
                moduleCount = 20,
                status = DraftStatus.Rejected(DraftRejection.IdenticalToLatest),
                targetCourseId = "c-3",
            ),
        ),
    )
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEach { AuthorCourseCard(item = it, actions = MyCoursesActions()) }
            }
        }
    }
}

// Casos de valoración en tarjeta: varias valoraciones, 1 valoración, sin valoraciones y
// curso publicado con borrador de nueva versión encima.
@LightDarkPreviews
@Composable
private fun AuthorCourseCardRatingsPreview() {
    val items = listOf(
        AuthorCourseItem(
            published = previewSummary(
                id = "c-rated",
                title = "Kotlin para Android",
                moduleCount = 18,
                rating = CourseRating(average = 4.6, count = 12),
            ),
        ),
        AuthorCourseItem(
            published = previewSummary(
                id = "c-one",
                title = "Arquitectura limpia",
                moduleCount = 9,
                rating = CourseRating(average = 5.0, count = 1),
            ),
        ),
        AuthorCourseItem(
            published = previewSummary(
                id = "c-none",
                title = "Seguridad móvil",
                moduleCount = 6,
                rating = CourseRating.NONE,
            ),
        ),
        AuthorCourseItem(
            published = previewSummary(
                id = "c-v2",
                title = "Programación funcional",
                moduleCount = 10,
                version = 2,
                rating = CourseRating(average = 4.3, count = 8),
            ),
            draft = previewDraft(
                id = "d-v2",
                title = "Programación funcional",
                moduleCount = 12,
                status = DraftStatus.Accepted(),
                targetCourseId = "c-v2",
            ),
        ),
    )
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEach { AuthorCourseCard(item = it, actions = MyCoursesActions()) }
            }
        }
    }
}
