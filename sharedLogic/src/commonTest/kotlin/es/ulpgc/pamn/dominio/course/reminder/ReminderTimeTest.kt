package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReminderTimeTest {

    @Test
    fun `the default time is seven in the evening`() {
        assertEquals(ReminderTime(19, 0), ReminderTime.DEFAULT)
    }

    @Test
    fun `midnight and the last minute of the day are valid`() {
        assertEquals(0, ReminderTime(0, 0).hour)
        assertEquals(59, ReminderTime(23, 59).minute)
    }

    @Test
    fun `an hour out of range is rejected`() {
        assertFailsWith<IllegalArgumentException> { ReminderTime(-1, 0) }
        assertFailsWith<IllegalArgumentException> { ReminderTime(24, 0) }
    }

    @Test
    fun `a minute out of range is rejected`() {
        assertFailsWith<IllegalArgumentException> { ReminderTime(10, -1) }
        assertFailsWith<IllegalArgumentException> { ReminderTime(10, 60) }
    }
}
