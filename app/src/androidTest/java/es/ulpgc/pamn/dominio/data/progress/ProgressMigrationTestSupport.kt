package es.ulpgc.pamn.dominio.data.progress

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import es.ulpgc.pamn.dominio.data.publication.CourseDraftEntity
import kotlin.time.Instant

// Ayudas comunes de los tests de migración, sin añadir room-testing: el DDL exacto de los esquemas
// exportados en app/schemas/es.ulpgc.pamn.dominio.data.progress.ProgressDatabase/ y una base física
// antigua creada con SQLiteOpenHelper. Al abrirla con ProgressDatabase.create, Room ejecuta las
// migraciones y valida el esquema resultante.

// DDL exacto de 2.json.
internal val V2_SCHEMA: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `enrollments` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`enrolled_at` INTEGER NOT NULL, " +
        "`pending` INTEGER NOT NULL, " +
        "PRIMARY KEY(`user_id`, `course_id`))",
    "CREATE TABLE IF NOT EXISTS `mastered_modules` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`module_id` TEXT NOT NULL, " +
        "`mastered_at` INTEGER NOT NULL, " +
        "`pending` INTEGER NOT NULL, " +
        "PRIMARY KEY(`user_id`, `course_id`, `module_id`), " +
        "FOREIGN KEY(`user_id`, `course_id`) REFERENCES `enrollments`(`user_id`, `course_id`) " +
        "ON UPDATE NO ACTION ON DELETE NO ACTION )",
    "CREATE TABLE IF NOT EXISTS `course_copies` (" +
        "`course_id` TEXT NOT NULL, " +
        "`json` TEXT NOT NULL, " +
        "PRIMARY KEY(`course_id`))",
)
internal const val V2_IDENTITY_HASH = "d83a836c328e03cfa20d53f199de8140"

// DDL exacto de 3.json: el de 2.json más los borradores y su índice.
internal val V3_SCHEMA: List<String> = V2_SCHEMA + listOf(
    "CREATE TABLE IF NOT EXISTS `course_drafts` (" +
        "`id` TEXT NOT NULL, " +
        "`user_id` TEXT NOT NULL, " +
        "`target_course_id` TEXT, " +
        "`file_path` TEXT NOT NULL, " +
        "`title` TEXT NOT NULL, " +
        "`module_count` INTEGER, " +
        "`status_kind` TEXT NOT NULL, " +
        "`pending_action` TEXT, " +
        "`pending_notice` TEXT, " +
        "`rejection_kind` TEXT, " +
        "`report_json` TEXT, " +
        "`updated_at` INTEGER NOT NULL, " +
        "PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_course_drafts_user_id` ON `course_drafts` (`user_id`)",
)
internal const val V3_IDENTITY_HASH = "9c73c238cc6190562248740e59d5d2a7"

// DDL exacto de 4.json (pausa local `paused`, cascada en los módulos y tabla de recordatorios).
internal val V4_SCHEMA: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `enrollments` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`enrolled_at` INTEGER NOT NULL, " +
        "`pending` INTEGER NOT NULL, " +
        "`paused` INTEGER NOT NULL DEFAULT 0, " +
        "PRIMARY KEY(`user_id`, `course_id`))",
    "CREATE TABLE IF NOT EXISTS `mastered_modules` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`module_id` TEXT NOT NULL, " +
        "`mastered_at` INTEGER NOT NULL, " +
        "`pending` INTEGER NOT NULL, " +
        "PRIMARY KEY(`user_id`, `course_id`, `module_id`), " +
        "FOREIGN KEY(`user_id`, `course_id`) REFERENCES `enrollments`(`user_id`, `course_id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE TABLE IF NOT EXISTS `course_copies` (" +
        "`course_id` TEXT NOT NULL, " +
        "`json` TEXT NOT NULL, " +
        "PRIMARY KEY(`course_id`))",
    V3_SCHEMA[3],
    V3_SCHEMA[4],
    "CREATE TABLE IF NOT EXISTS `course_reminders` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`enabled` INTEGER NOT NULL, " +
        "`next_due_at` INTEGER NOT NULL, " +
        "`last_reviewed_at` INTEGER, " +
        "`repetitions` INTEGER NOT NULL, " +
        "`lapses` INTEGER NOT NULL, " +
        "`interval_days` INTEGER NOT NULL, " +
        "`ease_factor` REAL NOT NULL, " +
        "`leitner_box` INTEGER NOT NULL, " +
        "`fsrs_stability` REAL, " +
        "`fsrs_difficulty` REAL, " +
        "PRIMARY KEY(`user_id`, `course_id`), " +
        "FOREIGN KEY(`user_id`, `course_id`) REFERENCES `enrollments`(`user_id`, `course_id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )",
)
internal const val V4_IDENTITY_HASH = "dd052833b76452637de42998299bd9eb"

