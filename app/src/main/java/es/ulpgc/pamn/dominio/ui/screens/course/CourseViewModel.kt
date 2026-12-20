package es.ulpgc.pamn.dominio.ui.screens.course

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.CourseOutcome
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.ModuleState
import es.ulpgc.pamn.dominio.course.masteredCount
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import es.ulpgc.pamn.dominio.course.progress.ModuleTap
import es.ulpgc.pamn.dominio.course.progress.ProgressStore
import es.ulpgc.pamn.dominio.course.progress.studyAccess
import es.ulpgc.pamn.dominio.course.progress.tapModule
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.statesFor
import es.ulpgc.pamn.dominio.notes.InMemoryNotesStore
import es.ulpgc.pamn.dominio.notes.NotesStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.time.Clock

// Lo que pinta la pantalla del camino. Inmutable: cada cambio es una copia nueva (copy).
data class CourseUiState(
    val course: Course,
    val mastered: Set<String>,
    val notice: CourseNotice? = null,
    // Por defecto, sin inscripción: si alguien lo olvida, la puerta queda cerrada.
    val enrolled: Boolean = false,
    // Módulo cuya práctica hay que abrir (evento: el NavHost navega y lo borra con onPracticeOpened).
    val practiceToOpen: String? = null,
    // Módulo con la hoja abierta (Estudiar / Repasar y «Mis notas»; notas-camara.md, decisión S).
    val sheet: String? = null,
    // Cuántas notas con cámara tiene cada módulo («Mis notas · 3»). Sin notas, no está.
    val noteCounts: Map<String, Int> = emptyMap(),
    // Módulo cuyas notas hay que abrir (evento, como practiceToOpen: se borra con onNotesOpened).
    val notesToOpen: String? = null,
    // Píldora bajo la barra de progreso (pausa o próximo recordatorio); null si no aplica.
    val headerPill: CourseHeaderPill? = null,
) {
    val states: Map<String, ModuleState> get() = course.statesFor(mastered)
    val masteredCount: Int get() = course.masteredCount(mastered)
}

// La pantalla entera: descargando, con un problema o con el camino listo.
sealed interface CourseScreenState {
    data object Loading : CourseScreenState
    data class Problem(val problem: CourseProblem) : CourseScreenState
    data class Ready(val ui: CourseUiState) : CourseScreenState
}

// Por qué no se puede enseñar el curso. Solo algunos se arreglan reintentando.
enum class CourseProblem(val canRetry: Boolean) {
    NOT_FOUND(canRetry = false),
    UNREACHABLE(canRetry = true),
    UNSUPPORTED_FORMAT(canRetry = false),
    SERVER_FAILURE(canRetry = true),
}

// Por qué no se ha podido descargar el curso. La usan el camino y la ficha del curso, que
// descargan lo mismo. Solo para fallos: un curso encontrado no es un problema.
fun CourseOutcome.problem(): CourseProblem = when (this) {
    is CourseOutcome.Found -> error("Un curso encontrado no es un problema")
    CourseOutcome.NotFound -> CourseProblem.NOT_FOUND
    CourseOutcome.Unreachable -> CourseProblem.UNREACHABLE
    CourseOutcome.UnsupportedFormat -> CourseProblem.UNSUPPORTED_FORMAT
    CourseOutcome.ServerFailure -> CourseProblem.SERVER_FAILURE
}

// El aviso que sale abajo (Snackbar) al tocar un módulo que no se puede abrir.
sealed interface CourseNotice {
    data class Locked(val module: Module, val missing: List<Module>) : CourseNotice
    data object NotEnrolled : CourseNotice
}

// Última foto combinada de los almacenes, para que onResume() recalcule la píldora con la hora actual
// sin volver a descargar el curso (mismo mecanismo que HomeViewModel).
private data class CourseSnapshot(
    val course: Course,
    val mastered: Set<String>,
    val enrolled: Boolean,
    val counts: Map<String, Int>,
    val paused: Boolean,
    val reminder: CourseReminder?,
)

// Valores por defecto inofensivos para previews y tests que no usan pausas ni recordatorios:
// emiten de inmediato para que combine nunca se quede esperando en Loading.
private object NoPausesStore : CoursePauseStore {
    override fun paused(courseId: String): Flow<Boolean> = flowOf(false)
    override fun pausedCourseIds(): Flow<Set<String>> = flowOf(emptySet())
    override suspend fun setPause(courseId: String, pause: EnrollmentPause) = Unit
}

private object NoRemindersStore : ReminderStore {
    override fun reminders(): Flow<List<CourseReminder>> = flowOf(emptyList())
    override fun reminder(courseId: String): Flow<CourseReminder?> = flowOf(null)
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) = Unit
}

