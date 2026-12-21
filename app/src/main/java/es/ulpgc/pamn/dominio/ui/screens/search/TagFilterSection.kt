package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.search.TagSearch
import es.ulpgc.pamn.dominio.course.search.TagSearchStatus
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.ui.components.AddTagChip
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.components.RemovableFilterChip
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Sección «Etiquetas» de la hoja de filtros (mockups v2, D4 y D5): chips elegidos arriba, campo
// «#» con desplegable y debajo «Tus etiquetas» (o tarjeta vacía hacia Ajustes). Sin estado: recibe
// `FilterSheetState` y las preferidas en vivo, y avisa por `SearchActions`.
@Composable
fun TagFilterSection(
    state: FilterSheetState,
    preferredTags: List<String>,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    showPreferredTags: Boolean = true,
) {
    Column(modifier) {
        SectionTitle(title = TAGS_SECTION_TITLE.asString())
        if (state.draft.tags.isNotEmpty()) {
            SelectedTagsRow(state.draft.tags, actions.onToggleTag, Modifier.padding(bottom = 4.dp))
        }
        TagSearchField(value = state.tagSearch.text, onValueChange = actions.onTagTextChange)
        TagSuggestionList(
            status = state.tagSearch.status,
            visibleSuggestions = state.visibleSuggestions,
            noMatches = state.noMatches,
            onChoose = actions.onChooseSuggestion,
            onRetry = actions.onRetryTagSearch,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (showPreferredTags) {
            val offered = state.preferredToOffer(preferredTags)
            when {
                preferredTags.isEmpty() -> EmptyPreferredTagsCard(actions.onOpenPreferredTags, Modifier.padding(top = 12.dp))
                offered.isNotEmpty() -> PreferredTagsBlock(offered, actions.onChoosePreferred, Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun SelectedTagsRow(tags: List<String>, onRemove: (String) -> Unit, modifier: Modifier = Modifier) {
    // El espacio vertical es 0: cada chip ya reserva 48 dp de alto para el toque.
    FlowRow(modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(0.dp)) {
        tags.forEach { tag ->
            key(tag) {
                RemovableFilterChip(
                    label = tag,
                    removeDescription = removeFilterDescription(tag).asString(),
                    onRemove = { onRemove(tag) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun PreferredTagsBlock(tags: List<String>, onChoose: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(YOUR_TAGS_TITLE.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            tags.forEach { tag ->
                key(tag) { AddTagChip(tag, addTagDescription(tag).asString(), onAdd = { onChoose(tag) }) }
            }
        }
    }
}

@Composable
private fun EmptyPreferredTagsCard(onOpenPreferredTags: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = YOUR_TAGS_EMPTY_TEXT.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onOpenPreferredTags, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(CUSTOMIZE_TAGS_TEXT.asString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun TagFilterSectionPreview() {
    val options = listOf(TagOption("estructuras de datos", 1), TagOption("bases de datos", 1))
    val withSuggestions = FilterSheetState(
        draft = CourseQuery(tags = listOf("grafos")),
        tagSearch = TagSearch(text = "datos", status = TagSearchStatus.Loaded("datos", options)),
    )
    val empty = FilterSheetState(draft = CourseQuery.EMPTY)
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TagFilterSection(withSuggestions, listOf("algoritmos", "kotlin"), SearchActions())
                TagFilterSection(empty, emptyList(), SearchActions())
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun TagFilterSectionWithoutPreferredPreview() {
    val options = listOf(TagOption("estructuras de datos", 1), TagOption("bases de datos", 1))
    val withSuggestions = FilterSheetState(
        draft = CourseQuery(tags = listOf("grafos")),
        tagSearch = TagSearch(text = "datos", status = TagSearchStatus.Loaded("datos", options)),
    )
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            TagFilterSection(
                state = withSuggestions,
                preferredTags = listOf("algoritmos", "kotlin"),
                actions = SearchActions(),
                modifier = Modifier.padding(20.dp),
                showPreferredTags = false,
            )
        }
    }
}
