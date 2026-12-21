package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.util.Optional;

/** Algoritmos de repetición espaciada admitidos en las preferencias de recordatorios del usuario. */
public enum ReminderAlgorithm {
    SM2,
    LEITNER,
    FSRS;

    /** Convierte el nombre exacto del contrato ({@code SM2}, {@code LEITNER}, {@code FSRS}); vacío si no existe. */
    public static Optional<ReminderAlgorithm> fromName(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        return switch (raw) {
            case "SM2" -> Optional.of(SM2);
            case "LEITNER" -> Optional.of(LEITNER);
            case "FSRS" -> Optional.of(FSRS);
            default -> Optional.empty();
        };
    }
}
