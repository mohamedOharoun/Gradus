package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** El recordatorio de un curso y su memoria de repaso (SM-2, Leitner y FSRS). Siempre válido. */
public record CourseReminderSnapshot(
        boolean enabled,
        Instant nextDueAt,
        Optional<Instant> lastReviewedAt,
        int repetitions,
        int lapses,
        int intervalDays,
        double easeFactor,
        int leitnerBox,
        Optional<Fsrs> fsrs,
        Instant updatedAt) {

    /** La memoria FSRS: sus dos valores van siempre juntos. */
    public record Fsrs(double stability, double difficulty) {
    }

    public CourseReminderSnapshot {
        Objects.requireNonNull(nextDueAt, "nextDueAt");
        Objects.requireNonNull(lastReviewedAt, "lastReviewedAt");
        Objects.requireNonNull(fsrs, "fsrs");
        Objects.requireNonNull(updatedAt, "updatedAt");
        List<ValidationError> errors = ReminderRules.check(
                nextDueAt, repetitions, lapses, intervalDays, easeFactor, leitnerBox, fsrs);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(errors.toString());
        }
    }

    /**
     * Fechas: las pasadas se recortan a {@code now} y se truncan, como {@code enrolledAt}; {@code nextDueAt}
     * es futura por diseño y solo se trunca a microsegundos.
     */
    public static Result<CourseReminderSnapshot> from(CourseReminderDraft draft, Instant now) {
        Instant nextDueAt = draft.nextDueAt().truncatedTo(ChronoUnit.MICROS);
        Optional<Fsrs> fsrs = draft.fsrsStability()
                .flatMap(stability -> draft.fsrsDifficulty().map(difficulty -> new Fsrs(stability, difficulty)));
        boolean fsrsIsComplete = draft.fsrsStability().isPresent() == draft.fsrsDifficulty().isPresent();
        List<ValidationError> errors = Stream.concat(
                ReminderRules.rule(fsrsIsComplete,
                        "reminder.fsrsStability y reminder.fsrsDifficulty van los dos o ninguno.").stream(),
                ReminderRules.check(nextDueAt, draft.repetitions(), draft.lapses(), draft.intervalDays(),
                        draft.easeFactor(), draft.leitnerBox(), fsrs).stream()).toList();
        return Result.validate(errors, () -> new CourseReminderSnapshot(draft.enabled(), nextDueAt,
                draft.lastReviewedAt().map(date -> ProgressValidation.pastDate(date, now)), draft.repetitions(),
                draft.lapses(), draft.intervalDays(), draft.easeFactor(), draft.leitnerBox(), fsrs,
                ProgressValidation.pastDate(draft.updatedAt(), now)));
    }
}
