package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Círculo con las iniciales de una persona (Ajustes y opiniones). TalkBack no lo lee: el nombre ya
// está al lado. Por defecto es el morado de ProfileRow; cada sitio puede pasar otros roles del tema.
@Composable
fun InitialsAvatar(
    initials: String,
    size: Dp,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(containerColor, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(text = initials, style = textStyle, color = contentColor)
    }
}

@LightDarkPreviews
@Composable
private fun InitialsAvatarPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                InitialsAvatar(initials = "MO", size = 48.dp)
                InitialsAvatar(initials = "A", size = 48.dp)
                InitialsAvatar(
                    initials = "LM",
                    size = 40.dp,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    textStyle = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}
