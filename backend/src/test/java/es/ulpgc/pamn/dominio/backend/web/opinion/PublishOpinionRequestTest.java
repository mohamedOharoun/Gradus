package es.ulpgc.pamn.dominio.backend.web.opinion;

import com.fasterxml.jackson.core.JacksonException;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Cómo se lee el cuerpo de {@code PUT /api/courses/{id}/opinions/me}, con el mismo {@link JavalinJackson} que usa
 * el servidor. El literal {@code null} lo prueba {@code OpinionNullBodyTest}, porque depende de Javalin.
 */
class PublishOpinionRequestTest {

    private static final JavalinJackson JSON = new JavalinJackson();

    private static PublishOpinionRequest read(String json) {
        return JSON.<PublishOpinionRequest>fromJsonString(json, PublishOpinionRequest.class);
    }

    @Test
    void readsTheTextAsItComesBecauseCheckingItIsTheDomainsJob() {
        assertEquals("  Muy claro\n", read("{\"comment\": \"  Muy claro\\n\"}").comment());
    }

    @Test
    void aMissingOrNullFieldIsNull() {
        assertNull(read("{}").comment());
        assertNull(read("{\"comment\": null}").comment());
    }

    @Test
    void aNumberIsConvertedToTextLikeInTheRestOfTheApi() {
        assertEquals("5", read("{\"comment\": 5}").comment());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "\"Muy claro\"", "{\"comment\": \"a\"", "comment=a",
            "{\"comment\": [\"a\"]}", "{\"comment\": {}}", "{\"comment\": \"a\", \"stars\": 5}"})
    void anythingElseIsAMalformedBody(String body) {
        assertThrows(JacksonException.class, () -> read(body));
    }
}
