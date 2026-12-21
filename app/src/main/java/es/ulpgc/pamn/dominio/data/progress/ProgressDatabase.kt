package es.ulpgc.pamn.dominio.data.progress

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import es.ulpgc.pamn.dominio.data.course.CourseCopyDao
import es.ulpgc.pamn.dominio.data.course.CourseCopyEntity
import es.ulpgc.pamn.dominio.data.publication.CourseDraftDao
import es.ulpgc.pamn.dominio.data.publication.CourseDraftEntity
import es.ulpgc.pamn.dominio.data.reminder.CourseReminderDao
import es.ulpgc.pamn.dominio.data.reminder.CourseReminderEntity
import es.ulpgc.pamn.dominio.data.reminder.UserReminderSettingsDao
import es.ulpgc.pamn.dominio.data.reminder.UserReminderSettingsEntity

// La base de datos local de progreso, copias de cursos, borradores de publicación y recordatorios
// de cursos (Room sobre SQLite).
// Esquemas congelados y exportados en app/schemas/ sin borrado destructivo: cada incremento de
// versión exige su Migration explícita.
@Database(
    entities = [
        EnrollmentEntity::class,
        MasteredModuleEntity::class,
        CourseCopyEntity::class,
        CourseDraftEntity::class,
        CourseReminderEntity::class,
        UserReminderSettingsEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(InstantConverter::class)
abstract class ProgressDatabase : RoomDatabase() {

    abstract fun progressDao(): ProgressDao

    abstract fun courseCopyDao(): CourseCopyDao

    abstract fun courseDraftDao(): CourseDraftDao

    abstract fun courseReminderDao(): CourseReminderDao

    abstract fun userReminderSettingsDao(): UserReminderSettingsDao

    companion object {
        const val DATABASE_NAME = "gradus-progress.db"

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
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
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_course_drafts_user_id` " +
                        "ON `course_drafts` (`user_id`)",
                )
            }
        }

        // v4 («Pausar curso» y recordatorios). Room la ejecuta dentro de una transacción y activa las
        // claves foráneas después; por eso no se usa PRAGMA foreign_keys (dentro de una transacción
        // no tendría efecto). El SQL coincide con los createSql de 4.json.
        // 1. paused con DEFAULT 0: las inscripciones existentes quedan sin pausar.
        // 2. SQLite no permite cambiar una clave foránea con ALTER TABLE: se crea la tabla nueva con
        //    ON DELETE CASCADE, se copian las filas nombrando las columnas, se borra la vieja y se
        //    renombra la nueva.
        // 3. La tabla nueva de recordatorios.
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `enrollments` ADD COLUMN `paused` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    "CREATE TABLE `mastered_modules_new` (" +
                        "`user_id` TEXT NOT NULL, " +
                        "`course_id` TEXT NOT NULL, " +
                        "`module_id` TEXT NOT NULL, " +
                        "`mastered_at` INTEGER NOT NULL, " +
                        "`pending` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`user_id`, `course_id`, `module_id`), " +
                        "FOREIGN KEY(`user_id`, `course_id`) REFERENCES `enrollments`(`user_id`, `course_id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "INSERT INTO `mastered_modules_new` " +
                        "(`user_id`, `course_id`, `module_id`, `mastered_at`, `pending`) " +
                        "SELECT `user_id`, `course_id`, `module_id`, `mastered_at`, `pending` " +
                        "FROM `mastered_modules`",
                )
                db.execSQL("DROP TABLE `mastered_modules`")
                db.execSQL("ALTER TABLE `mastered_modules_new` RENAME TO `mastered_modules`")

                db.execSQL(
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
            }
        }

        // v5 (sincronización de pausa y recordatorios, D4): solo 4 ALTER TABLE ADD COLUMN, sin backfill
        // ni borrado de columnas (SQLite 3.22 de Android 10 no tiene DROP COLUMN). El SQL coincide con
        // los createSql de 5.json.
        // - paused_updated_at nulo = «sin pausa guardada»: el `paused` viejo de v4 se ignora (la pausa
        //   local de v4 no tenía fecha, así que se pierde; es lo aceptado).
        // - Los recordatorios de v4 quedan con updated_at = 0 y pending = 0: pierden contra cualquier
        //   copia del servidor y no se suben hasta que el estudiante los edite.
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `enrollments` ADD COLUMN `paused_updated_at` INTEGER")
                db.execSQL("ALTER TABLE `enrollments` ADD COLUMN `pause_pending` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `course_reminders` ADD COLUMN `updated_at` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `course_reminders` ADD COLUMN `pending` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // v6 (sincronización de preferencias de recordatorios por cuenta, D3): tabla nueva sin
        // clave foránea a enrollments porque el usuario puede configurar sus preferencias antes de
        // inscribirse en ningún curso. El SQL coincide con createSql de 6.json.
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_reminder_settings` (" +
                        "`user_id` TEXT NOT NULL, " +
                        "`algorithm` TEXT NOT NULL, " +
                        "`hour` INTEGER NOT NULL, " +
                        "`minute` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL, " +
                        "`pending` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`user_id`))",
                )
            }
        }

        // Método fábrica (factory method). Los tests pasan otro nombre para no tocar la base real.
        fun create(context: Context, name: String = DATABASE_NAME): ProgressDatabase =
            Room.databaseBuilder(context.applicationContext, ProgressDatabase::class.java, name)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
    }
}