// DDL exacto de 5.json (pausa y recordatorios sincronizados con updated_at y pending).
internal val V5_SCHEMA: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `enrollments` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`enrolled_at` INTEGER NOT NULL, " +
        "`pending` INTEGER NOT NULL, " +
        "`paused` INTEGER NOT NULL DEFAULT 0, " +
        "`paused_updated_at` INTEGER, " +
        "`pause_pending` INTEGER NOT NULL DEFAULT 0, " +
        "PRIMARY KEY(`user_id`, `course_id`))",
    V4_SCHEMA[1],
    V4_SCHEMA[2],
    V4_SCHEMA[3],
    V4_SCHEMA[4],
    "CREATE TABLE IF NOT EXISTS `course_reminders` (" +
        "`user_id` TEXT NOT NULL, " +
        "`course_id` TEXT NOT NULL, " +
        "`enabled` INTEGER NOT NULL, " +
        "`next_due_at` INTEGER NOT NULL, " +
        "`last_reviewed_at` INTEGER, " +
        "`repetitions` INTEGER NOT NULL, " +
        "`lapses` INTEGER NOT NULL, " +
        "`interval_days` INTEGER NOT NULL, " +
        "`ease_factor` REAL NOT NULL, " +
        "`leitner_box` INTEGER NOT NULL, " +
        "`fsrs_stability` REAL, " +
        "`fsrs_difficulty` REAL, " +
        "`updated_at` INTEGER NOT NULL DEFAULT 0, " +
        "`pending` INTEGER NOT NULL DEFAULT 0, " +
        "PRIMARY KEY(`user_id`, `course_id`), " +
        "FOREIGN KEY(`user_id`, `course_id`) REFERENCES `enrollments`(`user_id`, `course_id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )",
)
internal const val V5_IDENTITY_HASH = "6850324a5ac834c1a7d58ded1c94bc40"

