package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** La inscripción de un alumno en un curso, con sus módulos dominados, pausa y recordatorio. Ya validada. */
public record Enrollment(UUID courseId, Instant enrolledAt, List<MasteredModule> mastered,
        Optional<EnrollmentPause> pause, Optional<CourseReminderSnapshot> reminder) {

    public Enrollment {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(enrolledAt, "enrolledAt");
        mastered = List.copyOf(mastered);
        Objects.requireNonNull(pause, "pause");
        Objects.requireNonNull(reminder, "reminder");
    }
}
