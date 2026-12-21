package es.ulpgc.pamn.dominio.data.progress

import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.reminder.toEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

// La traducción entre las filas de Room y ProgressSnapshot (la forma del contrato).
class ProgressRowsTest {

    private val start = Instant.parse("2026-11-25T10:00:00Z")
    private val later = Instant.parse("2026-11-25T10:01:00.123456789Z")
    private val edited = Instant.parse("2026-11-25T10:02:00.123456789Z")

    private fun reminderOf(courseId: String = "graphs") =
        CourseReminder(courseId, enabled = true, state = ReminderState(nextDueAt = later), updatedAt = edited)

    @Test
    fun to_rows_puts_the_user_and_leaves_nothing_pending() {
        val snapshot = ProgressSnapshot(
            listOf(
                EnrollmentSnapshot(Enrollment("graphs", start), listOf(MasteredModule("bfs", later)), pause = null, reminder = null),
                EnrollmentSnapshot(Enrollment("trees", later), emptyList(), pause = null, reminder = null),
            ),
        )

        val rows = snapshot.toRows("ana")

        assertEquals(
            listOf(
                EnrollmentEntity("ana", "graphs", start, pending = false),
                EnrollmentEntity("ana", "trees", later, pending = false),
            ),
            rows.enrollments,
        )
        assertEquals(listOf(MasteredModuleEntity("ana", "graphs", "bfs", later, pending = false)), rows.modules)
    }

    @Test
    fun an_empty_snapshot_gives_no_rows() {
        val rows = ProgressSnapshot(emptyList()).toRows("ana")

        assertTrue(rows.enrollments.isEmpty())
        assertTrue(rows.modules.isEmpty())
    }

    @Test
    fun to_snapshot_puts_each_module_inside_its_enrollment() {
        val rows = ProgressRows(
            enrollments = listOf(
                EnrollmentEntity("ana", "graphs", start, pending = false),
                EnrollmentEntity("ana", "trees", start, pending = true),
            ),
            modules = listOf(
                MasteredModuleEntity("ana", "trees", "avl", later, pending = true),
                MasteredModuleEntity("ana", "graphs", "bfs", start, pending = true),
                MasteredModuleEntity("ana", "graphs", "dfs", later, pending = true),
            ),
        )

        assertEquals(
            ProgressSnapshot(
                listOf(
                    EnrollmentSnapshot(
                        Enrollment("graphs", start),
                        listOf(MasteredModule("bfs", start), MasteredModule("dfs", later)),
                        pause = null, reminder = null,
                    ),
                    EnrollmentSnapshot(Enrollment("trees", start), listOf(MasteredModule("avl", later)), pause = null, reminder = null),
                ),
            ),
            rows.toSnapshot(),
        )
    }

    @Test
    fun an_enrollment_without_modules_has_an_empty_list() {
        val rows = ProgressRows(listOf(EnrollmentEntity("ana", "graphs", start, pending = true)), emptyList())

        assertEquals(
            ProgressSnapshot(listOf(EnrollmentSnapshot(Enrollment("graphs", start), emptyList(), pause = null, reminder = null))),
            rows.toSnapshot(),
        )
    }

    // El contrato no admite módulos sueltos. En pending no puede pasar (las dos lecturas van en una
    // transacción y la consulta de inscripciones incluye las que tienen un módulo pendiente).
    @Test
    fun a_module_without_its_enrollment_is_left_out() {
        val rows = ProgressRows(
            enrollments = listOf(EnrollmentEntity("ana", "graphs", start, pending = true)),
            modules = listOf(MasteredModuleEntity("ana", "trees", "avl", later, pending = true)),
        )

        assertEquals(
            ProgressSnapshot(listOf(EnrollmentSnapshot(Enrollment("graphs", start), emptyList(), pause = null, reminder = null))),
            rows.toSnapshot(),
        )
    }

    @Test
    fun no_rows_give_an_empty_snapshot() {
        assertTrue(ProgressRows(emptyList(), emptyList()).toSnapshot().isEmpty)
    }