// Descarga el curso de la ruta y escucha el progreso, la inscripción, las notas, la pausa y el
// recordatorio: cualquier cambio actualiza el camino solo. Recibe los puertos por constructor
// (patrón Strategy / inyección de dependencias).
class CourseViewModel(
    private val courseId: String,
    private val gateway: CourseGateway,
    private val progress: ProgressStore,
    private val enrollment: EnrollmentStore,
    // Por defecto, sin notas, sin pausa ni recordatorio (previews y pruebas que no los usan).
    private val notes: NotesStore = InMemoryNotesStore(),
    private val pauses: CoursePauseStore = NoPausesStore,
    private val reminders: ReminderStore = NoRemindersStore,
    private val clock: Clock = Clock.System,
) : ViewModel() {

    companion object {
        fun factory(
            courseId: String,
            gateway: CourseGateway,
            progress: ProgressStore,
            enrollment: EnrollmentStore,
            notes: NotesStore,
            pauses: CoursePauseStore,
            reminders: ReminderStore,
            clock: Clock,
        ) = viewModelFactory {
            initializer { CourseViewModel(courseId, gateway, progress, enrollment, notes, pauses, reminders, clock) }
        }
    }

    var state by mutableStateOf<CourseScreenState>(CourseScreenState.Loading)
        private set

    private var loading: Job? = null

    // Últimos datos pintados; null mientras carga o hay problema. onResume() los repubica con clock.now().
    private var latest: CourseSnapshot? = null

    init {
        load()
    }

    // Al volver al curso (p. ej. desde la ficha), recalcula la píldora con la hora actual por si el
    // recordatorio venció mientras no se veía la pantalla. Nunca vuelve a descargar el curso.
    fun onResume() {
        latest?.let(::publish)
    }

    fun onRetry() {
        val current = state
        if (current is CourseScreenState.Problem && current.problem.canRetry) load()
    }

    // Sin reglas propias: lo decide tapModule (sharedLogic) con lo dominado y la inscripción.
    // Inscrito y desbloqueado (frontera o dominado): abre la hoja del módulo (Estudiar / Mis notas).
    fun onModuleClick(moduleId: String) = updateReady { ui ->
        val module = ui.course.module(moduleId) ?: return@updateReady ui
        when (val tap = ui.course.tapModule(moduleId, ui.mastered, studyAccess(ui.enrolled))) {
            ModuleTap.OpenPractice -> ui.copy(sheet = moduleId)
            is ModuleTap.Locked -> ui.copy(notice = CourseNotice.Locked(module, tap.missing))
            ModuleTap.NotEnrolled -> ui.copy(notice = CourseNotice.NotEnrolled)
            null -> ui
        }
    }

    fun onPracticeOpened() = updateReady { it.copy(practiceToOpen = null) }

    // Cerrar la hoja sin elegir nada (deslizarla hacia abajo o tocar fuera).
    fun onSheetDismiss() = updateReady { it.copy(sheet = null) }

    // «Estudiar» o «Repasar» en la hoja: se cierra y se abre la práctica de su módulo.
    fun onStudy() = updateReady { ui -> ui.sheet?.let { ui.copy(sheet = null, practiceToOpen = it) } ?: ui }

    // «Mis notas» en la hoja: se cierra y se abren las notas de su módulo.
    fun onOpenNotes() = updateReady { ui -> ui.sheet?.let { ui.copy(sheet = null, notesToOpen = it) } ?: ui }

    fun onNotesOpened() = updateReady { it.copy(notesToOpen = null) }

    // La pantalla avisa cuando el Snackbar ya se ha ido, para no volver a enseñarlo al girar.
    fun onNoticeShown() = updateReady { it.copy(notice = null) }

    private fun load() {
        loading?.cancel()
        latest = null
        state = CourseScreenState.Loading
        loading = viewModelScope.launch {
            when (val outcome = gateway.course(courseId)) {
                is CourseOutcome.Found -> showWithProgress(outcome.course)
                else -> state = CourseScreenState.Problem(outcome.problem())
            }
        }
    }

    // combine emite cuando cambia cualquiera de los cinco almacenes (y no emite hasta tener los cinco;
    // todos los almacenes emiten de inmediato, así que no se queda en Loading).
    private suspend fun showWithProgress(course: Course) {
        combine(
            progress.mastered(course.id),
            enrollment.enrolled(course.id),
            notes.counts(course.id),
            pauses.paused(course.id),
            reminders.reminder(course.id),
        ) { mastered, enrolled, counts, paused, reminder ->
            CourseSnapshot(course, mastered, enrolled, counts, paused, reminder)
        }.collect(::publish)
    }

    private fun publish(data: CourseSnapshot) {
        latest = data
        val pill = courseHeaderPillOf(data.course.id, data.reminder, data.paused, clock.now())
        val previous = (state as? CourseScreenState.Ready)?.ui
        val ui = previous?.copy(
            mastered = data.mastered,
            enrolled = data.enrolled,
            noteCounts = data.counts,
            headerPill = pill,
        ) ?: CourseUiState(
            course = data.course,
            mastered = data.mastered,
            enrolled = data.enrolled,
            noteCounts = data.counts,
            headerPill = pill,
        )
        state = CourseScreenState.Ready(ui)
    }

    private inline fun updateReady(change: (CourseUiState) -> CourseUiState) {
        val current = state as? CourseScreenState.Ready ?: return
        state = CourseScreenState.Ready(change(current.ui))
    }
}
