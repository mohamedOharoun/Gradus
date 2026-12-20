package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;
import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderDraft;

import java.time.Instant;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.web.progress.SyncRequestJson.nullable;
import static es.ulpgc.pamn.dominio.backend.web.progress.SyncRequestJson.required;

/**
 * El objeto {@code reminder} → {@link CourseReminderDraft}. Todas sus claves son obligatorias. Aquí solo se
 * comprueban los tipos; los rangos los comprueba el dominio. Los campos se leen en tres grupos para no
 * anidar once pasos.
 */
final class ReminderRequestJson {

    private record Dates(Instant nextDueAt, Optional<Instant> lastReviewedAt, Instant updatedAt) {
    }

    private record Counters(int repetitions, int lapses, int intervalDays, double easeFactor, int leitnerBox) {
    }

    private record Fsrs(Optional<Double> stability, Optional<Double> difficulty) {
    }

    private ReminderRequestJson() {
    }

    static Optional<CourseReminderDraft> reminder(JsonNode node) {
        if (!node.isObject()) {
            return Optional.empty();
        }
        return required(node, "enabled", SyncRequestJson::flag).flatMap(enabled ->
                dates(node).flatMap(dates ->
                        counters(node).flatMap(counters ->
                                fsrs(node).map(fsrs -> new CourseReminderDraft(enabled, dates.nextDueAt(),
                                        dates.lastReviewedAt(), counters.repetitions(), counters.lapses(),
                                        counters.intervalDays(), counters.easeFactor(), counters.leitnerBox(),
                                        fsrs.stability(), fsrs.difficulty(), dates.updatedAt())))));
    }

    private static Optional<Dates> dates(JsonNode node) {
        return required(node, "nextDueAt", SyncRequestJson::instant).flatMap(nextDueAt ->
                nullable(node, "lastReviewedAt", SyncRequestJson::instant, lastReviewedAt ->
                        required(node, "updatedAt", SyncRequestJson::instant)
                                .map(updatedAt -> new Dates(nextDueAt, lastReviewedAt, updatedAt))));
    }

    private static Optional<Counters> counters(JsonNode node) {
        return required(node, "repetitions", ReminderRequestJson::integer).flatMap(repetitions ->
                required(node, "lapses", ReminderRequestJson::integer).flatMap(lapses ->
                        required(node, "intervalDays", ReminderRequestJson::integer).flatMap(intervalDays ->
                                required(node, "easeFactor", ReminderRequestJson::number).flatMap(easeFactor ->
                                        required(node, "leitnerBox", ReminderRequestJson::integer)
                                                .map(leitnerBox -> new Counters(repetitions, lapses, intervalDays,
                                                        easeFactor, leitnerBox))))));
    }

    private static Optional<Fsrs> fsrs(JsonNode node) {
        return nullable(node, "fsrsStability", ReminderRequestJson::number, stability ->
                nullable(node, "fsrsDifficulty", ReminderRequestJson::number, difficulty ->
                        Optional.of(new Fsrs(stability, difficulty))));
    }

    /** Un entero de JSON que cabe en un {@code int}: ni {@code 1.5}, ni {@code "1"}, ni uno enorme. */
    private static Optional<Integer> integer(JsonNode node) {
        return node.isIntegralNumber() && node.canConvertToInt() ? Optional.of(node.intValue()) : Optional.empty();
    }

    /** Un número de JSON, con o sin decimales. */
    private static Optional<Double> number(JsonNode node) {
        return node.isNumber() ? Optional.of(node.doubleValue()) : Optional.empty();
    }
}
