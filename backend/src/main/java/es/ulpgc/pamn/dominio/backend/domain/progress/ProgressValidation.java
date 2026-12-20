package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Valida la entrada en bruto de una petición (reglas 4, 7, 8 y 10 de {@code api-progreso.md}).
 * Función pura: sin estado, y la hora llega por parámetro. Un recordatorio fuera de rango hace fallar
 * la petición entera; lo demás que no vale se omite.
 */
public final class ProgressValidation {

    private ProgressValidation() {
    }

    /** Lo que sale de validar una sola inscripción: ella misma (si vale) y lo que se omitió. */
    private record Outcome(Optional<Enrollment> enrollment, List<SkippedEntry> skipped) {
    }

    public static Result<ValidatedProgress> validate(List<EnrollmentDraft> drafts, Instant now) {
        return validate(drafts, Optional.empty(), now);
    }

    public static Result<ValidatedProgress> validate(List<EnrollmentDraft> drafts,
            Optional<ReminderSettingsDraft> reminderSettings, Instant now) {
        List<Result<Outcome>> outcomes = drafts.stream()
                .map(draft -> reminderOf(draft, now).map(reminder -> validateOne(draft, reminder, now)))
                .toList();
        Result<Optional<ReminderSettings>> settings = settingsOf(reminderSettings, now);
        List<ValidationError> errors = Stream.concat(
                        outcomes.stream().flatMap(result -> result.fold(List::stream, outcome -> Stream.empty())),
                        settings.fold(List::stream, value -> Stream.empty()))
                .toList();
        return Result.validate(errors, () -> collect(
                outcomes.stream().flatMap(result -> result.fold(failure -> Stream.empty(), Stream::of)).toList(),
                settings.fold(failure -> Optional.empty(), Function.identity())));
    }

    private static ValidatedProgress collect(List<Outcome> outcomes, Optional<ReminderSettings> reminderSettings) {
        return new ValidatedProgress(
                outcomes.stream().flatMap(o -> o.enrollment().stream()).toList(),
                outcomes.stream().flatMap(o -> o.skipped().stream()).toList(),
                reminderSettings);
    }

    private static Result<Optional<ReminderSettings>> settingsOf(
            Optional<ReminderSettingsDraft> draft, Instant now) {
        return draft.map(settings -> ReminderSettings.from(settings, now).map(Optional::of))
                .orElseGet(() -> Result.success(Optional.empty()));
    }

    /** Se valida antes que el {@code courseId}: uno fuera de rango falla aunque su curso vaya a omitirse. */
    private static Result<Optional<CourseReminderSnapshot>> reminderOf(EnrollmentDraft draft, Instant now) {
        return draft.reminder()
                .map(reminder -> CourseReminderSnapshot.from(reminder, now).map(Optional::of))
                .orElseGet(() -> Result.success(Optional.empty()));
    }

    private static Outcome validateOne(
            EnrollmentDraft draft, Optional<CourseReminderSnapshot> reminder, Instant now) {
        Optional<UUID> courseId = parseUuid(draft.courseId());
        if (courseId.isEmpty()) {
            return new Outcome(Optional.empty(),
                    List.of(SkippedEntry.enrollment(draft.courseId(), ErrorCode.COURSE_NOT_FOUND)));
        }
        List<MasteredModule> modules = draft.mastered().stream()
                .filter(m -> !m.moduleId().isBlank())
                .map(m -> new MasteredModule(m.moduleId(), pastDate(m.masteredAt(), now)))
                .toList();
        List<SkippedEntry> skipped = draft.mastered().stream()
                .filter(m -> m.moduleId().isBlank())
                .map(m -> SkippedEntry.module(draft.courseId(), m.moduleId(), ErrorCode.REQUIRED))
                .toList();
        return new Outcome(
                Optional.of(new Enrollment(courseId.get(), pastDate(draft.enrolledAt(), now), modules,
                        draft.pause().map(pause -> EnrollmentPause.from(pause, now)),
                        reminder)), skipped);
    }

    /**
     * Regla de todas las fechas pasadas: una futura (reloj del móvil adelantado) se recorta a {@code now} y
     * después se trunca a microsegundos, la precisión de la base de datos; así nunca queda en el futuro.
     * Truncando aquí, la fusión compara lo mismo en memoria que en PostgreSQL, que si no redondearía.
     */
    static Instant pastDate(Instant date, Instant now) {
        return (date.isAfter(now) ? now : date).truncatedTo(ChronoUnit.MICROS);
    }

    /** Solo vale el formato canónico de 36 caracteres; {@code UUID.fromString} admite también atajos raros. */
    private static Optional<UUID> parseUuid(String text) {
        try {
            UUID parsed = UUID.fromString(text);
            return parsed.toString().equalsIgnoreCase(text) ? Optional.of(parsed) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
