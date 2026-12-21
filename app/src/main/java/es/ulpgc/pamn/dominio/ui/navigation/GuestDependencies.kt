package es.ulpgc.pamn.dominio.ui.navigation

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.CourseGateway
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.progress.ProgressGateway
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.progress.SyncOutcome
import es.ulpgc.pamn.dominio.course.progress.UnenrollFromCourse
import es.ulpgc.pamn.dominio.course.progress.UnenrollOutcome
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.course.reminder.ToggleCoursePause
import es.ulpgc.pamn.dominio.course.tag.CourseTagGateway
import es.ulpgc.pamn.dominio.data.AppContainer
import es.ulpgc.pamn.dominio.ui.screens.detail.CourseDetailViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsViewModel
import es.ulpgc.pamn.dominio.ui.screens.search.SearchViewModel
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Clock
import kotlin.time.Instant

// Puertos públicos que usan las rutas de invitado (docs/tareas/explorar-sin-cuenta.md, Paso 3).
// Inyectarlos por parámetro en GradusNavHost permite sustituir la red en los tests sin tocar AppContainer.
interface GuestCatalog {
    val courseGateway: CourseGateway
    val courseTagGateway: CourseTagGateway
    val courseOpinionGateway: CourseOpinionGateway
    val courseRatingUpdates: CourseRatingUpdates
}

// Adapter perezoso sobre AppContainer: las propiedades `get()` no inicializan nada hasta que se abre
// una ruta de invitado.
object AppGuestCatalog : GuestCatalog {
    override val courseGateway: CourseGateway get() = AppContainer.courseGateway
    override val courseTagGateway: CourseTagGateway get() = AppContainer.courseTagGateway
    override val courseOpinionGateway: CourseOpinionGateway get() = AppContainer.courseOpinionGateway
    override val courseRatingUpdates: CourseRatingUpdates get() = AppContainer.courseRatingUpdates
}

// Null Object: sesión siempre vacía para garantizar que ningún ViewModel en modo invitado lea una
// sesión residual ni dispare peticiones autenticadas.
private object NoSession : SessionStore {
    override suspend fun save(session: Session) = Unit
    override suspend fun current(): Session? = null
    override suspend fun clear() = Unit
}

// Null Object: en modo invitado no existe sincronización ni baja remota.
private object NoOpProgressGateway : ProgressGateway {
    override suspend fun sync(session: Session, pending: ProgressSnapshot): SyncOutcome = SyncOutcome.Unreachable
    override suspend fun unenroll(session: Session, courseId: String): UnenrollOutcome = UnenrollOutcome.Unreachable
}

// Null Object: en modo invitado no se programan alarmas de recordatorio.
private object NoOpAlarm : ReminderAlarmScheduler {
    override fun schedule(at: Instant) = Unit
    override fun cancel() = Unit
}

// Factory Method para Buscar en modo invitado: sin inscripciones (EnrolledCourses.NONE) ni etiquetas
// preferidas de Ajustes (emptyFlow()).
internal fun guestSearchFactory(catalog: GuestCatalog): ViewModelProvider.Factory = SearchViewModel.factory(
    gateway = catalog.courseGateway,
    enrolledCourses = EnrolledCourses.NONE,
    ratingUpdates = catalog.courseRatingUpdates,
    tagGateway = catalog.courseTagGateway,
    preferredTagValues = emptyFlow(),
)

// Factory Method para la ficha en modo invitado: crea un InMemoryProgressStore(NoSession) propio
// dentro del initializer (ni en cada recomposición ni global), así cada ficha empieza siempre sin
// inscripción, progreso ni pausa, y sin tocar Room ni WorkManager.
internal fun guestCourseDetailFactory(
    courseId: String,
    catalog: GuestCatalog,
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        val progress = InMemoryProgressStore(NoSession)
        CourseDetailViewModel(
            courseId = courseId,
            gateway = catalog.courseGateway,
            enrollment = progress,
            progress = progress,
            progressSync = {},
            courseCopy = {},
            unenroll = UnenrollFromCourse(NoSession, NoOpProgressGateway, progress),
            reminderSync = {},
            pauses = progress,
            togglePause = ToggleCoursePause(
                pauses = progress,
                sync = SyncReminderSchedule(progress, progress, NoOpAlarm),
                progressSync = {},
            ),
        )
    }
}

// Factory Method para las opiniones en modo invitado: con NoSession y un almacén vacío,
// ReviewEligibility queda siempre en NO_SESSION y nunca se piden mi nota ni mi opinión.
internal fun guestCourseOpinionsFactory(
    courseId: String,
    authorId: String?,
    catalog: GuestCatalog,
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        CourseOpinionsViewModel(
            courseId = courseId,
            authorId = authorId,
            gateway = catalog.courseOpinionGateway,
            enrollment = InMemoryProgressStore(NoSession),
            sessions = NoSession,
            clock = Clock.System,
            ratingUpdates = catalog.courseRatingUpdates,
        )
    }
}
