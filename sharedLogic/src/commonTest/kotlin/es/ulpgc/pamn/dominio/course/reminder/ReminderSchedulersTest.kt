package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ReminderSchedulersTest {

    @Test
    fun `each algorithm gives its own strategy`() {
        assertSame(Sm2Scheduler, ReminderSchedulers.forAlgorithm(ReminderAlgorithm.SM2))
        assertSame(LeitnerScheduler, ReminderSchedulers.forAlgorithm(ReminderAlgorithm.LEITNER))
        assertSame(FsrsScheduler, ReminderSchedulers.forAlgorithm(ReminderAlgorithm.FSRS))
    }

    @Test
    fun `the default algorithm is SM-2`() {
        assertEquals(ReminderAlgorithm.SM2, ReminderAlgorithm.DEFAULT)
    }
}
