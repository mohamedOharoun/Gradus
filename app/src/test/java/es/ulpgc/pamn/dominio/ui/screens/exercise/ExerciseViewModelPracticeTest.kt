package es.ulpgc.pamn.dominio.ui.screens.exercise

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Mastery
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Publication
import es.ulpgc.pamn.dominio.course.Step
import es.ulpgc.pamn.dominio.course.exercise.SingleChoice
import es.ulpgc.pamn.dominio.course.progress.InMemoryProgressStore
import es.ulpgc.pamn.dominio.course.progress.ProgressStore
import es.ulpgc.pamn.dominio.course.reminder.ReviewGrade
import es.ulpgc.pamn.dominio.course.study.StudyStage
import es.ulpgc.pamn.dominio.data.progress.ProgressSyncRequester
import es.ulpgc.pamn.dominio.data.reminder.PracticeRecorder
import es.ulpgc.pamn.dominio.data.submission.SubmissionPhotos
import es.ulpgc.pamn.dominio.submission.FakeSubmissionGateway
import es.ulpgc.pamn.dominio.submission.PhotoSubmission
import es.ulpgc.pamn.dominio.submission.Submission
import es.ulpgc.pamn.dominio.submission.SubmissionGateway
import es.ulpgc.pamn.dominio.submission.SubmitOutcome
import es.ulpgc.pamn.dominio.ui.screens.course.loggedInStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

