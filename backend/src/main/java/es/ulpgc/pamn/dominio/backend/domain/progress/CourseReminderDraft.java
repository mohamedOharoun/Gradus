package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Un recordatorio tal como llega en la petición: ni los rangos ni las fechas están comprobados. */
public record CourseReminderDraft(
        boolean enabled,
        Instant nextDueAt,
        Optional<Instant> lastReviewedAt,
        int repetitions,
        int lapses,
        int intervalDays,
        double easeFactor,
        int leitnerBox,
        Optional<Double> fsrsStability,
        Optional<Double> fsrsDifficulty,
        Instant updatedAt) {

    public CourseReminderDraft {
        Objects.requireNonNull(nextDueAt, "nextDueAt");
        Objects.requireNonNull(lastReviewedAt, "lastReviewedAt");
        Objects.requireNonNull(fsrsStability, "fsrsStability");
        Objects.requireNonNull(fsrsDifficulty, "fsrsDifficulty");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
