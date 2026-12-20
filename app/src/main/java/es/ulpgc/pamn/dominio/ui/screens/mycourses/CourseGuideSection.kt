package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.UiText
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Sección reutilizable de la guía (pasos numerados o lista de reglas con viñeta).
// El título se marca con `heading()` para navegación rápida en TalkBack, y cada fila agrupa
// su marcador y su texto con `mergeDescendants = true` para que se lean como una sola unidad.
@Composable
fun CourseGuideSection(
    heading: String,
    items: List<UiText>,
    numbered: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEachIndexed { index, item ->
                    CourseGuideItemRow(
                        text = item.asString(),
                        badge = if (numbered) {
                            stringResource(R.string.course_guide_step_badge, index + 1)
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseGuideItemRow(
    text: String,
    badge: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(min = 24.dp),
            )
        } else {
            // Viñeta visual sin texto para que TalkBack lea solo el contenido de la regla.
            val bulletColor = MaterialTheme.colorScheme.primary
            Canvas(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(6.dp),
            ) {
                drawCircle(color = bulletColor)
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@LightDarkPreviews
@Composable
private fun CourseGuideSectionPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                CourseGuideSection(
                    heading = stringResource(R.string.course_guide_steps_heading),
                    items = courseGuideSteps(),
                    numbered = true,
                )
                CourseGuideSection(
                    heading = stringResource(R.string.course_guide_rules_heading),
                    items = courseGuideRules().take(3),
                    numbered = false,
                )
            }
        }
    }
}
