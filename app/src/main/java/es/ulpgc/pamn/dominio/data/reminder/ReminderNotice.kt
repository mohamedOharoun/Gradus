package es.ulpgc.pamn.dominio.data.reminder

// Lo que hace falta para avisar de un curso. `title` es null si el móvil no conoce el título
// (quién lo busca es cosa del Worker, recordatorios.md paso 4b).
data class ReminderNotice(val courseId: String, val title: String?)
