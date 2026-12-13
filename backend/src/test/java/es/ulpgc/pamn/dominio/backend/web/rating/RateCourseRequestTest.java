package es.ulpgc.pamn.dominio.backend.web.rating;

import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cómo se lee el cuerpo de {@code PUT /api/courses/{id}/ratings/me} (decisión J). Se usa {@link JavalinJackson},
 * la clase que usa el servidor para {@code ctx.bodyAsClass}, y no un {@code new ObjectMapper()}: así lo que se
 * comprueba es lo que hace la API real. Un {@link JacksonException} es el que {@code App} convierte en 400
 * {@code MALFORMED_BODY}.
 */
class RateCourseRequestTest {

    static final JavalinJackson JSON = new JavalinJackson();

    private static RateCourseRequest read(String json) {
        return JSON.<RateCourseRequest>fromJsonString(json, RateCourseRequest.class);
    }

    /** El código del error de validación de la nota leída, o {@code null} si la nota es válida. */
    private static ErrorCode rejectionOf(Double stars) {
        return RatingScore.of(stars).fold(errors -> errors.get(0).code(), score -> null);
    }

    @Test
    void readsAHalfStarStep() {
        assertEquals(4.5, read("{\"stars\": 4.5}").stars());
    }

    @Test
    void readsTheBordersOfTheScale() {
        assertEquals(0.5, read("{\"stars\": 0.5}").stars());
        assertEquals(5.0, read("{\"stars\": 5}").stars());
    }

    @Test
    void readsAValueOffTheScaleAsItComesBecauseRejectingItIsTheDomainsJob() {
        Double stars = read("{\"stars\": 4.3}").stars();

        assertEquals(4.3, stars);
        assertEquals(ErrorCode.INVALID_RATING, rejectionOf(stars));
    }

    @Test
    void aMissingFieldIsNull() {
        assertNull(read("{}").stars());
    }

    @Test
    void anExplicitNullIsNull() {
        assertNull(read("{\"stars\": null}").stars());
    }

    @Test
    void aMissingOrNullFieldIsRejectedAsAnInvalidRating() {
        assertEquals(ErrorCode.INVALID_RATING, rejectionOf(read("{}").stars()));
        assertEquals(ErrorCode.INVALID_RATING, rejectionOf(read("{\"stars\": null}").stars()));
    }

    @Test
    void aNumberInsideAStringIsConvertedLikeInTheRestOfTheApi() {
        assertEquals(4.5, read("{\"stars\": \"4.5\"}").stars());
    }

    @Test
    void aStringThatIsNotANumberIsAMalformedBody() {
        assertThrows(JacksonException.class, () -> read("{\"stars\": \"abc\"}"));
    }

    @Test
    void aLiteralWithMoreDigitsThanADoubleHoldsIsReadAsFourAndAHalfAndAccepted() {
        Double stars = read("{\"stars\": 4.50000000000000001}").stars();

        assertEquals(4.5, stars);
        assertEquals(new RatingScore(9), RatingScore.of(stars).fold(errors -> null, score -> score));
    }

    @Test
    void theStringNaNArrivesAsNotANumberAndTheDomainRejectsIt() {
        Double stars = read("{\"stars\": \"NaN\"}").stars();

        assertTrue(stars.isNaN());
        assertEquals(ErrorCode.INVALID_RATING, rejectionOf(stars));
    }

    @Test
    void aNumberBeyondTheRangeOfADoubleArrivesAsInfinityAndTheDomainRejectsIt() {
        Double stars = read("{\"stars\": 1e400}").stars();

        assertTrue(stars.isInfinite());
        assertEquals(ErrorCode.INVALID_RATING, rejectionOf(stars));
    }

    @Test
    void anUnknownFieldIsAMalformedBodyLikeInTheOtherRequests() {
        assertThrows(JacksonException.class, () -> read("{\"stars\": 4.5, \"comment\": \"Muy claro\"}"));
    }

    @Test
    void anEmptyBodyIsAMalformedBody() {
        assertThrows(JacksonException.class, () -> read(""));
    }

    @Test
    void aBodyThatIsNotAnObjectIsAMalformedBody() {
        assertThrows(JacksonException.class, () -> read("4.5"));
        assertThrows(JacksonException.class, () -> read("[4.5]"));
    }

    @Test
    void anArrayOrABooleanInsteadOfANumberIsAMalformedBody() {
        assertThrows(JacksonException.class, () -> read("{\"stars\": [4.5]}"));
        assertThrows(JacksonException.class, () -> read("{\"stars\": true}"));
    }

    @Test
    void aTextThatIsNotJsonIsAMalformedBody() {
        assertThrows(JacksonException.class, () -> read("stars=4.5"));
    }

    /**
     * Los tests de formas JSON de la API se apoyan en que el mapper del servidor es el de fábrica. Si alguien
     * añade jackson-datatype-jsr310, el módulo de Kotlin u otro, Javalin lo registra solo y esto avisa.
     */
    @Test
    void theMapperOfTheServerHasNoModulesRegistered() {
        assertTrue(JSON.getMapper().getRegisteredModuleIds().isEmpty());
    }
}
