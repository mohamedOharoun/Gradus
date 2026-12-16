package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.account.SessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

// ReminderStore en memoria (patrón Fake), para tests y previews: dura mientras la app está abierta.
// Un solo MutableStateFlow: id de la cuenta → (id del curso → recordatorio).
// No conoce las inscripciones: aquí una baja no borra el recordatorio. En Room lo borrará la
// clave ajena con ON DELETE CASCADE (recordatorios.md, D5).
class InMemoryReminderStore(private val sessions: SessionStore) : ReminderStore {

    private val reminders = MutableStateFlow<Map<String, Map<String, CourseReminder>>>(emptyMap())

    // Ordenados por id para que la lista no dependa del orden de escritura.
    override fun reminders(): Flow<List<CourseReminder>> =
        watch(whenNoSession = emptyList()) { mine -> mine.values.sortedBy { it.courseId } }

    override fun reminder(courseId: String): Flow<CourseReminder?> =
        watch(whenNoSession = null) { mine -> mine[courseId] }

    // La sesión se lee antes de update: current() es suspend y la lambda de update puede
    // repetirse si dos escrituras coinciden. Devolver el mismo mapa no avisa a nadie.
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        val userId = sessions.current()?.account?.id ?: return
        reminders.update { all ->
            val mine = all[userId].orEmpty()
            val changed = change(mine[courseId]) ?: return@update all
            require(changed.courseId == courseId) { "change must keep the course id $courseId" }
            all + (userId to mine + (courseId to changed))
        }
    }

    // Mismo patrón que InMemoryProgressStore: la sesión se lee al empezar a escuchar y
    // distinctUntilChanged evita avisar cuando cambia otro usuario u otro curso.
    private fun <T> watch(whenNoSession: T, select: (Map<String, CourseReminder>) -> T): Flow<T> = flow {
        val userId = sessions.current()?.account?.id
        if (userId == null) emit(whenNoSession)
        else emitAll(reminders.map { select(it[userId].orEmpty()) }.distinctUntilChanged())
    }
}
