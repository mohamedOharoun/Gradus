package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Preferencias globales de recordatorios de un usuario (algoritmo de repaso y hora del aviso diario).
 * Value Object siempre válido: tanto la factoría {@link #from} como el constructor garantizan los rangos
 * del contrato ({@code hour} 0..23, {@code minute} 0..59) y los mismos {@code CHECK} de la migración 011.
 */
public record ReminderSettings(ReminderAlgorithm algorithm, int hour, int minute, Instant updatedAt) {

    private static final int MIN_HOUR = 0;
    private static final int MAX_HOUR = 23;
    private static final int MIN_MINUTE = 0;
    private static final int MAX_MINUTE = 59;

    public ReminderSettings {
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (hour < MIN_HOUR || hour > MAX_HOUR) {
            throw new IllegalArgumentException("hour debe estar entre 0 y 23: " + hour);
        }
        if (minute < MIN_MINUTE || minute > MAX_MINUTE) {
            throw new IllegalArgumentException("minute debe estar entre 0 y 59: " + minute);
        }
    }

    /**
     * Valida el borrador y normaliza {@code updatedAt} (recorte a {@code now} y truncado a microsegundos)
     * reutilizando {@link ReminderRules#rule} y {@link ProgressValidation#pastDate}.
     */
    public static Result<ReminderSettings> from(ReminderSettingsDraft draft, Instant now) {
        Objects.requireNonNull(draft, "draft");
        Objects.requireNonNull(now, "now");
        Optional<ReminderAlgorithm> algorithm = ReminderAlgorithm.fromName(draft.algorithm());
        List<ValidationError> errors = Stream.of(
                        ReminderRules.rule(algorithm.isPresent(),
                                "reminderSettings.algorithm debe ser SM2, LEITNER o FSRS."),
                        ReminderRules.rule(draft.hour() >= MIN_HOUR && draft.hour() <= MAX_HOUR,
                                "reminderSettings.hour debe estar entre 0 y 23."),
                        ReminderRules.rule(draft.minute() >= MIN_MINUTE && draft.minute() <= MAX_MINUTE,
                                "reminderSettings.minute debe estar entre 0 y 59."))
                .flatMap(Optional::stream)
                .toList();
        return Result.validate(errors, () -> new ReminderSettings(
                algorithm.orElseThrow(),
                draft.hour(),
                draft.minute(),
                ProgressValidation.pastDate(draft.updatedAt(), now)));
    }
}
