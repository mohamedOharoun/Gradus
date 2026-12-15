package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.http.CourseDecoding
import es.ulpgc.pamn.dominio.course.http.EXAMPLE_COURSE_RESPONSE
import es.ulpgc.pamn.dominio.course.http.decodeCourseVersion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

// loadCourse: lee sin red el curso guardado (recordatorios.md, 4b). Sin copia o si no se puede
// leer, null; quien la usa (el aviso de repaso) sigue sin título.
class CourseCopyLoadingTest {

    private val exampleCourse: Course = (decodeCourseVersion(EXAMPLE_COURSE_RESPONSE) as CourseDecoding.Decoded).course

    @Test
    fun `a valid copy is read as the course`() = runTest {
        val copies = InMemoryCourseCopyStore()
        copies.save(exampleCourse.id, EXAMPLE_COURSE_RESPONSE)

        assertEquals(exampleCourse, copies.loadCourse(exampleCourse.id))
    }

    @Test
    fun `without a copy it is null`() = runTest {
        assertNull(InMemoryCourseCopyStore().loadCourse("missing"))
    }

    @Test
    fun `broken json is null`() = runTest {
        val copies = InMemoryCourseCopyStore()
        copies.save("x", "{ not json")

        assertNull(copies.loadCourse("x"))
    }

    @Test
    fun `an unsupported format is null`() = runTest {
        val copies = InMemoryCourseCopyStore()
        copies.save("x", """{"id": "x", "version": 1, "content": {"formatVersion": 2}}""")

        assertNull(copies.loadCourse("x"))
    }

    // Solo se traduce a null lo que no se puede leer; los fallos del almacén salen tal cual.
    @Test
    fun `a store failure comes out unchanged`() = runTest {
        val broken = IllegalStateException("disk broke")
        val copies = object : CourseCopyStore {
            override suspend fun save(courseId: String, json: String) = Unit
            override suspend fun load(courseId: String): String = throw broken
        }

        val failure = assertFailsWith<IllegalStateException> { copies.loadCourse("x") }

        assertSame(broken, failure)
    }
}
