package es.ulpgc.pamn.dominio.course.progress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.minutes

// Fusión LWW de la pausa (sincronizacion-recordatorios.md, D3), idéntica a la del servidor.
class PauseLwwTest {

    private val older = EnrollmentPause(paused = true, updatedAt = START)
    private val newer = EnrollmentPause(paused = false, updatedAt = START + 1.minutes)

    @Test
    fun `the local pause wins when it is newer`() {
        assertSame(newer, mergePause(existing = newer, incoming = older))
    }

    @Test
    fun `the remote pause wins when it is newer`() {
        assertSame(newer, mergePause(existing = older, incoming = newer))
    }

    @Test
    fun `a missing remote pause loses against the local one`() {
        assertSame(older, mergePause(existing = older, incoming = null))
    }

    @Test
    fun `a missing local pause loses against the remote one`() {
        assertSame(older, mergePause(existing = null, incoming = older))
    }

    @Test
    fun `two missing pauses stay missing`() {
        assertNull(mergePause(existing = null, incoming = null))
    }

    @Test
    fun `on a date tie a remote pause beats a local resume`() {
        val resumed = EnrollmentPause(paused = false, updatedAt = START)
        assertEquals(EnrollmentPause(paused = true, updatedAt = START), mergePause(existing = resumed, incoming = older))
    }

    @Test
    fun `on a date tie a local pause beats a remote resume`() {
        val resumed = EnrollmentPause(paused = false, updatedAt = START)
        assertEquals(EnrollmentPause(paused = true, updatedAt = START), mergePause(existing = older, incoming = resumed))
    }

    @Test
    fun `on a date tie two resumes stay resumed`() {
        val local = EnrollmentPause(paused = false, updatedAt = START)
        val remote = EnrollmentPause(paused = false, updatedAt = START)
        assertEquals(EnrollmentPause(paused = false, updatedAt = START), mergePause(existing = local, incoming = remote))
    }

    @Test
    fun `merging a pause with itself returns the same pause`() {
        assertSame(older, mergePause(existing = older, incoming = older))
    }
}
