package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

// Pone la hoja en pantalla según el estado del ViewModel y la mantiene hasta que termina de bajar.
//
// Si dibujáramos la hoja solo con `state is Open`, al pasar a `Closed` (publicación correcta o sesión
// caducada) la ventana modal desaparecería de golpe, sin animación. Aquí recordamos el último `Open`
// (`last`) para seguir dibujándolo con `visible = false` mientras baja, y lo olvidamos en `onHidden`.
@Composable
fun CourseReviewSheetHost(
    courseTitle: String,
    state: CourseReviewSheetState,
    actions: CourseReviewSheetActions,
    modifier: Modifier = Modifier,
) {
    val last = remember { mutableStateOf<CourseReviewSheetState.Open?>(null) }
    val open = (state as? CourseReviewSheetState.Open) ?: last.value
    SideEffect { if (state is CourseReviewSheetState.Open) last.value = state }
    if (open != null) {
        CourseReviewSheet(
            courseTitle = courseTitle,
            open = open,
            actions = actions,
            modifier = modifier,
            visible = state is CourseReviewSheetState.Open,
            onHidden = { last.value = null },
        )
    }
}
