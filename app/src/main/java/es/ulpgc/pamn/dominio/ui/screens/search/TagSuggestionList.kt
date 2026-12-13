package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.TagSearchStatus
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Desplegable del campo «#» (mockups v2, D4): solo se dibuja si hay algo que enseñar (cargando,
// sugerencias, sin coincidencias o error). Los mensajes usan el fragmento del estado (Loaded/Failed),
// nunca el texto actual del campo, porque el usuario puede haber seguido escribiendo.
@Composable
fun TagSuggestionList(
    status: TagSearchStatus,
    visibleSuggestions: List<TagOption>,
    noMatches: Boolean,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (status is TagSearchStatus.Idle) return
    if (status is TagSearchStatus.Loaded && !noMatches && visibleSuggestions.isEmpty()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        when (status) {
            TagSearchStatus.Idle -> Unit
            is TagSearchStatus.Loading -> LoadingSuggestionsRow()
            is TagSearchStatus.Loaded -> if (noMatches) {
                NoMatchesRow(fragment = status.fragment)
            } else {
                Column {
                    visibleSuggestions.forEachIndexed { index, option ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        key(option.name) { SuggestionRow(option = option, onClick = { onChoose(option.name) }) }
                    }
                }
            }
            is TagSearchStatus.Failed -> FailedSuggestionsRow(onRetry = onRetry)
        }
    }
}

@Composable
private fun SuggestionRow(option: TagOption, onClick: () -> Unit) {
    val countText = tagCourseCountText(option.courseCount).asString()
    val description = addTagSuggestionDescription(option.name, option.courseCount).asString()
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics {
            role = Role.Button
            contentDescription = description
        },
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics {}
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
            // Sin recorte: las etiquetas de hasta 32 caracteres pueden ocupar dos líneas.
            Text(option.name, Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(countText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LoadingSuggestionsRow() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Decorativo: evita que TalkBack mezcle ProgressBarRangeInfo con «Buscando etiquetas…».
        CircularProgressIndicator(modifier = Modifier.size(18.dp).clearAndSetSemantics {}, strokeWidth = 2.dp)
        Text(TAGS_LOADING_TEXT.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NoMatchesRow(fragment: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(noTagMatchesText(fragment).asString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FailedSuggestionsRow(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
        Text(
            text = TAGS_FAILED_TEXT.asString(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(RETRY_TAGS_TEXT.asString(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@LightDarkPreviews
@Composable
private fun TagSuggestionListPreview() {
    val options = listOf(TagOption("estructuras de datos", 1), TagOption("bases de datos", 3))
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TagSuggestionList(TagSearchStatus.Loaded("datos", options), options, noMatches = false, {}, {})
                TagSuggestionList(TagSearchStatus.Loading("dat"), emptyList(), noMatches = false, {}, {})
                TagSuggestionList(TagSearchStatus.Loaded("rust", emptyList()), emptyList(), noMatches = true, {}, {})
                TagSuggestionList(TagSearchStatus.Failed("dat"), emptyList(), noMatches = false, {}, {})
            }
        }
    }
}
