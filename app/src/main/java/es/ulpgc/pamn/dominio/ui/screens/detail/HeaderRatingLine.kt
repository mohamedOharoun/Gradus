package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.components.valueText
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.OpinionsContent
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.headerRatingCountText
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.headerRatingDescription
import es.ulpgc.pamn.dominio.ui.text.asString

// La nota media y el número de valoraciones que enseña la cabecera («★ 4,5 (18)»).
data class HeaderRating(val average: VisibleAverage, val count: Int)

// Solo con la lista lista y con valoraciones. El número es `summary.count` (D4: son valoraciones, no las
// opiniones con texto). Función pura: se prueba en HeaderRatingTest.
fun headerRatingOf(content: OpinionsContent): HeaderRating? {
    if (content !is OpinionsContent.Ready || content.summary.count == 0) return null
    val average = content.average ?: return null
    return HeaderRating(average, content.summary.count)
}

// «★ 4,5 (18)» con el (18) subrayado. Es un solo elemento táctil de 48 dp: TalkBack lee «4,5 de 5 estrellas,
// 18 valoraciones. Ver opiniones» y, al tocarlo, la ficha pasa a la pestaña «Opiniones».
@Composable
fun HeaderRatingLine(rating: HeaderRating, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = headerRatingDescription(rating.average, rating.count).asString()
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = null) {
                    onClick()
                    true
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_star),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = rating.average.valueText().asString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = headerRatingCountText(rating.count).asString(),
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = TextDecoration.Underline,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
