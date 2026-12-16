package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Las reglas de CourseReminderState (recordatorios.md, paso 6c): qué línea de estado sale y su prioridad,
// y cuándo se ve el aviso del permiso.
class CourseReminderStateTest {

    private val now = Instant.parse("2026-12-15T10:00:00Z")
    private val later = Instant.parse("2026-12-16T18:00:00Z")
    private val earlier = Instant.parse("2026-12-14T18:00:00Z")

    private fun state(
        enabled: Boolean = true,
        dueAt: Instant? = later,
        notifications: NotificationAccess = NotificationAccess.ALLOWED,
        awaiting: Boolean = false,
    ) = CourseReminderState(enabled, dueAt, now, notifications, awaiting)

    // ── Línea de estado ──

    @Test
    fun `off shows the help text`() {
        assertEquals(CourseReminderStatus.Off, state(enabled = false).status(paused = false))
    }

    @Test
    fun `a course without reminder is off`() {
        assertEquals(CourseReminderStatus.Off, state(enabled = false, dueAt = null).status(paused = false))
    }

    // Defensivo: activado pero sin fecha no puede enseñar una próxima fecha.
    @Test
    fun `enabled without a date is off`() {
        assertEquals(CourseReminderStatus.Off, state(enabled = true, dueAt = null).status(paused = false))
    }

    @Test
    fun `on and not due shows the next date`() {
        assertEquals(CourseReminderStatus.Next(later), state().status(paused = false))
    }

    @Test
    fun `on and past its date is due`() {
        assertEquals(CourseReminderStatus.Due, state(dueAt = earlier).status(paused = false))
    }

    @Test
    fun `it is due at the exact moment`() {
        assertEquals(CourseReminderStatus.Due, state(dueAt = now).status(paused = false))
    }

    @Test
    fun `one minute before it is still the next date`() {
        assertEquals(CourseReminderStatus.Next(now + 1.minutes), state(dueAt = now + 1.minutes).status(paused = false))
    }

    @Test
    fun `on and paused is muted`() {
        assertEquals(CourseReminderStatus.Muted, state().status(paused = true))
    }

    // Prioridad: desactivado > silenciado > ya toca > próxima fecha.
    @Test
    fun `off wins over paused`() {
        assertEquals(CourseReminderStatus.Off, state(enabled = false).status(paused = true))
    }

    @Test
    fun `muted wins over due`() {
        assertEquals(CourseReminderStatus.Muted, state(dueAt = earlier).status(paused = true))
    }

    // ── Aviso del permiso ──

    @Test
    fun `requestable shows the ask notice`() {
        assertEquals(ReminderNotice.ASK, state(notifications = NotificationAccess.REQUESTABLE).notice(paused = false))
    }

    @Test
    fun `settings only shows the settings notice`() {
        assertEquals(ReminderNotice.SETTINGS, state(notifications = NotificationAccess.SETTINGS_ONLY).notice(paused = false))
    }

    @Test
    fun `a due reminder without permission also shows the notice`() {
        assertEquals(
            ReminderNotice.ASK,
            state(dueAt = earlier, notifications = NotificationAccess.REQUESTABLE).notice(paused = false),
        )
    }

    @Test
    fun `allowed shows no notice`() {
        assertNull(state().notice(paused = false))
    }

    @Test
    fun `off shows no notice`() {
        assertNull(state(enabled = false, notifications = NotificationAccess.SETTINGS_ONLY).notice(paused = false))
    }

    @Test
    fun `paused shows no notice`() {
        assertNull(state(notifications = NotificationAccess.SETTINGS_ONLY).notice(paused = true))
    }

    @Test
    fun `waiting for the answer shows no notice`() {
        assertNull(state(notifications = NotificationAccess.REQUESTABLE, awaiting = true).notice(paused = false))
    }
}
