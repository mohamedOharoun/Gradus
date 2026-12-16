package es.ulpgc.pamn.dominio.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

// El curso que trae el aviso y aún no se ha abierto (recordatorios.md, D9). Es un evento de un solo uso:
// MainActivity lo guarda con `open`, GradusNavHost lo abre (o lo descarta) y avisa con `onHandled`.
// Vive con la Activity: un giro mientras se lee la sesión (Loading) no lo pierde.
class PendingCourseViewModel : ViewModel() {

    // El curso pendiente, o null si no hay ninguno. Solo se cambia con open y onHandled.
    var courseId: String? by mutableStateOf(null)
        private set

    // Un aviso sin curso (null) no cambia nada; un curso nuevo sustituye al anterior.
    fun open(courseId: String?) {
        if (courseId != null) this.courseId = courseId
    }

    // Ya se abrió o se descartó: se borra para no reabrirlo.
    fun onHandled() {
        courseId = null
    }
}
