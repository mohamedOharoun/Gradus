package es.ulpgc.pamn.dominio.data.reminder

// Puerto: avisa al usuario de los cursos que toca repasar. Con una interfaz, el worker del paso 4b se
// prueba con un fake sin publicar notificaciones de verdad.
fun interface ReminderNotifier {

    // Una sola notificación para todos los avisos. Con la lista vacía no hace nada.
    fun notify(notices: List<ReminderNotice>)
}
