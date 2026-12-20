package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class JsonFieldTest {

    private static JsonNode object(String json) throws JsonProcessingException {
        return new ObjectMapper().readTree(json);
    }

    @Test
    void aMissingKeyIsAbsent() throws JsonProcessingException {
        assertInstanceOf(JsonField.Absent.class, JsonField.of(object("{}"), "pause"));
    }

    @Test
    void anExplicitNullIsNotTheSameAsAbsent() throws JsonProcessingException {
        assertInstanceOf(JsonField.Null.class, JsonField.of(object("{\"pause\":null}"), "pause"));
    }

    @Test
    void anyOtherValueIsReturnedAsItIs() throws JsonProcessingException {
        JsonNode parent = object("{\"pause\":7}");

        assertEquals(new JsonField.Value<>(parent.get("pause")), JsonField.of(parent, "pause"));
    }
}
