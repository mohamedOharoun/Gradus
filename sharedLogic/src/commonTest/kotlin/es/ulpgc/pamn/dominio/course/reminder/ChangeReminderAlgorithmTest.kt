package es.ulpgc.pamn.dominio.course.reminder

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

// Tests del caso de uso ChangeReminderAlgorithm (sincronizacion-preferencias-recordatorios.md, D4).
class ChangeReminderAlgorithmTest {

    @Test
    fun `changes algorithm and requests sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.clock.time = Instant.parse("2026-11-25T10:00:00Z")

        fixture.changeAlgorithm.change(ReminderAlgorithm.FSRS)

        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime.DEFAULT, Instant.parse("2026-11-25T10:00:00Z")),
            fixture.settings.settings().first(),
        )
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `same algorithm does not write or sync`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")

        // Por defecto ya es SM2: elegir SM2 no escribe ni pide sincronizar.
        fixture.changeAlgorithm.change(ReminderAlgorithm.SM2)

        assertEquals(ReminderSettings.DEFAULT, fixture.settings.settings().first())
        assertNull(fixture.progress.store.pending("ana").reminderSettings)
        assertEquals(0, fixture.progressSync.calls)

        // Tras cambiar a LEITNER, volver a elegir LEITNER tampoco escribe ni pide sincronizar.
        fixture.clock.time = Instant.parse("2026-11-25T10:00:00Z")
        fixture.changeAlgorithm.change(ReminderAlgorithm.LEITNER)
        fixture.progressSync.reset()
        fixture.clock.time = Instant.parse("2026-11-25T11:00:00Z")

        fixture.changeAlgorithm.change(ReminderAlgorithm.LEITNER)

        assertEquals(Instant.parse("2026-11-25T10:00:00Z"), fixture.settings.settings().first().updatedAt)
        assertEquals(0, fixture.progressSync.calls)
    }

    @Test
    fun `truncates updatedAt to micros`() = runTest {
        val fixture = ReminderFixture().enrolledIn("grafos")
        fixture.clock.time = Instant.parse("2026-11-25T10:00:00.123456789Z")

        fixture.changeAlgorithm.change(ReminderAlgorithm.LEITNER)

        assertEquals(
            Instant.parse("2026-11-25T10:00:00.123456Z"),
            fixture.settings.settings().first().updatedAt,
        )
        assertEquals(1, fixture.progressSync.calls)
    }

    @Test
    fun `without session does not write or sync`() = runTest {
        val fixture = ReminderFixture()

        fixture.changeAlgorithm.change(ReminderAlgorithm.FSRS)

        assertEquals(ReminderSettings.DEFAULT, fixture.settings.settings().first())
        assertEquals(0, fixture.progressSync.calls)
    }
}
