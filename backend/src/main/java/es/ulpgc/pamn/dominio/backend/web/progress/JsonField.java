package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Lo que hay en una clave de un objeto JSON. Separa «falta la clave» de «vale {@code null}», que en
 * {@code pause} y {@code reminder} significan cosas distintas: lo primero es un 400 y lo segundo, válido.
 */
sealed interface JsonField<T> {

    record Absent<T>() implements JsonField<T> {
    }

    record Null<T>() implements JsonField<T> {
    }

    record Value<T>(T value) implements JsonField<T> {
    }

    static JsonField<JsonNode> of(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null) {
            return new Absent<>();
        }
        return value.isNull() ? new Null<>() : new Value<>(value);
    }
}
