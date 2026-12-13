package es.ulpgc.pamn.dominio.data.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Saber en qué cursos está inscrito el estudiante, todos de golpe (puerto EnrolledCourses), con
// Room. Mismo comportamiento que EnrolledCoursesTest de sharedLogic. Sin tiempos: cada valor se
// espera con receive(). Para «no avisa», se hace otro cambio después y se comprueba que lo que llega
// es ese cambio y no un valor repetido; la barrera (otro oyente) asegura que Room ya procesó antes.
@RunWith(AndroidJUnit4::class)
class RoomEnrolledCoursesTest {

    @get:Rule
    val progress = RoomProgressRule()

    private val store get() = progress.store

    @Test
    fun at_first_no_course_is_enrolled() = runTest {
        progress.logInAs(ANA)

        assertEquals(emptySet<String>(), store.enrolledCourseIds().first())
    }

    @Test
    fun the_enrolled_courses_are_all_the_courses_enrolled_in() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)

        assertEquals(setOf(GRAPHS, TREES), store.enrolledCourseIds().first())
    }

    @Test
    fun who_listens_gets_each_new_enrollment() = runTest {
        progress.logInAs(ANA)
        val seen = listenTo(store.enrolledCourseIds())
        assertEquals(emptySet<String>(), seen.receive())

        store.enroll(GRAPHS)
        assertEquals(setOf(GRAPHS), seen.receive())
        store.enroll(TREES)

        assertEquals(setOf(GRAPHS, TREES), seen.receive())
    }

    @Test
    fun unenrolling_removes_the_course_from_the_enrolled_courses() = runTest {
        progress.enrolledAsAna(GRAPHS, TREES)
        val seen = listenTo(store.enrolledCourseIds())
        assertEquals(setOf(GRAPHS, TREES), seen.receive())

        store.unenroll(ANA, GRAPHS)

        assertEquals(setOf(TREES), seen.receive())
    }

    @Test
    fun mastering_a_module_does_not_announce_the_enrolled_courses_again() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val seen = listenTo(store.enrolledCourseIds())
        val barrier = listenTo(store.mastered(GRAPHS))
        assertEquals(setOf(GRAPHS), seen.receive())
        assertEquals(emptySet<String>(), barrier.receive())

        store.markMastered(GRAPHS, "bfs")
        assertEquals(setOf("bfs"), barrier.receive())
        store.enroll(TREES)

        assertEquals(setOf(GRAPHS, TREES), seen.receive())
    }

    @Test
    fun another_user_does_not_see_the_enrolled_courses() = runTest {
        progress.enrolledAsAna(GRAPHS)
        progress.logInAs(BETO)

        assertEquals(emptySet<String>(), store.enrolledCourseIds().first())
    }

    @Test
    fun without_session_the_enrolled_courses_are_empty_and_the_flow_ends() = runTest {
        assertEquals(listOf(emptySet<String>()), store.enrolledCourseIds().toList())
    }

    // Quien ya escucha sigue con Ana aunque entre Beto. Lo de Beto se escribe con su sesión y lo de
    // Ana con el DAO: si el Flow hubiera cambiado de usuario, el segundo valor sería {trees} (lo de
    // Beto) y nunca {graphs, trees}.
    @Test
    fun who_listens_keeps_the_user_it_started_with() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val seen = listenTo(store.enrolledCourseIds())
        assertEquals(setOf(GRAPHS), seen.receive())
        progress.logInAs(BETO)
        store.enroll(TREES)

        progress.dao.insertEnrollment(EnrollmentEntity(ANA, TREES, START, pending = true))

        assertEquals(setOf(GRAPHS, TREES), seen.receive())
    }

    // El Flow se puede crear antes y escuchar después: manda el usuario de cuando empieza a escuchar.
    @Test
    fun the_session_is_read_when_listening_starts_not_when_the_flow_is_created() = runTest {
        val enrolled = store.enrolledCourseIds()

        progress.enrolledAsAna(GRAPHS)

        assertEquals(setOf(GRAPHS), enrolled.first())
    }

    // El servidor responde con lo que ya había en local: el conjunto no cambia, no se avisa.
    // La barrera escucha la consulta sin filtrar del DAO: cuando ella recibe de nuevo [graphs], Room
    // ya procesó el settle (que reescribe enrollments) y, si distinctUntilChanged no filtrara, el
    // valor repetido ya estaría en cola antes de la inscripción siguiente.
    @Test
    fun settling_progress_that_does_not_change_the_enrolled_courses_does_not_announce_again() = runTest {
        progress.enrolledAsAna(GRAPHS)
        val seen = listenTo(store.enrolledCourseIds())
        val raw = listenTo(progress.dao.watchEnrolledCourseIds(ANA))
        assertEquals(setOf(GRAPHS), seen.receive())
        assertEquals(listOf(GRAPHS), raw.receive())

        store.settle(ANA, store.pending(ANA), remote = snapshot(enrollment(GRAPHS, START)))
        assertEquals(listOf(GRAPHS), raw.receive())
        store.enroll(TREES)

        assertEquals(setOf(GRAPHS, TREES), seen.receive())
    }

    // Una inscripción hecha en otro móvil llega con el servidor y se avisa.
    @Test
    fun settling_a_remote_enrollment_announces_it() = runTest {
        progress.logInAs(ANA)
        val seen = listenTo(store.enrolledCourseIds())
        assertEquals(emptySet<String>(), seen.receive())

        store.settle(ANA, snapshot(), remote = snapshot(enrollment(TREES, START)))

        assertEquals(setOf(TREES), seen.receive())
    }
}
