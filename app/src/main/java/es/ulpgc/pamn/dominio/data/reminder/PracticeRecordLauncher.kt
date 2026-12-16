package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.RecordCoursePractice
import es.ulpgc.pamn.dominio.course.reminder.ReviewGrade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Patrón Command: implementa PracticeRecorder lanzando recordPractice.record(...) en un ámbito de
// aplicación (appScope), así salir de la pantalla de ejercicio no corta la escritura en Room ni
// la reprogramación de la alarma.
// CancellationException se relanza siempre; el resto de Exception se descarta porque record() lee
// y escribe en Room y reprograma WorkManager, y un fallo ahí no debe cerrar la app ni impedir
// terminar el módulo: si falla la escritura, esa práctica se pierde y el recordatorio conserva su
// fecha hasta la siguiente; si solo falla la alarma, se reprograma al volver a abrir la app.
class PracticeRecordLauncher(
    private val recordPractice: RecordCoursePractice,
    private val scope: CoroutineScope,
) : PracticeRecorder {

    override fun record(courseId: String, grade: ReviewGrade) {
        scope.launch {
            try {
                recordPractice.record(courseId, grade)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Si falló la escritura, esta práctica se pierde y se conserva la fecha hasta la
                // siguiente; si solo falló la alarma, se reprograma al volver a abrir la app.
            }
        }
    }
}
