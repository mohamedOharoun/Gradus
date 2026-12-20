package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.publication.AuthorCourseItem
import es.ulpgc.pamn.dominio.course.publication.DraftRejection
import es.ulpgc.pamn.dominio.course.publication.DraftStatus

@Composable
internal fun AuthorCourseActionsRow(
    item: AuthorCourseItem,
    status: DraftStatus?,
    actions: MyCoursesActions,
    modifier: Modifier = Modifier,
) {
    val draft = item.draft
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = { actions.onUploadNewVersion(item) },
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_upload),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.my_courses_upload_new_version),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        item.published?.let { published ->
            TextButton(
                onClick = { actions.onOpenOpinions(published.id) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.my_courses_see_opinions),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        if (status is DraftStatus.Accepted && draft != null) {
            if (status.report.hasWarnings) {
                TextButton(
                    onClick = { actions.onOpenReport(item) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.my_courses_see_warnings,
                            status.report.warnings.size,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
            Button(
                onClick = { actions.onPublish(draft.id) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.my_courses_publish),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        if (status is DraftStatus.Rejected && status.reason is DraftRejection.ValidationReport) {
            OutlinedButton(
                onClick = { actions.onOpenReport(item) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.my_courses_see_reasons),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}
