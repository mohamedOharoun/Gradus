package es.ulpgc.pamn.dominio.ui.screens.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.account.initials
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.CourseOutcome
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentsReader
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.home.HomeCourse
import es.ulpgc.pamn.dominio.home.HomeSummary
import es.ulpgc.pamn.dominio.home.greetingName
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

// Solo representa Due o Next: continueReminderOf devuelve null para Off y Muted.
data class ContinueReminder(val status: CourseReminderStatus, val now: Instant)

// Lo que pinta Inicio (docs/tareas/inicio.md y recordatorios.md, paso 7a). `name`: el primer nombre, o null
// (solo «Hola»). `unavailable`: cursos inscritos que no se han podido cargar (sin red y sin copia); no salen
// en ninguna lista. `dueCourses`: los cursos que toca repasar hoy, el más atrasado primero; un curso puede
// salir además en «Continúa» o «Tus cursos», y uno terminado también.
data class HomeUiState(
    val name: String?,
    val initials: String,
    val summary: HomeSummary,
    val unavailable: Int = 0,
    val dueCourses: List<HomeCourse> = emptyList(),
    val continueReminder: ContinueReminder? = null,
) {
    // «Todavía no estás en ningún curso»: solo si no hay ninguno. Con cursos pausados o que no se han podido
    // cargar (sin red), no: `summary.courses` incluye los pausados y se avisa de los no cargados.
    val isEmpty: Boolean get() = summary.courses.isEmpty() && unavailable == 0

    // Ninguno se ha podido cargar: en vez de la lista, el aviso «Sin conexión» con «Reintentar».
    val nothingLoaded: Boolean get() = summary.courses.isEmpty() && unavailable > 0
}

sealed interface HomeScreenState {
    data object Loading : HomeScreenState
    data class Ready(val ui: HomeUiState) : HomeScreenState
}

// Junta la sesión (saludo), las inscripciones (EnrollmentsReader), las pausas (CoursePauseStore), los
// recordatorios (ReminderStore) y cada curso (CourseGateway: la red o la copia guardada), y deja el cálculo
// a buildHomeUi (que usa homeSummary y dueReminders de sharedLogic). Escucha los tres almacenes: al dominar
// un módulo, inscribirse, pausar o practicar, Inicio se actualiza solo. El reloj (`clock`) pone la hora de
// «ahora» para saber qué recordatorios han vencido. Recibe los puertos por constructor.
class HomeViewModel(
    private val sessions: SessionStore,
    private val enrollments: EnrollmentsReader,
    private val pauses: CoursePauseStore,
    private val reminders: ReminderStore,
    private val gateway: CourseGateway,
    private val clock: Clock,
) : ViewModel() {

    companion object {
        fun factory(
            sessions: SessionStore,
            enrollments: EnrollmentsReader,
            pauses: CoursePauseStore,
            reminders: ReminderStore,
            gateway: CourseGateway,
            clock: Clock = Clock.System,
        ) = viewModelFactory { initializer { HomeViewModel(sessions, enrollments, pauses, reminders, gateway, clock) } }
    }

    var state by mutableStateOf<HomeScreenState>(HomeScreenState.Loading)
        private set

    // Los cursos ya descargados: pausar, practicar o dominar un módulo no los vuelve a pedir. Los que
    // fallaron no se guardan, así que se piden otra vez con cada cambio de los almacenes, también al pausar
    // (puede que ya haya red). onResume no descarga nunca, tampoco los que fallaron.
    private val courses = mutableMapOf<String, Course>()

    // El saludo. Aparte del resto: onResume lo relee y cada actualización de los cursos usa el último, así un
    // cambio de nombre no se pierde con el siguiente cambio de progreso.
    private var header = Header(name = null, initials = "?")

    // Los últimos datos de los almacenes que ya se han pintado; null mientras se muestra Loading
    // (al abrir o al reintentar sin cursos en pantalla). onResume los recalcula con la hora de ahora.
    private var latest: HomeData? = null

    // Cada «Reintentar» sube el número; se junta con los almacenes para volver a pedir los que faltan.
    private val retries = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            header = readHeader()
            // collectLatest: si llega otro cambio (o «Reintentar») mientras se descargan cursos, se deja esa
            // descarga y se empieza con lo nuevo (lo ya descargado se conserva en `courses`).
            combine(
                enrollments.enrollments(),
                pauses.pausedCourseIds(),
                reminders.reminders(),
                retries,
            ) { enrollmentList, pausedIds, reminderList, _ ->
                HomeData(enrollmentList, pausedIds, reminderList)
            }.collectLatest { data ->
                val ids = data.enrollments.map { it.enrollment.courseId }
                if (ids.any { it !in courses } && !showsCourses()) {
                    latest = null
                    state = HomeScreenState.Loading
                }
                downloadMissing(ids)
                publish(data)
            }
        }
    }

    // Al volver a Inicio se relee el saludo (p. ej. «Editar perfil» guarda la sesión con el nombre nuevo, como
    // en Ajustes) y se recalcula todo con la hora de ahora: un recordatorio puede haber vencido mientras Inicio
    // no se veía, sin que cambie ningún almacén. No descarga nada; si los cursos aún no han cargado, solo se
    // queda con el saludo y la pantalla sigue cargando.
    fun onResume() {
        viewModelScope.launch {
            header = readHeader()
            latest?.let(::publish)
        }
    }

    // «Reintentar» (servidor caído): vuelve a pedir los cursos que no se han podido cargar.
    fun onRetry() = retries.update { it + 1 }

    // Si ya hay cursos en pantalla se quedan mientras se descarga el resto; si no, sale la carga.
    private fun showsCourses(): Boolean =
        (state as? HomeScreenState.Ready)?.ui?.summary?.courses?.isNotEmpty() == true

    private fun publish(data: HomeData) {
        latest = data
        state = HomeScreenState.Ready(buildHomeUi(header, data, courses, clock.now()))
    }

    private suspend fun readHeader(): Header {
        val account = sessions.current()?.account
        return Header(name = account?.let { greetingName(it.name) }, initials = account?.initials ?: "?")
    }

    // Los que faltan, a la vez (async): Inicio espera al más lento, no a la suma de todos.
    private suspend fun downloadMissing(ids: List<String>) = coroutineScope {
        ids.filterNot { it in courses }
            .map { id -> async { id to gateway.course(id) } }
            .awaitAll()
            .forEach { (id, outcome) -> if (outcome is CourseOutcome.Found) courses[id] = outcome.course }
    }
}
