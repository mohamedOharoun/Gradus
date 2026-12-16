// Estadísticas de cabecera para un curso en el que el estudiante aún no está inscrito.
package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.moduleCountText
import es.ulpgc.pamn.dominio.ui.text.asString

// Estadísticas para el estudiante no inscrito: número de módulos y, si hay fecha, publicación.
@Composable
internal fun UnenrolledStats(
    state: CourseDetailState.Ready,
    modifier: Modifier = Modifier,
) {
    val course = state.course
    val shortDate = course.publishedShortDate()
    val spokenModules = moduleCountText(state.totalModules).asString()
    val spokenPublished = course.spokenPublishedText()?.asString()

    Column(modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatColumn(
                value = "${state.totalModules}",
                label = modulesStatLabel(state.totalModules).asString(),
                spokenDescription = spokenModules,
                modifier = Modifier.weight(1f),
            )
            if (shortDate != null) {
                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                StatColumn(
                    value = shortDate.asString(),
                    label = stringResource(R.string.detail_stat_published),
                    spokenDescription = spokenPublished ?: shortDate.asString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    spokenDescription: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spokenDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
