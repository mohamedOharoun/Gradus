package es.ulpgc.pamn.dominio.data.progress

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.publication.CourseDraft
import es.ulpgc.pamn.dominio.course.publication.CourseIssue
import es.ulpgc.pamn.dominio.course.publication.CourseReport
import es.ulpgc.pamn.dominio.course.publication.DraftStatus
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import es.ulpgc.pamn.dominio.data.publication.toDomain
import es.ulpgc.pamn.dominio.data.publication.toEntity
import es.ulpgc.pamn.dominio.data.reminder.toEntity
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

// Prueba las migraciones reales sobre una base física (ProgressMigrationTestSupport): crea el esquema
// exacto de una versión antigua, inserta datos, abre la base con ProgressDatabase.create (que dispara
// las migraciones y la validación de esquema de Room) y comprueba que todos los datos se conservan.
// v2 -> v4 encadena MIGRATION_2_3 y MIGRATION_3_4; v3 -> v4 prueba MIGRATION_3_4 y su cascada.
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
    fun migrates_v2_to_v4_preserving_existing_data_with_drafts_and_unpaused_enrollments() = runTest {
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
    fun migrates_v3_to_v4_preserving_enrollments_mastered_copies_and_drafts() = runTest {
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
    fun after_migrating_v3_to_v4_deleting_an_enrollment_cascades_only_to_its_own_rows() = runTest {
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

    private fun createPopulatedV3Database() =
        createLegacyDatabase(context, TEST_DB_NAME, 3, V3_SCHEMA, V3_IDENTITY_HASH) { db ->
            listOf(ANA_GRAPHS, ANA_TREES, LUIS_GRAPHS).forEach(db::insertEnrollment)
            listOf(ANA_BFS, ANA_DFS, ANA_AVL, LUIS_BFS).forEach(db::insertMasteredModule)
            db.insertCourseCopy(GRAPHS, COURSE_COPY_JSON)
            db.insertCourseDraft(DRAFT.toEntity())
        }

    private fun open(): ProgressDatabase = ProgressDatabase.create(context, TEST_DB_NAME).also { database = it }

    private fun reminderFor(enrollment: EnrollmentEntity) =
        CourseReminder(enrollment.courseId, enabled = true, state = ReminderState(REMINDER_DUE_AT))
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
