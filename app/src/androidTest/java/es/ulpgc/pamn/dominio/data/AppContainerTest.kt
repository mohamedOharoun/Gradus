package es.ulpgc.pamn.dominio.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import es.ulpgc.pamn.dominio.data.course.CourseCopyLauncher
import es.ulpgc.pamn.dominio.data.progress.WorkSyncRequester
import es.ulpgc.pamn.dominio.data.publication.CourseDraftFiles
import es.ulpgc.pamn.dominio.data.publication.RoomCourseDraftStore
import es.ulpgc.pamn.dominio.data.publication.UserDraftsCleaner
import es.ulpgc.pamn.dominio.data.publication.WorkUploadRequester
import es.ulpgc.pamn.dominio.data.reminder.PracticeRecordLauncher
import es.ulpgc.pamn.dominio.data.reminder.ReminderSyncLauncher
import es.ulpgc.pamn.dominio.data.reminder.RoomReminderSettingsStore
import es.ulpgc.pamn.dominio.data.reminder.RoomReminderStore
import es.ulpgc.pamn.dominio.data.reminder.UserRemindersCleaner
import es.ulpgc.pamn.dominio.data.session.SessionMonitor
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// En los tests instrumentados GradusApplication ya ha llamado a AppContainer.init.
// Esto crea el RoomDatabase real, pero Room no abre el fichero hasta la primera consulta
// (build() solo configura), así que el test no toca ningún dato.
// Con la sesión pasa igual: DataStore no lee ni escribe hasta que alguien pide o guarda la sesión.
// Estos tests NUNCA leen ni guardan la sesión de AppContainer: es la real de la app instalada.
@RunWith(AndroidJUnit4::class)
class AppContainerTest {

    // Lo que la arquitectura pide conservar al mergear: si fueran dos objetos, inscribirse no
    // abriría nada.
    @Test
    fun progress_store_and_enrollment_store_are_the_same_object() {
        assertSame(AppContainer.progressStore, AppContainer.enrollmentStore)
    }

    // 11c + salida unificada: la sesión pasa por un único SessionMonitor sobre DataStoreSessionStore.
    @Test
    fun session_store_and_session_sign_out_are_the_same_session_monitor() {
        assertTrue(AppContainer.sessionStore is SessionMonitor)
        assertSame(AppContainer.sessionStore, AppContainer.sessionSignOut)
    }

    // DataStore no admite dos activos sobre el mismo fichero: tiene que ser un solo objeto.
    @Test
    fun session_store_is_a_single_instance() {
        assertSame(AppContainer.sessionStore, AppContainer.sessionStore)
    }

    // El Flow que usa el arranque sale del mismo SessionMonitor (y DataStore) que ve el resto de la app.
    @Test
    fun session_updates_come_from_the_same_monitor_as_the_session_store() {
        val monitor = AppContainer.sessionStore as SessionMonitor
        assertSame(monitor.updates, AppContainer.sessionUpdates)
    }

    // 13b: la sincronización pasa por WorkManager y es una sola instancia en la app.
    @Test
    fun progress_sync_is_work_sync_requester_single_instance() {
        assertTrue(AppContainer.progressSync is WorkSyncRequester)
        assertSame(AppContainer.progressSync, AppContainer.progressSync)
    }

    // El caso de uso que ejecuta el Worker sale del mismo ProgressModule.
    @Test
    fun session_progress_sync_is_a_single_instance() {
        assertSame(AppContainer.sessionProgressSync, AppContainer.sessionProgressSync)
    }

    // B4: el caso de uso de baja sale del mismo ProgressModule y es una sola instancia.
    @Test
    fun unenroll_from_course_is_a_single_instance() {
        assertSame(AppContainer.unenrollFromCourse, AppContainer.unenrollFromCourse)
    }

    // 12b-1: el catálogo envuelve Room (copia local) y caché en memoria en una sola instancia.
    @Test
    fun course_gateway_is_a_single_instance() {
        assertSame(AppContainer.courseGateway, AppContainer.courseGateway)
    }

    // 12b-2: la precarga de cursos al inscribirse corre en appScope y es una sola instancia.
    @Test
    fun course_copy_is_course_copy_launcher_single_instance() {
        assertTrue(AppContainer.courseCopy is CourseCopyLauncher)
        assertSame(AppContainer.courseCopy, AppContainer.courseCopy)
    }

    // Las notas con cámara (GradusDatabase separada) y los ajustes también son instancias únicas.
    @Test
    fun notes_store_and_settings_store_are_single_instances() {
        assertSame(AppContainer.notesStore, AppContainer.notesStore)
        assertSame(AppContainer.settingsStore, AppContainer.settingsStore)
    }

    // Subida de cursos (3b): pasarela HTTP, almacén Room, ficheros privados, WorkManager,
    // coordinador puro y limpiador de cuenta son instancias únicas con su implementación real.
    @Test
    fun course_publication_gateway_is_a_single_instance() {
        assertSame(AppContainer.coursePublicationGateway, AppContainer.coursePublicationGateway)
    }

    @Test
    fun course_draft_store_is_room_course_draft_store_single_instance() {
        assertTrue(AppContainer.courseDraftStore is RoomCourseDraftStore)
        assertSame(AppContainer.courseDraftStore, AppContainer.courseDraftStore)
    }

    @Test
    fun course_draft_files_is_course_draft_files_single_instance() {
        assertTrue(AppContainer.courseDraftFiles is CourseDraftFiles)
        assertSame(AppContainer.courseDraftFiles, AppContainer.courseDraftFiles)
    }

