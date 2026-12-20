package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Una inscripción tal como llega en la petición: el {@code courseId} es texto y aún no está validado. */
public record EnrollmentDraft(String courseId, Instant enrolledAt, List<MasteredModuleDraft> mastered,
        Optional<EnrollmentPauseDraft> pause, Optional<CourseReminderDraft> reminder) {

    public EnrollmentDraft {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(enrolledAt, "enrolledAt");
        mastered = List.copyOf(mastered);
        Objects.requireNonNull(pause, "pause");
        Objects.requireNonNull(reminder, "reminder");
    }
}