// Anotación automática de la práctica en los recordatorios (docs/tareas/recordatorios.md, 6d y D2):
// se anota una vez por intento terminado, con la nota de ModuleStudy.reviewGrade() y el id del
// curso, sin interferir con markMastered ni con progressSync.
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseViewModelPracticeTest {

    private data class RecordedPractice(val courseId: String, val grade: ReviewGrade)

    private val recorded = mutableListOf<RecordedPractice>()
    private val recorder = PracticeRecorder { courseId, grade ->
        recorded += RecordedPractice(courseId, grade)
    }

    private val session = Session("tok", "2026-12-25T00:00:00Z", Account("u1", "Ana", "ana@ulpgc.es", "2026-11-17T10:00:00Z"))
    private val published = Publication(Author("u0", "Autora"), version = 1, publishedAt = "2026-11-20T10:00:00Z")

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── Notas de la prueba de dominio ──

    @Test
    fun `passing with all answers right and margin records EASY`() = runTest {
        val viewModel = openTest(questions = 3, minCorrect = 2)
        completeTest(viewModel, listOf(true, true, true))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.EASY)), recorded)
    }

    @Test
    fun `passing right on the minimum records HARD`() = runTest {
        val viewModel = openTest(questions = 3, minCorrect = 2)
        completeTest(viewModel, listOf(true, true, false))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.HARD)), recorded)
    }

    @Test
    fun `passing between the minimum and perfect records GOOD`() = runTest {
        val viewModel = openTest(questions = 4, minCorrect = 2)
        completeTest(viewModel, listOf(true, true, true, false))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.GOOD)), recorded)
    }

    @Test
    fun `passing a 1 of 1 test records GOOD`() = runTest {
        val viewModel = openTest(questions = 1, minCorrect = 1)
        completeTest(viewModel, listOf(true))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.GOOD)), recorded)
    }

    @Test
    fun `failing the test records AGAIN`() = runTest {
        val viewModel = openTest(questions = 3, minCorrect = 2)
        completeTest(viewModel, listOf(true, false, false))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.AGAIN)), recorded)
    }

    @Test
    fun `records the course id, not the module id`() = runTest {
        val viewModel = openTest(courseId = "graphs-course", moduleId = "bfs-module", questions = 1, minCorrect = 1)
        completeTest(viewModel, listOf(true))
        assertEquals(listOf(RecordedPractice("graphs-course", ReviewGrade.GOOD)), recorded)
    }

    // ── Repeticiones y acciones que no deben anotar ──

    @Test
    fun `failing, retrying and passing records twice in order and nothing on retry`() = runTest {
        val viewModel = openTest(questions = 3, minCorrect = 2)
        completeTest(viewModel, listOf(false, false, false))
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.AGAIN)), recorded)

        viewModel.onRetry()
        runCurrent()
        assertEquals(1, recorded.size)

        answerAll(viewModel, listOf(true, true, true))
        assertEquals(
            listOf(
                RecordedPractice("course-id", ReviewGrade.AGAIN),
                RecordedPractice("course-id", ReviewGrade.EASY),
            ),
            recorded,
        )
    }

    @Test
    fun `continuing after finishing does not record again`() = runTest {
        val viewModel = openTest(questions = 1, minCorrect = 1)
        completeTest(viewModel, listOf(true))

        viewModel.onContinue()
        viewModel.onContinue()
        runCurrent()

        assertEquals(1, recorded.size)
    }

    @Test
    fun `starting, answering without continuing or leaving mid-way records nothing`() = runTest {
        val viewModel = openTest(questions = 2, minCorrect = 1)

        viewModel.onStartTest()
        runCurrent()
        assertTrue(recorded.isEmpty())

        answerCurrent(viewModel, right = true)
        runCurrent()
        assertTrue(recorded.isEmpty())

        viewModel.onContinue()
        answerCurrent(viewModel, right = true)
        runCurrent()
        assertTrue(recorded.isEmpty())

        viewModel.onLeave()
        runCurrent()
        assertTrue(recorded.isEmpty())
    }

    // ── Módulos sin prueba y módulos que ya empiezan terminados ──

    @Test
    fun `a module without a test finishing its steps records GOOD once`() = runTest {
        val module = Module("m", "Solo lecciones", steps = listOf(Step.Lesson("l1", "Contenido")))
        val viewModel = openModule(Course("c-steps", "Curso", listOf(module)), module.id)

        viewModel.onContinue()
        viewModel.onContinue()
        runCurrent()

        assertEquals(StudyStage.Done, viewModel.study!!.stage)
        assertEquals(listOf(RecordedPractice("c-steps", ReviewGrade.GOOD)), recorded)
    }

    @Test
    fun `a module without a test finishing via submit photo later records GOOD once`() = runTest {
        val module = Module("m", "Solo foto", steps = listOf(Step.Photo("p1", "Haz el esquema.", "Cuatro vértices.")))
        val viewModel = openModule(Course("c-photo", "Curso", listOf(module), publication = published), module.id)

        viewModel.onSubmitPhotoLater()
        viewModel.onContinue()
        runCurrent()

        assertEquals(StudyStage.Done, viewModel.study!!.stage)
        assertEquals(listOf(RecordedPractice("c-photo", ReviewGrade.GOOD)), recorded)
    }

    @Test
    fun `opening a module that starts already finished records nothing`() = runTest {
        val module = Module("m", "Vacío")
        val viewModel = openModule(Course("c-empty", "Curso", listOf(module)), module.id)

        assertEquals(StudyStage.Done, viewModel.study!!.stage)
        viewModel.onContinue()
        runCurrent()

        assertTrue(recorded.isEmpty())
    }

    // ── Respuestas tardías con el módulo ya terminado ──

    @Test
    fun `a photo prepared after the module is already finished does not record again`() = runTest {
        val gate = CompletableDeferred<String?>()
        val photos = SuspendedPreparePhotos(gate)
        val module = Module("m", "Solo foto", steps = listOf(Step.Photo("p1", "Haz el esquema.", "Cuatro vértices.")))
        val viewModel = openModule(
            Course("c-late-photo", "Curso", listOf(module), publication = published),
            module.id,
            photos = photos,
        )

        viewModel.onPhotoChosen("content://galeria/1")
        runCurrent()

        viewModel.onSubmitPhotoLater()
        runCurrent()
        assertEquals(listOf(RecordedPractice("c-late-photo", ReviewGrade.GOOD)), recorded)

        gate.complete("preparada-1.jpg")
        runCurrent()

        assertEquals(listOf(RecordedPractice("c-late-photo", ReviewGrade.GOOD)), recorded)
    }

    @Test
    fun `a photo submission response arriving after finishing does not record again`() = runTest {
        val gate = CompletableDeferred<SubmitOutcome>()
        var calls = 0
        val gateway = object : SubmissionGateway {
            override suspend fun submit(session: Session, submission: PhotoSubmission): SubmitOutcome =
                if (calls++ == 0) SubmitOutcome.Submitted(Submission("sub-1", "2026-12-15T10:00:00Z"))
                else gate.await()
        }
        val module = Module("m", "Solo foto", steps = listOf(Step.Photo("p1", "Haz el esquema.", "Cuatro vértices.")))
        val viewModel = openModule(
            Course("c-late-submit", "Curso", listOf(module), publication = published),
            module.id,
            submissions = gateway,
        )

        // Primera entrega: ya permite pulsar «Continuar» aunque luego se envíe otra foto.
        viewModel.onPhotoChosen("content://galeria/1")
        runCurrent()
        viewModel.onSubmitPhoto()
        runCurrent()

        // Segunda entrega en curso: el estudiante avanza y termina el módulo antes de que llegue la respuesta.
        viewModel.onSubmitAgain()
        viewModel.onPhotoChosen("content://galeria/2")
        runCurrent()
        viewModel.onSubmitPhoto()
        runCurrent()

        viewModel.onContinue()
        runCurrent()
        assertEquals(StudyStage.Done, viewModel.study!!.stage)
        assertEquals(listOf(RecordedPractice("c-late-submit", ReviewGrade.GOOD)), recorded)

        gate.complete(SubmitOutcome.Submitted(Submission("sub-2", "2026-12-15T10:01:00Z")))
        runCurrent()

        assertEquals(listOf(RecordedPractice("c-late-submit", ReviewGrade.GOOD)), recorded)
    }

    // ── Interacción con markMastered y progressSync ──

    @Test
    fun `passing still calls markMastered and progressSync in order and once`() = runTest {
        val events = mutableListOf<String>()
        val store = loggedInStore()
        store.enroll("course-id")
        val spyProgress = RecordingProgressStore(store) { events += "markMastered" }
        val sync = ProgressSyncRequester { events += "progressSync" }
        val viewModel = openTest(
            questions = 3,
            minCorrect = 2,
            progress = spyProgress,
            enrollment = store,
            progressSync = sync,
        )

        completeTest(viewModel, listOf(true, true, true))

        assertTrue(viewModel.study!!.isPassed)
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.EASY)), recorded)
        assertEquals(listOf("markMastered", "progressSync"), events)
    }

    @Test
    fun `failing records AGAIN without marking mastered or requesting sync`() = runTest {
        val events = mutableListOf<String>()
        val store = loggedInStore()
        store.enroll("course-id")
        val spyProgress = RecordingProgressStore(store) { events += "markMastered" }
        val sync = ProgressSyncRequester { events += "progressSync" }
        val viewModel = openTest(
            questions = 3,
            minCorrect = 2,
            progress = spyProgress,
            enrollment = store,
            progressSync = sync,
        )

        completeTest(viewModel, listOf(false, false, true))

        assertFalse(viewModel.study!!.isPassed)
        assertEquals(listOf(RecordedPractice("course-id", ReviewGrade.AGAIN)), recorded)
        assertTrue(events.isEmpty())
    }

    // --- Ayudantes ---

    private suspend fun TestScope.openTest(
        courseId: String = "course-id",
        moduleId: String = "module-id",
        questions: Int,
        minCorrect: Int,
        progress: ProgressStore? = null,
        enrollment: InMemoryProgressStore? = null,
        progressSync: ProgressSyncRequester = ProgressSyncRequester { },
    ): ExerciseViewModel {
        val review = (1..questions).map { i ->
            SingleChoice("q$i", "¿Pregunta $i?", listOf("Bien", "Mal"), correct = 0)
        }
        val module = Module(moduleId, "Módulo", review = review, mastery = Mastery(questions, minCorrect))
        val course = Course(courseId, "Curso", listOf(module))
        return openModule(course, moduleId, progress = progress, enrollment = enrollment, progressSync = progressSync)
    }

    private suspend fun TestScope.openModule(
        course: Course,
        moduleId: String,
        progress: ProgressStore? = null,
        enrollment: InMemoryProgressStore? = null,
        progressSync: ProgressSyncRequester = ProgressSyncRequester { },
        submissions: SubmissionGateway = FakeSubmissionGateway(),
        photos: SubmissionPhotos = FakeSubmissionPhotos(),
    ): ExerciseViewModel {
        val sessions = InMemorySessionStore().apply { save(session) }
        val defaultStore = enrollment ?: InMemoryProgressStore(sessions).apply { enroll(course.id) }
        val viewModel = ExerciseViewModel(
            course, moduleId, progress ?: defaultStore, defaultStore, progressSync,
            submissions, sessions, photos, cleanup = this, practice = recorder, random = Random(0),
        )
        runCurrent()
        return viewModel
    }

    private fun TestScope.completeTest(viewModel: ExerciseViewModel, answers: List<Boolean>) {
        viewModel.onStartTest()
        answerAll(viewModel, answers)
    }

    private fun TestScope.answerAll(viewModel: ExerciseViewModel, answers: List<Boolean>) {
        answers.forEach { right ->
            answerCurrent(viewModel, right)
            viewModel.onContinue()
        }
        runCurrent()
    }

    private fun answerCurrent(viewModel: ExerciseViewModel, right: Boolean) {
        val question = viewModel.study!!.currentExercise!!.question as SingleChoice
        val index = if (right) question.correct else (question.correct + 1) % question.options.size
        viewModel.onChoose(index)
        viewModel.onCheck()
    }

    private class RecordingProgressStore(
        private val delegate: InMemoryProgressStore,
        private val onMark: () -> Unit,
    ) : ProgressStore {
        override fun mastered(courseId: String): Flow<Set<String>> = delegate.mastered(courseId)

        override suspend fun markMastered(courseId: String, moduleId: String) {
            delegate.markMastered(courseId, moduleId)
            onMark()
        }
    }

    private class SuspendedPreparePhotos(
        private val gate: CompletableDeferred<String?>,
        private val delegate: FakeSubmissionPhotos = FakeSubmissionPhotos(),
    ) : SubmissionPhotos by delegate {
        override suspend fun prepare(source: String): String? = gate.await()
    }
}
