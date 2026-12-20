package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rangos de un recordatorio (regla 10 de {@code api-progreso.md}, los mismos que los {@code CHECK} de la
 * migración 010). Los usan la validación de la petición y el constructor de {@link CourseReminderSnapshot}.
 */
final class ReminderRules {

    private static final Instant FIRST_DATE = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant AFTER_LAST_DATE = Instant.parse("+10000-01-01T00:00:00Z");

    private ReminderRules() {
    }

    static List<ValidationError> check(Instant nextDueAt, int repetitions, int lapses, int intervalDays,
            double easeFactor, int leitnerBox, Optional<CourseReminderSnapshot.Fsrs> fsrs) {
        return Stream.of(
                        rule(!nextDueAt.isBefore(FIRST_DATE) && nextDueAt.isBefore(AFTER_LAST_DATE),
                                "reminder.nextDueAt debe estar entre los años 0001 y 9999."),
                        rule(repetitions >= 0, "reminder.repetitions no puede ser negativo."),
                        rule(lapses >= 0, "reminder.lapses no puede ser negativo."),
                        rule(intervalDays >= 1 && intervalDays <= 36_500,
                                "reminder.intervalDays debe estar entre 1 y 36500."),
                        rule(Double.isFinite(easeFactor) && easeFactor >= 1.3,
                                "reminder.easeFactor debe ser un número finito desde 1.3."),
                        rule(leitnerBox >= 0 && leitnerBox <= 4, "reminder.leitnerBox debe estar entre 0 y 4."),
                        rule(fsrs.map(memory -> Double.isFinite(memory.stability()) && memory.stability() >= 0.01)
                                .orElse(true), "reminder.fsrsStability debe ser un número finito desde 0.01."),
                        rule(fsrs.map(memory -> memory.difficulty() >= 1.0 && memory.difficulty() <= 10.0)
                                .orElse(true), "reminder.fsrsDifficulty debe estar entre 1.0 y 10.0."))
                .flatMap(Optional::stream)
                .toList();
    }

    /** El error de la regla incumplida, o nada si se cumple. */
    static Optional<ValidationError> rule(boolean holds, String message) {
        return holds ? Optional.empty()
                : Optional.of(new ValidationError("body", ErrorCode.MALFORMED_BODY, message));
    }
}
