package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.ReviewGrade

// Anota una práctica terminada en el recordatorio del curso sin esperar al resultado (no es
// suspend): quien la llama sigue a lo suyo. La implementa PracticeRecordLauncher (sobre appScope,
// para que salir de la pantalla no corte la escritura ni la alarma).
// Patrón Command (fun interface): en los tests basta una lambda, p. ej. PracticeRecorder { _, _ -> }.
fun interface PracticeRecorder {
    fun record(courseId: String, grade: ReviewGrade)
}