    // El usuario y el curso de cada fila, a los dos lados: un módulo de otro usuario con el mismo curso
    // no se mezcla (en pending no pasa: las dos lecturas filtran por usuario).
    @Test
    fun a_module_of_another_user_is_left_out() {
        val rows = ProgressRows(
            enrollments = listOf(EnrollmentEntity("ana", "graphs", start, pending = true)),
            modules = listOf(MasteredModuleEntity("beto", "graphs", "bfs", later, pending = true)),
        )

        assertEquals(
            ProgressSnapshot(listOf(EnrollmentSnapshot(Enrollment("graphs", start), emptyList(), pause = null, reminder = null))),
            rows.toSnapshot(),
        )
    }

    // --- Pausa y recordatorio (v5) ---

    @Test
    fun to_rows_carries_the_pause_and_the_reminder_and_leaves_them_not_pending() {
        val snapshot = ProgressSnapshot(
            listOf(
                EnrollmentSnapshot(
                    Enrollment("graphs", start),
                    emptyList(),
                    pause = EnrollmentPause(true, edited),
                    reminder = reminderOf(),
                ),
            ),
        )

        val rows = snapshot.toRows("ana")

        assertEquals(
            listOf(
                EnrollmentEntity(
                    "ana", "graphs", start, pending = false,
                    paused = true, pausedUpdatedAt = edited, pausePending = false,
                ),
            ),
            rows.enrollments,
        )
        assertEquals(listOf(reminderOf().toEntity("ana", pending = false)), rows.reminders)
    }

    // En `sent`, una pausa null no tiene fecha: settle no toca el pendiente.
    @Test
    fun to_rows_of_an_enrollment_without_pause_leaves_the_pause_date_empty() {
        val snapshot = ProgressSnapshot(
            listOf(EnrollmentSnapshot(Enrollment("graphs", start), emptyList(), pause = null, reminder = null)),
        )

        val row = snapshot.toRows("ana").enrollments.single()

        assertNull(row.pausedUpdatedAt)
        assertNull(row.pause())
        assertTrue(snapshot.toRows("ana").reminders.isEmpty())
    }

    // Mapeo explícito de la migración 4 -> 5: sin fecha no hay pausa, aunque el `paused` de v4 sea true.
    @Test
    fun a_paused_flag_without_a_date_is_no_pause() {
        val fromV4 = EnrollmentEntity("ana", "graphs", start, pending = false, paused = true, pausedUpdatedAt = null)

        assertNull(fromV4.pause())
        assertNull(ProgressRows(listOf(fromV4), emptyList()).toSnapshot().enrollments.single().pause)
    }

    @Test
    fun a_pause_with_a_date_keeps_its_state_and_its_date() {
        val resumed = EnrollmentEntity("ana", "graphs", start, pending = false, paused = false, pausedUpdatedAt = edited)

        assertEquals(EnrollmentPause(false, edited), resumed.pause())
    }

    @Test
    fun to_snapshot_puts_the_pause_and_the_reminder_inside_their_own_enrollment() {
        val rows = ProgressRows(
            enrollments = listOf(
                EnrollmentEntity("ana", "graphs", start, pending = false, paused = true, pausedUpdatedAt = edited),
                EnrollmentEntity("ana", "trees", start, pending = false),
            ),
            modules = emptyList(),
            reminders = listOf(reminderOf("trees").toEntity("ana")),
        )

        val byCourse = rows.toSnapshot().enrollments.associateBy { it.enrollment.courseId }

        assertEquals(EnrollmentPause(true, edited), byCourse.getValue("graphs").pause)
        assertNull(byCourse.getValue("graphs").reminder)
        assertNull(byCourse.getValue("trees").pause)
        assertEquals(reminderOf("trees"), byCourse.getValue("trees").reminder)
    }

