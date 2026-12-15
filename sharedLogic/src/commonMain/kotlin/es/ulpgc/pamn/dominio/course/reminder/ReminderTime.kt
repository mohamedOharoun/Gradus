package es.ulpgc.pamn.dominio.course.reminder

// La hora del día a la que se avisa del repaso. Solo hora y minuto: la zona horaria y la fecha
// las pone quien programa el aviso.
data class ReminderTime(val hour: Int, val minute: Int) {
    init {
        require(hour in 0..23) { "La hora debe estar entre 0 y 23." }
        require(minute in 0..59) { "El minuto debe estar entre 0 y 59." }
    }

    companion object {
        val DEFAULT = ReminderTime(hour = 19, minute = 0)
    }
}
