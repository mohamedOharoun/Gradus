package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinions
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Piezas comunes de los tests del ViewModel de opiniones.

internal const val COURSE_ID = "course-1"
internal const val COURSE_AUTHOR_ID = "teacher-1"
internal const val USER_ID = "user-1"
internal val NOW: Instant = Instant.parse("2026-12-12T12:00:00Z")

// viewModelScope usa Dispatchers.Main: se sustituye por el reloj simulado (como SearchViewModelTest).
// StandardTestDispatcher no ejecuta nada hasta que el test llama a runCurrent().
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

// Reloj que el test puede mover.
internal class TestClock(var current: Instant = NOW) : Clock {
    override fun now(): Instant = current
}

internal fun buildViewModel(
    gateway: CourseOpinionGateway = FakeCourseOpinionGateway(),
    enrollment: EnrollmentStore = FakeEnrollmentStore(),
    sessions: SessionStore = InMemorySessionStore(),
    authorId: String? = COURSE_AUTHOR_ID,
    clock: Clock = TestClock(),
) = CourseOpinionsViewModel(COURSE_ID, authorId, gateway, enrollment, sessions, clock)

// --- Datos ---

internal fun testSession(userId: String = USER_ID, token: String = "token-1") = Session(
    token = token,
    expiresAt = "2026-12-31T00:00:00Z",
    account = Account(id = userId, name = "Ana Ruiz", email = "ana@example.com", createdAt = "2026-10-01T10:00:00Z"),
)

internal suspend fun sessionStoreWith(session: Session?): SessionStore =
    InMemorySessionStore().also { if (session != null) it.save(session) }

internal fun stars(whole: Int): StarRating = StarRating.fromWhole(whole)!!

internal fun textOf(raw: String): OpinionText = (OpinionText.parse(raw) as OpinionTextParse.Valid).text

internal fun ownOpinion(raw: String = "Mi opinión") = OwnOpinion(textOf(raw), NOW - 3.days, NOW - 2.days)

internal fun opinionBy(
    authorId: String,
    age: Duration = Duration.ZERO,
    stars: Double? = 4.0,
    text: String = "Muy buen curso",
) = CourseOpinion(
    authorId = authorId,
    authorName = "Autor $authorId",
    stars = stars?.let { StarRating.of(it) },
    text = textOf(text),
    createdAt = NOW - age,
    updatedAt = NOW - age,
)

// `count` autores «reviewer-N» desde `first`.
internal fun reviewers(first: Int, count: Int, age: Duration = Duration.ZERO): List<CourseOpinion> =
    (first until first + count).map { opinionBy("reviewer-$it", age) }

internal fun summaryOf(
    average: Double? = 4.3,
    count: Int = 30,
    distribution: Map<Int, Int> = mapOf(5 to 15, 4 to 10, 3 to 5),
): RatingSummary = RatingSummary.of(average, count, distribution)

internal fun pageOf(
    items: List<CourseOpinion>,
    page: Int = 0,
    total: Int = items.size,
    summary: RatingSummary = summaryOf(),
) = CourseOpinions(summary, OpinionPage(items, page, OpinionPage.DEFAULT_SIZE, total))

internal fun found(
    items: List<CourseOpinion>,
    page: Int = 0,
    total: Int = items.size,
    summary: RatingSummary = summaryOf(),
): OpinionsOutcome.Found = OpinionsOutcome.Found(pageOf(items, page, total, summary))

// Un listado de `total` opiniones en páginas completas de 20 (la última, con las que sobren).
internal fun pagedAnswer(total: Int): (String, OpinionSort, Int) -> OpinionsOutcome = { _, _, page ->
    val first = page * OpinionPage.DEFAULT_SIZE
    found(reviewers(first, minOf(OpinionPage.DEFAULT_SIZE, total - first)), page, total)
}

// --- Dobles de los puertos ---

// Permisos: un Flow que el test mueve con `emit`. Emite el valor inicial al empezar a escucharlo;
// con `initial = null` no emite nada hasta el primer `emit` (el Flow todavía no ha respondido).
internal class FakeEnrollmentStore(initial: Boolean? = false) : EnrollmentStore {
    private val changes = MutableSharedFlow<Boolean>(replay = 1, extraBufferCapacity = 16)

    init {
        if (initial != null) emit(initial)
    }

    fun emit(enrolled: Boolean) = check(changes.tryEmit(enrolled))

    override fun enrolled(courseId: String): Flow<Boolean> = changes

    override suspend fun enroll(courseId: String) = throw UnsupportedOperationException()

    override suspend fun unenroll(userId: String, courseId: String) = throw UnsupportedOperationException()
}

// Como EnrollmentStore sin sesión: emite `false` y termina.
internal class FinishedEnrollmentStore : EnrollmentStore {
    override fun enrolled(courseId: String): Flow<Boolean> = flowOf(false)

    override suspend fun enroll(courseId: String) = throw UnsupportedOperationException()

    override suspend fun unenroll(userId: String, courseId: String) = throw UnsupportedOperationException()
}

// Cuenta cuántas veces se borra la sesión.
internal class CountingSessionStore(private val inner: SessionStore) : SessionStore by inner {
    var clears = 0
        private set

    override suspend fun clear() {
        clears++
        inner.clear()
    }
}

// El listado responde cuando el test lo decide: sirve para respuestas tardías y para ver peticiones en vuelo.
// Delegación de Kotlin (`by`): todo lo demás lo hace el gateway falso.
internal class PendingOpinionsGateway(
    fake: FakeCourseOpinionGateway = FakeCourseOpinionGateway(),
) : CourseOpinionGateway by fake {

    class Call(val sort: OpinionSort, val page: Int) {
        val answer = CompletableDeferred<OpinionsOutcome>()
    }

    val calls = mutableListOf<Call>()

    override suspend fun opinions(courseId: String, sort: OpinionSort, page: Int): OpinionsOutcome {
        val call = Call(sort, page)
        calls += call
        return call.answer.await()
    }
}

// `myRating` espera a `gate` mientras esté puesta (null = responde al instante). La respuesta se decide
// al hacer la llamada, no al soltar la puerta: así cada llamada lleva la suya aunque el test cambie después
// lo que responde el gateway falso.
internal class GatedRatingGateway(
    private val fake: FakeCourseOpinionGateway,
) : CourseOpinionGateway by fake {

    var gate: CompletableDeferred<Unit>? = null
    var ratingCalls = 0
        private set

    override suspend fun myRating(session: Session, courseId: String): MyRatingOutcome {
        ratingCalls++
        val answer = fake.myRating(session, courseId)
        gate?.await()
        return answer
    }
}
