package es.ulpgc.pamn.dominio.course.reminder

// Algoritmo elegido en Ajustes. Los nombres se guardarán en el móvil: no deben cambiar, o una
// preferencia ya guardada dejaría de reconocerse.
enum class ReminderAlgorithm {
    SM2,
    LEITNER,
    FSRS,
    ;

    companion object {
        val DEFAULT = SM2
    }
}
