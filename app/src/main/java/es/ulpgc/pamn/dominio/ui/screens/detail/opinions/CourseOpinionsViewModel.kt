package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.account.clearIfCurrent
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import es.ulpgc.pamn.dominio.model.FailureReason
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

// La pestaña «Opiniones» de la ficha: carga el resumen y la lista (con orden y páginas), decide si el
// usuario puede valorar (D1) y lee su nota y su opinión. Recibe todos los puertos por constructor, el
// reloj incluido: no sabe si hay HTTP ni Room y es determinista en los tests. Los cálculos (media,
// barras, antigüedad, permisos) son de `sharedLogic`; las traducciones puras, de CourseOpinionsMapping.
//
// No atrapa excepciones: los desenlaces de los gateways ya son tipos y la cancelación debe propagarse.
class CourseOpinionsViewModel(
    private val courseId: String,
    // Del curso ya cargado (la pestaña solo existe con la ficha lista); null si el curso no trae `publication`.
    private val authorId: String?,
    private val gateway: CourseOpinionGateway,
    private val enrollment: EnrollmentStore,
    private val sessions: SessionStore,
    private val clock: Clock,
    // Avisa a Buscar de la valoración del curso (deuda II.2.2). Con valor por defecto para no cambiar los
    // tests; la producción lo pasa siempre por la factoría.
    private val ratingUpdates: CourseRatingUpdates = CourseRatingUpdates(),
) : ViewModel() {

    companion object {
        private const val FIRST_PAGE = 0

        // Factory Method, como el de CourseDetailViewModel. El reloj real solo se pone aquí.
        fun factory(
            courseId: String,
            authorId: String?,
            gateway: CourseOpinionGateway,
            enrollment: EnrollmentStore,
            sessions: SessionStore,
            ratingUpdates: CourseRatingUpdates,
            clock: Clock = Clock.System,
        ) = viewModelFactory {
            initializer {
                CourseOpinionsViewModel(courseId, authorId, gateway, enrollment, sessions, clock, ratingUpdates)
            }
        }
    }

    var state by mutableStateOf(CourseOpinionsState())
        private set

    // La sesión se lee una vez, al empezar a escuchar los permisos. Si el servidor la rechaza (401) se
    // olvida (`null`): un `refresh()` antes de llegar a Login no vuelve a pedir nada con el token caducado.
    private var session: Session? = null

    // La petición de la lista que está en vuelo: la página 0 (carga inicial, reintento, cambio de orden o
    // refresco) o «cargar más». Hay una sola a la vez: empezar la página 0 cancela la anterior, y
    // `onLoadMore` no hace nada mientras esté activa, también durante un refresco.
    private var listJob: Job? = null

    // La petición de mi nota y mi opinión; empezar otra cancela la anterior.
    private var mineJob: Job? = null

    init {
        loadFirstPage(showLoading = true)
        observeEligibility()
    }

    // «Reintentar»: solo con un problema de red o de servidor. Con `NotFound` reintentar no sirve.
    fun onRetry() {
        if (state.content is OpinionsContent.Problem) loadFirstPage(showLoading = true)
    }

    // Cambiar de orden vuelve a la página 0 con el orden nuevo; el mismo orden no hace nada.
    fun onSortChange(sort: OpinionSort) {
        if (sort == state.sort) return
        state = state.copy(sort = sort)
        loadFirstPage(showLoading = true)
    }

    // Al llegar al final de la lista. Se dispara varias veces seguidas: con una petición en vuelo, sin más
    // páginas o sin lista lista, no hace nada. Un fallo no pierde la lista y la siguiente llamada reintenta.
    fun onLoadMore() {
        val ready = state.content as? OpinionsContent.Ready ?: return
        if (!ready.hasMore || listJob?.isActive == true) return
        state = state.copy(content = ready.copy(loadingMore = true, loadMoreFailed = false))
        val sort = state.sort
        listJob = viewModelScope.launch {
            val outcome = gateway.opinions(courseId, sort, ready.page + 1)
            updateReady { current ->
                if (outcome is OpinionsOutcome.Found) {
                    current.appending(outcome.opinions.page, clock.now())
                } else {
                    current.copy(loadingMore = false, loadMoreFailed = true)
                }
            }
        }
    }

    // Tras publicar (`Published` o `PartiallyPublished`): recarga la página 0 con el orden actual y vuelve
    // a pedir mi nota y mi opinión. No pasa por `Loading` si ya hay lista: la vieja se queda hasta que llega
    // la nueva (y si la nueva falla, también: son datos algo antiguos pero válidos). También sirve para
    // reintentar `MyReview.Failed`.
    fun refresh() {
        loadFirstPage(showLoading = state.content !is OpinionsContent.Ready)
        if (state.eligibility.canReview) loadMine()
    }

    // La página 0 (primera carga, cambio de orden y `refresh()`) trae el resumen de valoraciones más
    // reciente: se publica para que la tarjeta de Buscar lo enseñe. «Cargar más» y los fallos no publican.
    private fun loadFirstPage(showLoading: Boolean) {
        listJob?.cancel()
        state = state.copy(content = if (showLoading) OpinionsContent.Loading else state.content.withoutPendingMore())
        val sort = state.sort
        listJob = viewModelScope.launch {
            when (val outcome = gateway.opinions(courseId, sort, FIRST_PAGE)) {
                is OpinionsOutcome.Found -> {
                    state = state.copy(content = outcome.opinions.toReady(clock.now()))
                    ratingUpdates.publish(courseId, outcome.opinions.summary.toCourseRating())
                }
                OpinionsOutcome.NotFound -> showProblem(OpinionsContent.NotFound)
                OpinionsOutcome.Unreachable -> showProblem(OpinionsContent.Problem(FailureReason.UNREACHABLE))
                OpinionsOutcome.ServerFailure -> showProblem(OpinionsContent.Problem(FailureReason.SERVER_FAILURE))
            }
        }
    }

    // Si hay una lista (un refresco que falla) se conserva; solo se sustituye `Loading`.
    private fun showProblem(problem: OpinionsContent) {
        if (state.content !is OpinionsContent.Ready) state = state.copy(content = problem)
    }

    // Los permisos salen de combinar tres cosas: el Flow de inscripción (cambia: inscribirse o darse de
    // baja), la sesión y el autor del curso (no cambian mientras dura el Flow). Con dos constantes no hace
    // falta `combine`: basta `map` sobre el Flow, que da el mismo resultado. `distinctUntilChanged`
    // ignora las emisiones repetidas (Room emite con cualquier cambio de la tabla).
    // Que el Flow termine sin sesión (emite `false` y acaba) no es un error: simplemente no hay tarjeta.
    private fun observeEligibility() {
        viewModelScope.launch {
            val current = sessions.current()
            session = current
            enrollment.enrolled(courseId)
                .map { enrolled -> ReviewEligibility.of(current?.account?.id, enrolled, authorId) }
                .distinctUntilChanged()
                .collect(::onEligibilityChange)
        }
    }

    // Mi nota y mi opinión se piden una vez cuando `canReview` pasa de false a true; al pasar a false
    // se descarta lo que viajaba y no se enseña nada.
    private fun onEligibilityChange(eligibility: ReviewEligibility) {
        val couldReview = state.eligibility.canReview
        state = state.copy(eligibility = eligibility)
        when {
            !eligibility.canReview -> {
                mineJob?.cancel()
                state = state.copy(mine = MyReview.NotApplicable)
            }
            !couldReview -> loadMine()
        }
    }

    // Las dos lecturas viajan a la vez. Si ya había una nota cargada se queda mientras llega la nueva
    // (la tarjeta no parpadea tras publicar); solo se pasa a `Loading` si no había nada que enseñar.
    private fun loadMine() {
        val current = session ?: return
        mineJob?.cancel()
        if (state.mine !is MyReview.Loaded) state = state.copy(mine = MyReview.Loading)
        mineJob = viewModelScope.launch {
            val load = coroutineScope {
                val rating = async { gateway.myRating(current, courseId) }
                val opinion = async { gateway.myOpinion(current, courseId) }
                combineMine(rating.await(), opinion.await())
            }
            when (load) {
                is MineLoad.Done -> state = state.copy(mine = load.mine)
                // Igual que MyCoursesViewModel: se borra la sesión (GradusNavHost lleva a Login), una vez.
                // `eligibility` no cambia (solo se oculta mi valoración) y la sesión caducada se olvida aquí.
                MineLoad.SessionExpired -> {
                    session = null
                    sessions.clearIfCurrent(current)
                    state = state.copy(mine = MyReview.NotApplicable)
                }
            }
        }
    }

    private fun updateReady(change: (OpinionsContent.Ready) -> OpinionsContent.Ready) {
        val ready = state.content as? OpinionsContent.Ready ?: return
        state = state.copy(content = change(ready))
    }
}