    // Lo pendiente: la pausa va solo si pause_pending; si no, null («sin cambio que subir»).
    @Test
    fun to_pending_snapshot_sends_the_pause_only_when_it_is_pending() {
        val rows = ProgressRows(
            enrollments = listOf(
                EnrollmentEntity("ana", "graphs", start, pending = true, paused = true, pausedUpdatedAt = edited, pausePending = true),
                EnrollmentEntity("ana", "trees", start, pending = true, paused = true, pausedUpdatedAt = edited, pausePending = false),
            ),
            modules = emptyList(),
        )

        val byCourse = rows.toPendingSnapshot().enrollments.associateBy { it.enrollment.courseId }

        assertEquals(EnrollmentPause(true, edited), byCourse.getValue("graphs").pause)
        assertNull(byCourse.getValue("trees").pause)
    }

    // Los recordatorios que recibe son los pendientes (los trae pendingReminders): todos viajan.
    @Test
    fun to_pending_snapshot_sends_the_reminders_it_is_given() {
        val rows = ProgressRows(
            enrollments = listOf(EnrollmentEntity("ana", "graphs", start, pending = false)),
            modules = emptyList(),
            reminders = listOf(reminderOf().toEntity("ana", pending = true)),
        )

        assertEquals(reminderOf(), rows.toPendingSnapshot().enrollments.single().reminder)
    }

    // combine puede juntar una baja a medias: el recordatorio huérfano se descarta sin lanzar.
    @Test
    fun a_reminder_without_its_enrollment_is_left_out_without_failing() {
        val rows = ProgressRows(
            enrollments = emptyList(),
            modules = emptyList(),
            reminders = listOf(reminderOf().toEntity("ana")),
        )

        assertTrue(rows.toSnapshot().enrollments.isEmpty())
        assertTrue(rows.toPendingSnapshot().enrollments.isEmpty())
    }

    @Test
    fun a_reminder_of_another_user_is_left_out() {
        val rows = ProgressRows(
            enrollments = listOf(EnrollmentEntity("ana", "graphs", start, pending = true)),
            modules = emptyList(),
            reminders = listOf(reminderOf().toEntity("beto")),
        )

        assertNull(rows.toSnapshot().enrollments.single().reminder)
    }

    @Test
    fun to_rows_maps_reminder_settings_truncating_updated_at_to_micros_and_not_pending() {
        val settings = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(7, 30), edited)
        val rows = ProgressSnapshot(emptyList(), reminderSettings = settings).toRows("ana")

        val expectedAt = Instant.parse("2026-11-25T10:02:00.123456Z")
        assertEquals("ana", rows.reminderSettings?.userId)
        assertEquals("FSRS", rows.reminderSettings?.algorithm)
        assertEquals(7, rows.reminderSettings?.hour)
        assertEquals(30, rows.reminderSettings?.minute)
        assertEquals(expectedAt, rows.reminderSettings?.updatedAt)
        assertEquals(false, rows.reminderSettings?.pending)
    }

    @Test
    fun to_pending_snapshot_includes_pending_reminder_settings_even_without_enrollments() {
        val settings = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(21, 0), edited)
        val rows = ProgressRows(
            enrollments = emptyList(),
            modules = emptyList(),
            reminderSettings = settings.toEntity("ana", pending = true),
        )

        val expected = settings.copy(updatedAt = Instant.parse("2026-11-25T10:02:00.123456Z"))
        assertEquals(expected, rows.toPendingSnapshot().reminderSettings)
    }

    @Test
    fun to_pending_snapshot_omits_non_pending_reminder_settings() {
        val settings = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(21, 0), edited)
        val rows = ProgressRows(
            enrollments = emptyList(),
            modules = emptyList(),
            reminderSettings = settings.toEntity("ana", pending = false),
        )

        assertNull(rows.toPendingSnapshot().reminderSettings)
        assertEquals(
            settings.copy(updatedAt = Instant.parse("2026-11-25T10:02:00.123456Z")),
            rows.toSnapshot().reminderSettings,
        )
    }
}