    @Test
    fun course_upload_requester_is_work_upload_requester_single_instance() {
        assertTrue(AppContainer.courseUploadRequester is WorkUploadRequester)
        assertSame(AppContainer.courseUploadRequester, AppContainer.courseUploadRequester)
    }

    @Test
    fun process_course_draft_is_a_single_instance() {
        assertSame(AppContainer.processCourseDraft, AppContainer.processCourseDraft)
    }

    @Test
    fun clear_user_drafts_is_user_drafts_cleaner_single_instance() {
        assertTrue(AppContainer.clearUserDrafts is UserDraftsCleaner)
        assertSame(AppContainer.clearUserDrafts, AppContainer.clearUserDrafts)
    }

    // Recordatorios (recordatorios.md, 4b): salen de un solo ReminderModule. Solo se comparan
    // referencias; no se llama a ningún método porque la base y la sesión son las reales.
    @Test
    fun reminder_store_is_room_reminder_store_single_instance() {
        assertTrue(AppContainer.reminderStore is RoomReminderStore)
        assertSame(AppContainer.reminderStore, AppContainer.reminderStore)
    }

    @Test
    fun reminder_settings_store_is_room_reminder_settings_store_single_instance() {
        assertTrue(AppContainer.reminderSettingsStore is RoomReminderSettingsStore)
        assertSame(AppContainer.reminderSettingsStore, AppContainer.reminderSettingsStore)
    }

    // La pausa es la del progreso: el mismo almacén Room que las inscripciones.
    @Test
    fun course_pause_store_is_the_progress_store() {
        assertSame(AppContainer.progressStore, AppContainer.coursePauseStore)
    }

    // Su Mutex solo evita alarmas viejas si la instancia es única.
    @Test
    fun sync_reminder_schedule_is_a_single_instance() {
        assertSame(AppContainer.syncReminderSchedule, AppContainer.syncReminderSchedule)
    }

    @Test
    fun reminder_use_cases_are_single_instances() {
        assertSame(AppContainer.toggleCourseReminder, AppContainer.toggleCourseReminder)
        assertSame(AppContainer.recordCoursePractice, AppContainer.recordCoursePractice)
        assertSame(AppContainer.changeReminderAlgorithm, AppContainer.changeReminderAlgorithm)
        assertSame(AppContainer.changeReminderTime, AppContainer.changeReminderTime)
        assertSame(AppContainer.toggleCoursePause, AppContainer.toggleCoursePause)
        assertSame(AppContainer.notifyDueReminders, AppContainer.notifyDueReminders)
    }

    @Test
    fun clear_user_reminders_is_user_reminders_cleaner_single_instance() {
        assertTrue(AppContainer.clearUserReminders is UserRemindersCleaner)
        assertSame(AppContainer.clearUserReminders, AppContainer.clearUserReminders)
    }

    @Test
    fun reminder_sync_is_reminder_sync_launcher_single_instance() {
        assertTrue(AppContainer.reminderSync is ReminderSyncLauncher)
        assertSame(AppContainer.reminderSync, AppContainer.reminderSync)
    }

    @Test
    fun practice_recorder_is_practice_record_launcher_single_instance() {
        assertTrue(AppContainer.practiceRecorder is PracticeRecordLauncher)
        assertSame(AppContainer.practiceRecorder, AppContainer.practiceRecorder)
    }

    // Reminders sync (paso 5b): el ReminderModule del contenedor recibe `progressSync.requestSync()` como
    // disparador. No se ejecuta ningún caso de uso (la base y la sesión son las reales): se lee, por
    // reflexión, el disparador que cada uno guardó, se llama, y se comprueba que WorkManager encola un
    // trabajo NUEVO de sincronización (REPLACE le da un id nuevo). Después se cancela ese trabajo.
    @Test
    fun toggle_course_reminder_is_wired_to_the_progress_sync_requester() =
        assertWiredToProgressSync(AppContainer.toggleCourseReminder)

    @Test
    fun record_course_practice_is_wired_to_the_progress_sync_requester() =
        assertWiredToProgressSync(AppContainer.recordCoursePractice)

    @Test
    fun change_reminder_algorithm_is_wired_to_the_progress_sync_requester() =
        assertWiredToProgressSync(AppContainer.changeReminderAlgorithm)

    @Test
    fun change_reminder_time_is_wired_to_the_progress_sync_requester() =
        assertWiredToProgressSync(AppContainer.changeReminderTime)

    @Test
    fun toggle_course_pause_is_wired_to_the_progress_sync_requester() =
        assertWiredToProgressSync(AppContainer.toggleCoursePause)

    private fun assertWiredToProgressSync(useCase: Any) {
        val workManager = WorkManager.getInstance(ApplicationProvider.getApplicationContext())
        val before = syncWorkIds(workManager)
        val trigger = useCase.javaClass.getDeclaredField("progressSync")
            .apply { isAccessible = true }
            .get(useCase) as ProgressSyncTrigger
        try {
            trigger.requestSync()

            assertTrue("requestSync() no encoló ningún trabajo nuevo", (syncWorkIds(workManager) - before).isNotEmpty())
        } finally {
            workManager.cancelUniqueWork(WorkSyncRequester.WORK_NAME).result.get()
        }
    }

    private fun syncWorkIds(workManager: WorkManager) =
        workManager.getWorkInfosForUniqueWork(WorkSyncRequester.WORK_NAME).get().map { it.id }.toSet()
}
