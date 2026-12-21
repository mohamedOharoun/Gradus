package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPauseDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.MasteredModuleDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettingsDraft;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Funciones puras: del árbol JSON a los borradores en una sola pasada. Cada paso devuelve un
 * {@link Optional}: vacío = «no tiene la forma del contrato». Solo se llama a un constructor de borrador
 * cuando ya se ha comprobado que todo está presente, así que nunca hay un {@code NullPointerException}.
 * Los campos que no se piden (como {@code userId}) ni se miran: Tolerant Reader.
 */
final class SyncRequestJson {

    private SyncRequestJson() {
    }

    static Optional<ParsedRequest.Parsed> parse(JsonNode root) {
        if (!root.isObject()) {
            return Optional.empty();
        }
        return required(root, "enrollments", nodes -> allOrNothing(nodes, SyncRequestJson::enrollment))
                .flatMap(enrollments -> nullable(root, "reminderSettings", SyncRequestJson::reminderSettings,
                        settings -> Optional.of(new ParsedRequest.Parsed(enrollments, settings))));
    }

    private static Optional<ReminderSettingsDraft> reminderSettings(JsonNode node) {
        if (!node.isObject()) {
            return Optional.empty();
        }
        return required(node, "algorithm", SyncRequestJson::text).flatMap(algorithm ->
                required(node, "hour", SyncRequestJson::wholeInt).flatMap(hour ->
                        required(node, "minute", SyncRequestJson::wholeInt).flatMap(minute ->
                                required(node, "updatedAt", SyncRequestJson::instant)
                                        .map(updatedAt -> new ReminderSettingsDraft(
                                                algorithm, hour, minute, updatedAt)))));
    }

    private static Optional<EnrollmentDraft> enrollment(JsonNode node) {
        if (!node.isObject()) {
            return Optional.empty();
        }
        return required(node, "courseId", SyncRequestJson::text).flatMap(courseId ->
                required(node, "enrolledAt", SyncRequestJson::instant).flatMap(enrolledAt ->
                        required(node, "mastered", nodes -> allOrNothing(nodes, SyncRequestJson::module))
                                .flatMap(mastered ->
                                        nullable(node, "pause", SyncRequestJson::pause, pause ->
                                                nullable(node, "reminder", ReminderRequestJson::reminder, reminder ->
                                                        Optional.of(new EnrollmentDraft(courseId, enrolledAt,
                                                                mastered, pause, reminder)))))));
    }

    private static Optional<MasteredModuleDraft> module(JsonNode node) {
        if (!node.isObject()) {
            return Optional.empty();
        }
        return required(node, "moduleId", SyncRequestJson::text).flatMap(moduleId ->
                required(node, "masteredAt", SyncRequestJson::instant)
                        .map(masteredAt -> new MasteredModuleDraft(moduleId, masteredAt)));
    }

    private static Optional<EnrollmentPauseDraft> pause(JsonNode node) {
        if (!node.isObject()) {
            return Optional.empty();
        }
        return required(node, "paused", SyncRequestJson::flag).flatMap(paused ->
                required(node, "updatedAt", SyncRequestJson::instant)
                        .map(updatedAt -> new EnrollmentPauseDraft(paused, updatedAt)));
    }

    /** La clave está y {@code reader} entiende su valor. Un {@code null} no lo entiende ningún lector. */
    static <T> Optional<T> required(JsonNode parent, String field, Function<JsonNode, Optional<T>> reader) {
        return Optional.ofNullable(parent.get(field)).flatMap(reader);
    }

    /**
     * Una clave obligatoria que admite {@code null}. Sigue con {@code next} y el valor leído, vacío si era
     * {@code null}; no sigue (cuerpo mal formado) si falta la clave o {@code reader} no entiende su valor.
     */
    static <T, R> Optional<R> nullable(JsonNode parent, String field, Function<JsonNode, Optional<T>> reader,
            Function<Optional<T>, Optional<R>> next) {
        return switch (JsonField.of(parent, field)) {
            case JsonField.Absent<JsonNode>() -> Optional.empty();
            case JsonField.Null<JsonNode>() -> next.apply(Optional.empty());
            case JsonField.Value<JsonNode>(JsonNode value) ->
                    reader.apply(value).flatMap(read -> next.apply(Optional.of(read)));
        };
    }

    /** Un texto de JSON: un número o un {@code null} no se convierten en texto. */
    private static Optional<String> text(JsonNode node) {
        return node.isTextual() ? Optional.of(node.textValue()) : Optional.empty();
    }

    static Optional<Instant> instant(JsonNode node) {
        return text(node).flatMap(IsoInstants::parse);
    }

    /** Un booleano de JSON: ni {@code "true"} ni {@code 1}. */
    static Optional<Boolean> flag(JsonNode node) {
        return node.isBoolean() ? Optional.of(node.booleanValue()) : Optional.empty();
    }

    /** Un entero de JSON: ni texto, ni booleano, ni decimal ({@code 9.0} o {@code 9.5}), ni fuera de {@code int}. */
    private static Optional<Integer> wholeInt(JsonNode node) {
        return node.isIntegralNumber() && node.canConvertToInt() ? Optional.of(node.intValue()) : Optional.empty();
    }

    /** Una lista (no un objeto ni un texto) y {@code mapper} en cada elemento, en orden; si uno falla, falla todo. */
    private static <T> Optional<List<T>> allOrNothing(JsonNode array, Function<JsonNode, Optional<T>> mapper) {
        if (!array.isArray()) {
            return Optional.empty();
        }
        List<T> result = new ArrayList<>(array.size());
        for (JsonNode element : array) {
            Optional<T> mapped = mapper.apply(element);
            if (mapped.isEmpty()) {
                return Optional.empty();
            }
            result.add(mapped.get());
        }
        return Optional.of(result);
    }
}
