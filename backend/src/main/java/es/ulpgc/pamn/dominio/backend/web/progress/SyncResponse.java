package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.annotation.JsonInclude;
import es.ulpgc.pamn.dominio.backend.application.progress.SyncResult;
import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderSnapshot;
import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPause;
import es.ulpgc.pamn.dominio.backend.domain.progress.MasteredModule;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettings;
import es.ulpgc.pamn.dominio.backend.domain.progress.SkippedEntry;

import java.util.List;

/**
 * El cuerpo de la respuesta 200 (api-progreso.md). Mapper de {@link SyncResult} a registros de solo datos:
 * no reordena nada, las listas salen en el orden en que llegan. {@code reminderSettings}, {@code pause} y
 * {@code reminder} se escriben siempre, como {@code null} si no hay.
 */
public record SyncResponse(List<EnrollmentResponse> enrollments, ReminderSettingsResponse reminderSettings,
        List<SkippedResponse> skipped) {

    public static SyncResponse from(SyncResult result) {
        return new SyncResponse(
                result.enrollments().stream().map(EnrollmentResponse::from).toList(),
                result.reminderSettings().map(ReminderSettingsResponse::from).orElse(null),
                result.skipped().stream().map(SkippedResponse::from).toList());
    }

    public record ReminderSettingsResponse(String algorithm, int hour, int minute, String updatedAt) {

        static ReminderSettingsResponse from(ReminderSettings settings) {
            return new ReminderSettingsResponse(
                    settings.algorithm().name(),
                    settings.hour(),
                    settings.minute(),
                    IsoInstants.format(settings.updatedAt()));
        }
    }

    public record EnrollmentResponse(String courseId, String enrolledAt, List<MasteredResponse> mastered,
                                     PauseResponse pause, ReminderResponse reminder) {

        static EnrollmentResponse from(Enrollment enrollment) {
            return new EnrollmentResponse(
                    enrollment.courseId().toString(),
                    IsoInstants.format(enrollment.enrolledAt()),
                    enrollment.mastered().stream().map(MasteredResponse::from).toList(),
                    enrollment.pause().map(PauseResponse::from).orElse(null),
                    enrollment.reminder().map(ReminderResponse::from).orElse(null));
        }
    }

    public record MasteredResponse(String moduleId, String masteredAt) {

        static MasteredResponse from(MasteredModule module) {
            return new MasteredResponse(module.moduleId(), IsoInstants.format(module.masteredAt()));
        }
    }

    public record PauseResponse(boolean paused, String updatedAt) {

        static PauseResponse from(EnrollmentPause pause) {
            return new PauseResponse(pause.paused(), IsoInstants.format(pause.updatedAt()));
        }
    }

    public record ReminderResponse(boolean enabled, String nextDueAt, String lastReviewedAt, int repetitions,
                                   int lapses, int intervalDays, double easeFactor, int leitnerBox,
                                   Double fsrsStability, Double fsrsDifficulty, String updatedAt) {

        static ReminderResponse from(CourseReminderSnapshot reminder) {
            return new ReminderResponse(
                    reminder.enabled(),
                    IsoInstants.format(reminder.nextDueAt()),
                    reminder.lastReviewedAt().map(IsoInstants::format).orElse(null),
                    reminder.repetitions(),
                    reminder.lapses(),
                    reminder.intervalDays(),
                    reminder.easeFactor(),
                    reminder.leitnerBox(),
                    reminder.fsrs().map(CourseReminderSnapshot.Fsrs::stability).orElse(null),
                    reminder.fsrs().map(CourseReminderSnapshot.Fsrs::difficulty).orElse(null),
                    IsoInstants.format(reminder.updatedAt()));
        }
    }

    /**
     * {@code SkippedEntry.moduleId} es un {@code Optional}, que Jackson no serializa bien sin un módulo extra:
     * aquí es un {@code String} que se omite (no se escribe como {@code null}) cuando no hay módulo.
     */
    public record SkippedResponse(String courseId, @JsonInclude(JsonInclude.Include.NON_NULL) String moduleId,
                                  String code) {

        static SkippedResponse from(SkippedEntry entry) {
            return new SkippedResponse(entry.courseId(), entry.moduleId().orElse(null), entry.code().name());
        }
    }
}
