package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Fusiona el progreso guardado con el entrante (reglas 1, 2, 3, 9, 11 y 12 de {@code api-progreso.md}):
 * unión, gana la fecha más antigua y se quitan los repetidos; en pausa y recordatorio gana el más reciente.
 * Función pura: no modifica sus entradas.
 * El orden del resultado es el de primera aparición (primero lo guardado, luego lo nuevo).
 */
public final class ProgressMerge {

    /** Más reciente; a igual fecha, más repasos y fallos; a igualdad, activado. */
    private static final Comparator<CourseReminderSnapshot> REMINDER_PRECEDENCE =
            Comparator.comparing(CourseReminderSnapshot::updatedAt)
                    .thenComparingLong(reminder -> (long) reminder.repetitions() + reminder.lapses())
                    .thenComparing(CourseReminderSnapshot::enabled);

    /**
     * Orden total para {@link ReminderSettings}: más reciente; en empate exacto, clave natural
     * {@code (algorithm.name(), hour, minute)} tomando la mayor (algoritmo lexicográfico, hora y minuto numéricos).
     */
    private static final Comparator<ReminderSettings> SETTINGS_PRECEDENCE =
            Comparator.comparing(ReminderSettings::updatedAt)
                    .thenComparing(settings -> settings.algorithm().name())
                    .thenComparingInt(ReminderSettings::hour)
                    .thenComparingInt(ReminderSettings::minute);

    private ProgressMerge() {
    }

    public static List<Enrollment> merge(List<Enrollment> stored, List<Enrollment> incoming) {
        return Stream.concat(stored.stream(), incoming.stream())
                .map(ProgressMerge::withoutDuplicateModules)
                .collect(Collectors.toMap(Enrollment::courseId, Function.identity(),
                        ProgressMerge::combine, LinkedHashMap::new))
                .values().stream().toList();
    }

    /**
     * Fusión LWW determinista, conmutativa e idempotente de las preferencias de recordatorios (regla 13 de
     * {@code api-progreso.md}). {@code Optional.empty()} pierde frente a cualquier valor.
     */
    public static Optional<ReminderSettings> mergeReminderSettings(
            Optional<ReminderSettings> stored, Optional<ReminderSettings> incoming) {
        Objects.requireNonNull(stored, "stored");
        Objects.requireNonNull(incoming, "incoming");
        return latest(stored, incoming, (a, b) -> SETTINGS_PRECEDENCE.compare(b, a) > 0 ? b : a);
    }

    private static Enrollment combine(Enrollment a, Enrollment b) {
        return new Enrollment(a.courseId(), oldest(a.enrolledAt(), b.enrolledAt()),
                uniqueModules(Stream.concat(a.mastered().stream(), b.mastered().stream())),
                latest(a.pause(), b.pause(), ProgressMerge::latestPause),
                latest(a.reminder(), b.reminder(), ProgressMerge::latestReminder));
    }

    /** Ninguno pierde contra cualquiera; con los dos, decide {@code winner}. */
    private static <T> Optional<T> latest(Optional<T> a, Optional<T> b, BinaryOperator<T> winner) {
        return Stream.concat(a.stream(), b.stream()).reduce(winner);
    }

    private static EnrollmentPause latestPause(EnrollmentPause a, EnrollmentPause b) {
        int byDate = a.updatedAt().compareTo(b.updatedAt());
        if (byDate != 0) {
            return byDate > 0 ? a : b;
        }
        return new EnrollmentPause(a.paused() || b.paused(), a.updatedAt());
    }

    /** En un empate total gana {@code a}, el que ya estaba. */
    private static CourseReminderSnapshot latestReminder(CourseReminderSnapshot a, CourseReminderSnapshot b) {
        return REMINDER_PRECEDENCE.compare(b, a) > 0 ? b : a;
    }

    private static Enrollment withoutDuplicateModules(Enrollment enrollment) {
        return new Enrollment(enrollment.courseId(), enrollment.enrolledAt(),
                uniqueModules(enrollment.mastered().stream()), enrollment.pause(), enrollment.reminder());
    }

    private static List<MasteredModule> uniqueModules(Stream<MasteredModule> modules) {
        return modules
                .collect(Collectors.toMap(MasteredModule::moduleId, Function.identity(),
                        (a, b) -> new MasteredModule(a.moduleId(), oldest(a.masteredAt(), b.masteredAt())),
                        LinkedHashMap::new))
                .values().stream().toList();
    }

    private static Instant oldest(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
