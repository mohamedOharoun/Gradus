package es.ulpgc.pamn.dominio.data.progress

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.publication.CourseDraft
import es.ulpgc.pamn.dominio.course.publication.CourseIssue
import es.ulpgc.pamn.dominio.course.publication.CourseReport
import es.ulpgc.pamn.dominio.course.publication.DraftStatus
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.publication.toDomain
import es.ulpgc.pamn.dominio.data.publication.toEntity
import es.ulpgc.pamn.dominio.data.reminder.RoomReminderSettingsStore
import es.ulpgc.pamn.dominio.data.reminder.toEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant
import es.ulpgc.pamn.dominio.data.reminder.REMINDER_EDITED_AT

// Prueba las migraciones reales sobre una base física (ProgressMigrationTestSupport): crea el esquema
// exacto de una versión antigua, inserta datos, abre la base con ProgressDatabase.create (que dispara
// las migraciones y la validación de esquema de Room) y comprueba que todos los datos se conservan.
// v2 -> v5 y v3 -> v5 encadenan las migraciones; v4 -> v5 prueba MIGRATION_4_5 (4 ALTER TABLE) y el
// mapeo de lo que venía de v4: un `paused` sin fecha no es una pausa y un recordatorio de v4 sale con
// updated_at = 0 y sin pendiente.
@RunWith(AndroidJUnit4::class)
class ProgressDatabaseMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: ProgressDatabase? = null

    @Before
    fun cleanBefore() {
        context.deleteDatabase(TEST_DB_NAME)
    }

    @After
    fun cleanAfter() {
        database?.close()
        database = null
        context.deleteDatabase(TEST_DB_NAME)
    }

    @Test
    fun migrates_v2_to_v5_preserving_existing_data_with_drafts_and_unpaused_enrollments() = runTest {
        createLegacyDatabase(context, TEST_DB_NAME, 2, V2_SCHEMA, V2_IDENTITY_HASH) { db ->
            db.insertEnrollment(ANA_GRAPHS)
            db.insertEnrollment(LUIS_TREES)
            db.insertMasteredModule(ANA_BFS)
            db.insertCourseCopy(GRAPHS, COURSE_COPY_JSON)
        }

        val migrated = open()
        val dao = migrated.progressDao()

        // Quien salta dos versiones también llega con paused = false.
        assertEquals(ANA_GRAPHS, dao.enrollment(ANA, GRAPHS))
        assertEquals(LUIS_TREES, dao.enrollment(LUIS, TREES))
        assertEquals(false, dao.enrollment(ANA, GRAPHS)?.paused)
        assertEquals(false, dao.enrollment(LUIS, TREES)?.paused)
        assertEquals(listOf(ANA_BFS), dao.masteredModules(ANA, GRAPHS))
        assertEquals(COURSE_COPY_JSON, migrated.courseCopyDao().loadJson(GRAPHS))
        assertTrue(migrated.hasIndex("course_drafts", "index_course_drafts_user_id"))

        migrated.courseDraftDao().upsert(DRAFT.toEntity())
        migrated.close()
        database = null

        val reopened = open()
        assertEquals(DRAFT, reopened.courseDraftDao().find(DRAFT.id)?.toDomain())
    }

    @Test
    fun migrates_v3_to_v5_preserving_enrollments_mastered_copies_and_drafts() = runTest {
        createPopulatedV3Database()

        val migrated = open()
        val dao = migrated.progressDao()

        listOf(ANA_GRAPHS, ANA_TREES, LUIS_GRAPHS).forEach { enrollment ->
            val read = dao.enrollment(enrollment.userId, enrollment.courseId)
            assertEquals(enrollment, read)
            assertEquals(false, read?.paused)
        }
        assertEquals(setOf(ANA_BFS, ANA_DFS), dao.masteredModules(ANA, GRAPHS).toSet())
        assertEquals(listOf(ANA_AVL), dao.masteredModules(ANA, TREES))
        assertEquals(listOf(LUIS_BFS), dao.masteredModules(LUIS, GRAPHS))
        assertEquals(COURSE_COPY_JSON, migrated.courseCopyDao().loadJson(GRAPHS))
        assertEquals(DRAFT, migrated.courseDraftDao().find(DRAFT.id)?.toDomain())
        assertTrue(migrated.hasIndex("course_drafts", "index_course_drafts_user_id"))
    }

    @Test
    fun after_migrating_v3_to_v5_deleting_an_enrollment_cascades_only_to_its_own_rows() = runTest {
        createPopulatedV3Database()
        val migrated = open()
        val dao = migrated.progressDao()
        val reminders = migrated.courseReminderDao()
        listOf(ANA_GRAPHS, ANA_TREES, LUIS_GRAPHS).forEach { reminders.upsert(reminderFor(it)) }

        dao.deleteEnrollment(ANA, GRAPHS)

        assertNull(dao.enrollment(ANA, GRAPHS))
        assertEquals(emptyList<MasteredModuleEntity>(), dao.masteredModules(ANA, GRAPHS))
        assertNull(reminders.reminder(ANA, GRAPHS))
        // Otro curso del mismo usuario y el mismo curso de otro usuario no se tocan.
        assertEquals(listOf(ANA_AVL), dao.masteredModules(ANA, TREES))
        assertNotNull(reminders.reminder(ANA, TREES))
        assertEquals(listOf(LUIS_BFS), dao.masteredModules(LUIS, GRAPHS))
        assertNotNull(reminders.reminder(LUIS, GRAPHS))
    }

    // --- v4 -> v5 (MIGRATION_4_5) ---

    @Test
    fun migrates_v4_to_v5_preserving_every_row_and_applying_the_defaults() = runTest {
        createPopulatedV4Database()

        val migrated = open()
        val dao = migrated.progressDao()

        // Sin fecha ni pendiente de pausa; el `paused` de v4 se conserva en su columna.
        assertEquals(ANA_GRAPHS, dao.enrollment(ANA, GRAPHS))
        assertEquals(ANA_TREES_PAUSED_IN_V4, dao.enrollment(ANA, TREES))
        assertEquals(LUIS_GRAPHS, dao.enrollment(LUIS, GRAPHS))
        listOf(ANA_GRAPHS, ANA_TREES_PAUSED_IN_V4, LUIS_GRAPHS).forEach { v4 ->
            val read = dao.enrollment(v4.userId, v4.courseId)!!
            assertNull(read.pausedUpdatedAt)
            assertEquals(false, read.pausePending)
        }
        assertEquals(true, dao.enrollment(ANA, TREES)?.paused)
        assertEquals(setOf(ANA_BFS, ANA_DFS), dao.masteredModules(ANA, GRAPHS).toSet())
        assertEquals(COURSE_COPY_JSON, migrated.courseCopyDao().loadJson(GRAPHS))
        assertEquals(DRAFT, migrated.courseDraftDao().find(DRAFT.id)?.toDomain())

        // Un recordatorio de v4 conserva todos sus campos y gana updated_at = 0 y pending = false.
        val reminder = migrated.courseReminderDao().reminder(ANA, GRAPHS)!!
        assertEquals(REMINDER_DUE_AT, reminder.nextDueAt)
        assertEquals(2, reminder.repetitions)
        assertEquals(1, reminder.lapses)
        assertEquals(6, reminder.intervalDays)
        assertEquals(2.5, reminder.easeFactor, 0.0)
        assertEquals(1, reminder.leitnerBox)
        assertEquals(true, reminder.enabled)
    }

    // El mapeo explícito: `paused_updated_at` nulo => pause = null, se ignora el `paused` viejo.
    @Test
    fun a_paused_course_of_v4_comes_out_of_v5_with_no_pause() = runTest {
        createPopulatedV4Database()
        val migrated = open()
        val store = RoomProgressStore(migrated.progressDao(), loggedInAs(ANA))

        assertNull(migrated.progressDao().enrollment(ANA, TREES)!!.pause())
        assertEquals(false, store.paused(TREES).first())
        assertEquals(emptySet<String>(), store.pausedCourseIds().first())
        assertNull(store.enrollments().first().single { it.enrollment.courseId == TREES }.pause)
    }

    @Test
    fun a_reminder_of_v4_has_updated_at_zero_and_is_not_pending() = runTest {
        createPopulatedV4Database()
        val migrated = open()
        val dao = migrated.progressDao()
        val store = RoomProgressStore(dao, loggedInAs(ANA))

        listOf(GRAPHS, TREES).forEach { courseId ->
            val reminder = migrated.courseReminderDao().reminder(ANA, courseId)!!
            assertEquals(Instant.fromEpochSeconds(0), reminder.updatedAt)
            assertEquals(false, reminder.pending)
        }
        assertEquals(emptyList<Any>(), dao.pendingRows(ANA).reminders)
        // En pending() solo está la inscripción que ya estaba pendiente en v4, sin pausa ni recordatorio.
        val pending = store.pending(ANA).enrollments
        assertEquals(listOf(GRAPHS), pending.map { it.enrollment.courseId })
        assertNull(pending.single().pause)
        assertNull(pending.single().reminder)
    }

    // La pausa de v4 no cuenta, así que «pausar» sí cambia el estado y deja la pausa pendiente.
    @Test
    fun pausing_a_course_that_was_paused_in_v4_writes_the_new_pause_as_pending() = runTest {
        createPopulatedV4Database()
        val migrated = open()
        val dao = migrated.progressDao()
        val store = RoomProgressStore(dao, loggedInAs(ANA))
        val pause = EnrollmentPause(true, PAUSED_AT)

        store.setPause(TREES, pause)

        assertEquals(pause, dao.enrollment(ANA, TREES)!!.pause())
        assertEquals(true, dao.enrollment(ANA, TREES)!!.pausePending)
        assertEquals(pause, store.pending(ANA).enrollments.single { it.enrollment.courseId == TREES }.pause)
    }

    @Test
    fun after_migrating_v4_to_v5_deleting_an_enrollment_still_cascades_to_its_reminder() = runTest {
        createPopulatedV4Database()
        val migrated = open()
        val reminders = migrated.courseReminderDao()

        migrated.progressDao().deleteEnrollment(ANA, GRAPHS)

        assertNull(reminders.reminder(ANA, GRAPHS))
        assertNotNull(reminders.reminder(ANA, TREES))
        assertNotNull(reminders.reminder(LUIS, GRAPHS))
    }

    // --- v5 -> v6 (MIGRATION_5_6) ---

    @Test
    fun migrates_v5_to_v6_creating_user_reminder_settings_and_preserving_all_v5_data() = runTest {
        createPopulatedV5Database()

        val migrated = open()
        val dao = migrated.progressDao()
        val settingsDao = migrated.userReminderSettingsDao()

        assertEquals(6, migrated.openHelper.readableDatabase.version)
        assertEquals(ANA_GRAPHS, dao.enrollment(ANA, GRAPHS))
        assertEquals(ANA_TREES_PAUSED_IN_V5, dao.enrollment(ANA, TREES))
        assertEquals(LUIS_GRAPHS, dao.enrollment(LUIS, GRAPHS))
        assertEquals(listOf(ANA_BFS, ANA_DFS), dao.masteredModules(ANA, GRAPHS))
        assertEquals(COURSE_COPY_JSON, migrated.courseCopyDao().loadJson(GRAPHS))
        assertEquals(DRAFT, migrated.courseDraftDao().find(DRAFT.id)?.toDomain())

        val reminder = migrated.courseReminderDao().reminder(ANA, GRAPHS)!!
        assertEquals(REMINDER_DUE_AT, reminder.nextDueAt)
        assertEquals(REMINDER_EDITED_AT, reminder.updatedAt)
        assertEquals(true, reminder.pending)

        // La tabla nueva nace vacía y acepta lecturas/escrituras tras la migración.
        assertNull(settingsDao.find(ANA))
        val settingsStore = RoomReminderSettingsStore(settingsDao, loggedInAs(ANA))
        assertEquals(ReminderSettings.DEFAULT, settingsStore.settings().first())
        assertEquals(true, settingsStore.setAlgorithm(ReminderAlgorithm.FSRS, PAUSED_AT))
        assertEquals(true, settingsStore.setTime(ReminderTime(7, 30), PAUSED_AT))
        assertEquals(
            ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(7, 30), PAUSED_AT),
            settingsStore.settings().first(),
        )
    }

    private suspend fun loggedInAs(userId: String) = InMemorySessionStore().also { it.save(sessionOf(userId)) }

    private fun createPopulatedV5Database() =
        createLegacyDatabase(context, TEST_DB_NAME, 5, V5_SCHEMA, V5_IDENTITY_HASH) { db ->
            listOf(ANA_GRAPHS, ANA_TREES_PAUSED_IN_V5, LUIS_GRAPHS).forEach(db::insertEnrollmentV5)
            listOf(ANA_BFS, ANA_DFS).forEach(db::insertMasteredModule)
            db.insertCourseCopy(GRAPHS, COURSE_COPY_JSON)
            db.insertCourseDraft(DRAFT.toEntity())
            db.insertReminderV5(ANA, GRAPHS, REMINDER_DUE_AT, REMINDER_EDITED_AT, pending = true)
            db.insertReminderV5(LUIS, GRAPHS, REMINDER_DUE_AT, REMINDER_EDITED_AT, pending = false)
        }

    private fun createPopulatedV4Database() =
        createLegacyDatabase(context, TEST_DB_NAME, 4, V4_SCHEMA, V4_IDENTITY_HASH) { db ->
            listOf(ANA_GRAPHS, ANA_TREES_PAUSED_IN_V4, LUIS_GRAPHS).forEach(db::insertEnrollmentV4)
            listOf(ANA_BFS, ANA_DFS).forEach(db::insertMasteredModule)
            db.insertCourseCopy(GRAPHS, COURSE_COPY_JSON)
            db.insertCourseDraft(DRAFT.toEntity())
            db.insertReminderV4(ANA, GRAPHS, REMINDER_DUE_AT)
            db.insertReminderV4(ANA, TREES, REMINDER_DUE_AT)
            db.insertReminderV4(LUIS, GRAPHS, REMINDER_DUE_AT)
        }

    private fun createPopulatedV3Database() =
        createLegacyDatabase(context, TEST_DB_NAME, 3, V3_SCHEMA, V3_IDENTITY_HASH) { db ->
            listOf(ANA_GRAPHS, ANA_TREES, LUIS_GRAPHS).forEach(db::insertEnrollment)
            listOf(ANA_BFS, ANA_DFS, ANA_AVL, LUIS_BFS).forEach(db::insertMasteredModule)
            db.insertCourseCopy(GRAPHS, COURSE_COPY_JSON)
            db.insertCourseDraft(DRAFT.toEntity())
        }

    private fun open(): ProgressDatabase = ProgressDatabase.create(context, TEST_DB_NAME).also { database = it }

    private fun reminderFor(enrollment: EnrollmentEntity) =
        CourseReminder(enrollment.courseId, enabled = true, state = ReminderState(REMINDER_DUE_AT), updatedAt = REMINDER_EDITED_AT)
            .toEntity(enrollment.userId)

    private companion object {
        const val TEST_DB_NAME = "progress-migration-test.db"
        const val ANA = "ana"
        const val LUIS = "luis"
        const val GRAPHS = "graphs"
        const val TREES = "trees"
        const val COURSE_COPY_JSON = """{"id":"graphs","title":"Grafos"}"""

        val ANA_GRAPHS = EnrollmentEntity(ANA, GRAPHS, Instant.parse("2026-11-25T10:15:30.123456789Z"), pending = true)
        val ANA_TREES = EnrollmentEntity(ANA, TREES, Instant.parse("2026-11-25T10:20:00.000000002Z"), pending = false)
        // Como estaba en v4: pausada, sin fecha de la pausa (esa columna no existía).
        val ANA_TREES_PAUSED_IN_V4 = ANA_TREES.copy(paused = true)
        val PAUSED_AT: Instant = Instant.parse("2026-12-20T12:00:00.000001Z")
        val ANA_TREES_PAUSED_IN_V5 = ANA_TREES.copy(paused = true, pausedUpdatedAt = PAUSED_AT, pausePending = true)
        val LUIS_TREES = EnrollmentEntity(LUIS, TREES, Instant.parse("2026-11-25T11:00:00.987654321Z"), pending = false)
        val LUIS_GRAPHS = EnrollmentEntity(LUIS, GRAPHS, Instant.parse("2026-11-25T12:00:00.111111111Z"), pending = true)

        val ANA_BFS = MasteredModuleEntity(ANA, GRAPHS, "bfs", Instant.parse("2026-11-26T08:00:00.000000001Z"), pending = true)
        val ANA_DFS = MasteredModuleEntity(ANA, GRAPHS, "dfs", Instant.parse("2026-11-26T09:30:00.999999999Z"), pending = false)
        val ANA_AVL = MasteredModuleEntity(ANA, TREES, "avl", Instant.parse("2026-11-26T10:00:00.500000000Z"), pending = true)
        val LUIS_BFS = MasteredModuleEntity(LUIS, GRAPHS, "bfs", Instant.parse("2026-11-26T11:11:11.111111111Z"), pending = false)

        val REMINDER_DUE_AT: Instant = Instant.parse("2026-12-20T09:00:00.123456789Z")

        val DRAFT = CourseDraft(
            id = "draft-1",
            userId = ANA,
            targetCourseId = GRAPHS,
            filePath = "course_drafts/draft-1.json",
            title = "Grafos v2",
            moduleCount = 5,
            status = DraftStatus.Accepted(
                CourseReport(warnings = listOf(CourseIssue("REMOVED_IDS", "/modules", "Aviso"))),
            ),
            updatedAt = Instant.parse("2026-11-27T19:30:00.555555555Z"),
        )
    }
}