// Crea una base física en la versión dada con su esquema y el identityHash que Room espera, y deja
// que el test la rellene con SQL directo.
internal fun createLegacyDatabase(
    context: Context,
    name: String,
    version: Int,
    schema: List<String>,
    identityHash: String,
    populate: (SQLiteDatabase) -> Unit,
) {
    val helper = object : SQLiteOpenHelper(context, name, null, version) {
        override fun onCreate(db: SQLiteDatabase) {
            schema.forEach(db::execSQL)
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
    helper.use { populate(it.writableDatabase) }
}

private val legacyConverter = InstantConverter()

private fun Boolean.asSqlite(): Int = if (this) 1 else 0

// Antes de v4 no existe `paused`: se ignora el de la entidad (siempre false en estos tests).
internal fun SQLiteDatabase.insertEnrollment(enrollment: EnrollmentEntity) =
    execSQL(
        "INSERT INTO enrollments (user_id, course_id, enrolled_at, pending) VALUES (?, ?, ?, ?)",
        arrayOf<Any>(
            enrollment.userId,
            enrollment.courseId,
            legacyConverter.toEpochNanos(enrollment.enrolledAt),
            enrollment.pending.asSqlite(),
        ),
    )

internal fun SQLiteDatabase.insertMasteredModule(module: MasteredModuleEntity) =
    execSQL(
        "INSERT INTO mastered_modules (user_id, course_id, module_id, mastered_at, pending) VALUES (?, ?, ?, ?, ?)",
        arrayOf<Any>(
            module.userId,
            module.courseId,
            module.moduleId,
            legacyConverter.toEpochNanos(module.masteredAt),
            module.pending.asSqlite(),
        ),
    )

internal fun SQLiteDatabase.insertCourseCopy(courseId: String, json: String) =
    execSQL("INSERT INTO course_copies (course_id, json) VALUES (?, ?)", arrayOf<Any>(courseId, json))

// Solo existe desde v4: la columna `paused` (sin fecha ni pending de la pausa, que son de v5).
internal fun SQLiteDatabase.insertEnrollmentV4(enrollment: EnrollmentEntity) =
    execSQL(
        "INSERT INTO enrollments (user_id, course_id, enrolled_at, pending, paused) VALUES (?, ?, ?, ?, ?)",
        arrayOf<Any>(
            enrollment.userId,
            enrollment.courseId,
            legacyConverter.toEpochNanos(enrollment.enrolledAt),
            enrollment.pending.asSqlite(),
            enrollment.paused.asSqlite(),
        ),
    )

// Un recordatorio como era en v4: sin updated_at ni pending (SQL directo, sin FSRS).
internal fun SQLiteDatabase.insertReminderV4(userId: String, courseId: String, nextDueAt: Instant) =
    execSQL(
        "INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, last_reviewed_at, " +
            "repetitions, lapses, interval_days, ease_factor, leitner_box, fsrs_stability, fsrs_difficulty) " +
            "VALUES (?, ?, 1, ?, NULL, 2, 1, 6, 2.5, 1, NULL, NULL)",
        arrayOf<Any>(userId, courseId, legacyConverter.toEpochNanos(nextDueAt)),
    )

// Inscripción en v5: incluye paused_updated_at y pause_pending.
internal fun SQLiteDatabase.insertEnrollmentV5(enrollment: EnrollmentEntity) =
    execSQL(
        "INSERT INTO enrollments (user_id, course_id, enrolled_at, pending, paused, paused_updated_at, pause_pending) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>(
            enrollment.userId,
            enrollment.courseId,
            legacyConverter.toEpochNanos(enrollment.enrolledAt),
            enrollment.pending.asSqlite(),
            enrollment.paused.asSqlite(),
            enrollment.pausedUpdatedAt?.let(legacyConverter::toEpochNanos),
            enrollment.pausePending.asSqlite(),
        ),
    )

// Recordatorio en v5: incluye updated_at y pending.
internal fun SQLiteDatabase.insertReminderV5(
    userId: String,
    courseId: String,
    nextDueAt: Instant,
    updatedAt: Instant,
    pending: Boolean,
) = execSQL(
    "INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, last_reviewed_at, " +
        "repetitions, lapses, interval_days, ease_factor, leitner_box, fsrs_stability, fsrs_difficulty, " +
        "updated_at, pending) VALUES (?, ?, 1, ?, NULL, 2, 1, 6, 2.5, 1, NULL, NULL, ?, ?)",
    arrayOf<Any>(
        userId,
        courseId,
        legacyConverter.toEpochNanos(nextDueAt),
        legacyConverter.toEpochNanos(updatedAt),
        pending.asSqlite(),
    ),
)

// Solo existe desde v3.
internal fun SQLiteDatabase.insertCourseDraft(draft: CourseDraftEntity) =
    execSQL(
        "INSERT INTO course_drafts (id, user_id, target_course_id, file_path, title, module_count, " +
            "status_kind, pending_action, pending_notice, rejection_kind, report_json, updated_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>(
            draft.id,
            draft.userId,
            draft.targetCourseId,
            draft.filePath,
            draft.title,
            draft.moduleCount,
            draft.statusKind,
            draft.pendingAction,
            draft.pendingNotice,
            draft.rejectionKind,
            draft.reportJson,
            legacyConverter.toEpochNanos(draft.updatedAt),
        ),
    )

// ¿Existe el índice en la tabla?
internal fun ProgressDatabase.hasIndex(table: String, index: String): Boolean =
    openHelper.readableDatabase.query("PRAGMA index_list(`$table`)").use { cursor ->
        val nameColumn = cursor.getColumnIndexOrThrow("name")
        while (cursor.moveToNext()) {
            if (cursor.getString(nameColumn) == index) return true
        }
        false
    }
