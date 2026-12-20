package es.ulpgc.pamn.dominio.ui.screens.mycourses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.BackButton
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Guía para crear cursos con IA (docs/tareas/mejoras-mis-cursos.md, D3).
// Pantalla desplazable sin estado de negocio; recibe `onBack` por state hoisting.
@Composable
fun ScreenCourseGuide(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = remember { courseGuideSteps() }
    val rules = remember { courseGuideRules() }
    val promptText = stringResource(
        R.string.course_guide_prompt,
        stringResource(R.string.course_guide_prompt_example),
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                CourseGuideHeader(onBack = onBack)
                Text(
                    text = stringResource(R.string.course_guide_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                CourseGuideSection(
                    heading = stringResource(R.string.course_guide_steps_heading),
                    items = steps,
                    numbered = true,
                )
                CourseGuidePromptCard(promptText = promptText)
                CourseGuideSection(
                    heading = stringResource(R.string.course_guide_rules_heading),
                    items = rules,
                    numbered = false,
                )
            }
        }
    }
}

// Reutiliza `BackButton` (zona táctil ≥ 48 dp) con título en `Row` para que un título largo
// pueda partirse en varias líneas sin solaparse con el botón y llevar `heading()`.
@Composable
private fun CourseGuideHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackButton(onClick = onBack)
        Text(
            text = stringResource(R.string.course_guide_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

@LightDarkPreviews
@Composable
private fun ScreenCourseGuidePreview() {
    GradusTheme {
        ScreenCourseGuide(onBack = {})
    }
}
