package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.components.BackButton
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.label
import es.ulpgc.pamn.dominio.ui.text.asString

// Lo que queda fijo arriba al hacer scroll (stickyHeader de la ficha): las pestañas y, cuando la cabecera
// ya se ha ido, una barra compacta con la flecha, el título y el menú. Sin estado: recibe todo por parámetro.
@Composable
fun DetailStickyHeader(
    title: String,
    showCompactBar: Boolean,
    showMenu: Boolean,
    paused: Boolean,
    selected: DetailTab,
    opinionsTotal: Int?,
    onSelect: (DetailTab) -> Unit,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // `background`, como la lista que hay debajo: pestañas y contenido del mismo color.
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Column {
            if (showCompactBar) {
                CompactDetailBar(
                    title = title,
                    showMenu = showMenu,
                    paused = paused,
                    onBack = onBack,
                    onTogglePause = onTogglePause,
                    onOpenUnenrollDialog = onOpenUnenrollDialog,
                )
            }
            DetailTabRow(selected = selected, opinionsTotal = opinionsTotal, onSelect = onSelect)
        }
    }
}

// «Sobre el curso» / «Opiniones (18)». SecondaryTabRow: el subrayado ocupa todo el ancho de la pestaña.
@Composable
fun DetailTabRow(
    selected: DetailTab,
    opinionsTotal: Int?,
    onSelect: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    SecondaryTabRow(
        selectedTabIndex = selected.ordinal,
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        DetailTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Tab(
                selected = isSelected,
                onClick = { onSelect(tab) },
                modifier = Modifier.heightIn(min = 48.dp),
                selectedContentColor = MaterialTheme.colorScheme.onSurface,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Text(
                        text = tab.label(opinionsTotal).asString(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

// La ficha usa contentWindowInsets = 0, así que la barra compacta se aparta sola de la barra de estado.
@Composable
private fun CompactDetailBar(
    title: String,
    showMenu: Boolean,
    paused: Boolean,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        if (showMenu) {
            CourseOptionsMenu(
                paused = paused,
                onTogglePause = onTogglePause,
                onOpenUnenrollDialog = onOpenUnenrollDialog,
            )
        }
    }
}
