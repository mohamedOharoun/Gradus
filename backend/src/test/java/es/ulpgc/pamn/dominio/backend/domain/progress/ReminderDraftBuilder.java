package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Optional;

/** Datos de test (patrón Builder): un recordatorio válido del que cada test cambia solo lo que prueba. */
public final class ReminderDraftBuilder {

    public static final Instant REVIEWED = Instant.parse("2026-11-20T10:00:00Z");
    public static final Instant NEXT_DUE = Instant.parse("2026-12-30T09:00:00Z");

    private boolean enabled = true;
    private Instant nextDueAt = NEXT_DUE;
    private Instant lastReviewedAt = REVIEWED;
    private int repetitions = 1;
    private int lapses = 0;
    private int intervalDays = 6;
    private double easeFactor = 2.5;
    private int leitnerBox = 1;
    private Double fsrsStability;
    private Double fsrsDifficulty;
    private Instant updatedAt = REVIEWED;

    public static ReminderDraftBuilder aReminder() {
        return new ReminderDraftBuilder();
    }

    public ReminderDraftBuilder enabled(boolean value) {
        enabled = value;
        return this;
    }

    public ReminderDraftBuilder nextDueAt(Instant value) {
        nextDueAt = value;
        return this;
    }

    public ReminderDraftBuilder lastReviewedAt(Instant value) {
        lastReviewedAt = value;
        return this;
    }

    public ReminderDraftBuilder repetitions(int value) {
        repetitions = value;
        return this;
    }

    public ReminderDraftBuilder lapses(int value) {
        lapses = value;
        return this;
    }

    public ReminderDraftBuilder intervalDays(int value) {
        intervalDays = value;
        return this;
    }

    public ReminderDraftBuilder easeFactor(double value) {
        easeFactor = value;
        return this;
    }

    public ReminderDraftBuilder leitnerBox(int value) {
        leitnerBox = value;
        return this;
    }

    public ReminderDraftBuilder fsrs(Double stability, Double difficulty) {
        fsrsStability = stability;
        fsrsDifficulty = difficulty;
        return this;
    }

    public ReminderDraftBuilder updatedAt(Instant value) {
        updatedAt = value;
        return this;
    }

    public CourseReminderDraft draft() {
        return new CourseReminderDraft(enabled, nextDueAt, Optional.ofNullable(lastReviewedAt), repetitions,
                lapses, intervalDays, easeFactor, leitnerBox, Optional.ofNullable(fsrsStability),
                Optional.ofNullable(fsrsDifficulty), updatedAt);
    }
}
