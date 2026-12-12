package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.Reply;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.ANA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.BEN_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.CARLA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.COURSE;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.UNKNOWN_COURSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Las tres rutas de valoraciones sobre {@link RatingTestServer} (un Javalin real en el puerto 0, sin base de datos:
 * casos de uso reales sobre repositorios en memoria y {@code RequireSession} real con una sesión en memoria). Prueba
 * lo que ningún otro test cubre: qué estado, cabecera {@code Content-Type} y cuerpo da cada resultado, y el orden de
 * las comprobaciones HTTP. El cableado de {@code App} lo prueba Yaak.
 */
class RatingEndpointsTest {

    private static final String UNAUTHENTICATED = "{\"errors\":[{\"field\":\"authorization\",\"code\":\"UNAUTHENTICATED\","
            + "\"message\":\"La sesión no es válida o ha caducado. Inicia sesión de nuevo.\"}]}";
    private static final String COURSE_NOT_FOUND = "{\"errors\":[{\"field\":\"id\",\"code\":\"COURSE_NOT_FOUND\","
            + "\"message\":\"No existe ese curso.\"}]}";
    private static final String INVALID_RATING = "{\"errors\":[{\"field\":\"stars\",\"code\":\"INVALID_RATING\","
            + "\"message\":\"La valoración va de 0,5 a 5 estrellas, en pasos de 0,5.\"}]}";
    private static final String OWN_COURSE = "{\"errors\":[{\"field\":\"id\",\"code\":\"CANNOT_RATE_OWN_COURSE\","
            + "\"message\":\"No puedes valorar tu propio curso.\"}]}";
    private static final String NOT_ENROLLED = "{\"errors\":[{\"field\":\"id\",\"code\":\"NOT_ENROLLED\","
            + "\"message\":\"Debes estar inscrito en el curso para valorarlo.\"}]}";
    private static final String MALFORMED_BODY = "{\"errors\":[{\"field\":\"body\",\"code\":\"MALFORMED_BODY\","
            + "\"message\":\"El cuerpo de la petición no es un JSON válido.\"}]}";

    private RatingTestServer server;

    @BeforeEach
    void startTheServer() {
        server = new RatingTestServer();
    }

    @AfterEach
    void stopTheServer() {
        server.close();
    }

    // ---- PUT: un estado y un cuerpo por resultado ----

    @Test
    void ratingACourseAnswers200WithTheNoteAndTheSummaryThatIncludesIt() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":4.5,\"rating\":{\"average\":4.5,\"count\":1}}", reply.body());
    }

    @Test
    void ratingAgainReplacesTheNoteAndTheCountDoesNotGrow() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": 3}");

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":3.0,\"rating\":{\"average\":3.0,\"count\":1}}", reply.body());
    }

    @Test
    void theAnswersAreJson() throws Exception {
        assertTrue(server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}").contentType().startsWith("application/json"));
        assertTrue(server.get(COURSE, BEN_TOKEN).contentType().startsWith("application/json"));
    }

    @Test
    void aNoteOffTheScaleAnswers400InTheStarsFieldAndSavesNothing() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.3}");

        assertEquals(400, reply.status());
        assertEquals(INVALID_RATING, reply.body());
        assertEquals("{\"stars\":null}", server.get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void aBodyWithoutTheStarsFieldAnswers400AsAnInvalidRating() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, "{}");

        assertEquals(400, reply.status());
        assertEquals(INVALID_RATING, reply.body());
    }

    @Test
    void theAuthorRatingTheirOwnCourseAnswers403InTheIdFieldAndSavesNothing() throws Exception {
        Reply reply = server.put(COURSE, ANA_TOKEN, "{\"stars\": 4.5}");

        assertEquals(403, reply.status());
        assertEquals(OWN_COURSE, reply.body());
        assertEquals("{\"stars\":null}", server.get(COURSE, ANA_TOKEN).body());
    }

    @Test
    void theOwnCourseIsForbiddenBeforeTheNoteIsChecked() throws Exception {
        assertEquals(403, server.put(COURSE, ANA_TOKEN, "{\"stars\": 4.3}").status());
    }

    @Test
    void aReaderNotEnrolledAnswers403InTheIdFieldAndSavesNothing() throws Exception {
        Reply reply = server.put(COURSE, CARLA_TOKEN, "{\"stars\": 4.5}");

        assertEquals(403, reply.status());
        assertEquals(NOT_ENROLLED, reply.body());
        assertEquals("{\"stars\":null}", server.get(COURSE, CARLA_TOKEN).body());
    }

    @Test
    void theMissingEnrollmentIsForbiddenBeforeTheNoteIsChecked() throws Exception {
        Reply reply = server.put(COURSE, CARLA_TOKEN, "{\"stars\": 4.3}");

        assertEquals(403, reply.status());
        assertEquals(NOT_ENROLLED, reply.body());
    }

    @Test
    void anEnrolledReaderWithAnInvalidNoteStillAnswers400() throws Exception {
        assertEquals(INVALID_RATING, server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.3}").body());
    }

    @Test
    void anUnknownCourseIsNotFoundBeforeTheEnrollmentIsChecked() throws Exception {
        assertEquals(404, server.put(UNKNOWN_COURSE, CARLA_TOKEN, "{\"stars\": 4.5}").status());
    }

    @Test
    void aMalformedBodyIsReportedBeforeTheEnrollmentIsChecked() throws Exception {
        assertEquals(400, server.put(COURSE, CARLA_TOKEN, "no es JSON").status());
    }

    @Test
    void readingMyRatingDoesNotRequireEnrollment() throws Exception {
        assertEquals(200, server.get(COURSE, CARLA_TOKEN).status());
    }

    @Test
    void anUnknownCourseAnswers404InTheIdField() throws Exception {
        Reply reply = server.put(UNKNOWN_COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void anUnknownCourseIsNotFoundBeforeTheNoteIsChecked() throws Exception {
        assertEquals(404, server.put(UNKNOWN_COURSE, BEN_TOKEN, "{\"stars\": 4.3}").status());
    }

    @Test
    void anIdThatIsNotAUuidAnswers404WithoutReadingTheBody() throws Exception {
        Reply reply = server.put("no-es-un-uuid", BEN_TOKEN, "esto ni es JSON");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void aBodyThatIsNotValidAnswers400AsAMalformedBody() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": \"abc\"}");

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
    }

    @Test
    void aMalformedBodyIsReportedBeforeTheCourseIsLookedUp() throws Exception {
        // El cuerpo se lee antes de llamar al caso de uso: gana al 404 y al 403.
        assertEquals(400, server.put(UNKNOWN_COURSE, BEN_TOKEN, "no es JSON").status());
        assertEquals(400, server.put(COURSE, ANA_TOKEN, "no es JSON").status());
    }

    // ---- GET ----

    @Test
    void myRatingIsTheNoteIJustSaved() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = server.get(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":4.5}", reply.body());
    }

    @Test
    void whenIHaveNotRatedTheCourseTheAnswerIs200WithANullNote() throws Exception {
        Reply reply = server.get(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":null}", reply.body());
    }

    @Test
    void theAuthorAskingAboutTheirOwnCourseGets200WithANullNote() throws Exception {
        Reply reply = server.get(COURSE, ANA_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":null}", reply.body());
    }

    @Test
    void askingAboutAnUnknownCourseAnswers404() throws Exception {
        Reply reply = server.get(UNKNOWN_COURSE, BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void askingWithAnIdThatIsNotAUuidAnswers404() throws Exception {
        Reply reply = server.get("no-es-un-uuid", BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    // ---- DELETE ----

    @Test
    void deletingMyRatingAnswers204WithoutABodyAndTheNoteIsGone() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = server.delete(COURSE, BEN_TOKEN);

        assertEquals(204, reply.status());
        assertEquals("", reply.body());
        assertEquals("{\"stars\":null}", server.get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void deletingWithoutARatingAlsoAnswers204() throws Exception {
        assertEquals(204, server.delete(COURSE, BEN_TOKEN).status());
    }

    @Test
    void deletingDoesNotRequireEnrollment() throws Exception {
        assertEquals(204, server.delete(COURSE, CARLA_TOKEN).status());
    }

    @Test
    void theAuthorDeletingOnTheirOwnCourseAnswers204() throws Exception {
        assertEquals(204, server.delete(COURSE, ANA_TOKEN).status());
    }

    @Test
    void deletingOnAnUnknownCourseAnswers404InTheIdField() throws Exception {
        Reply reply = server.delete(UNKNOWN_COURSE, BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void deletingWithAnIdThatIsNotAUuidAnswers404() throws Exception {
        Reply reply = server.delete("no-es-un-uuid", BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void deletingMyRatingDoesNotTouchTheRatingOfAnotherUser() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        server.delete(COURSE, CARLA_TOKEN);

        assertEquals("{\"stars\":4.5}", server.get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void afterDeletingTheSummaryNoLongerCountsTheNote() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");
        server.delete(COURSE, BEN_TOKEN);

        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": 2}");

        assertEquals("{\"stars\":2.0,\"rating\":{\"average\":2.0,\"count\":1}}", reply.body());
    }

    @Test
    void deletingWithoutSessionAnswers401AndKeepsTheNote() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = server.delete(COURSE, null);

        assertEquals(401, reply.status());
        assertEquals(UNAUTHENTICATED, reply.body());
        assertEquals("{\"stars\":4.5}", server.get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void deletingWithATokenThatDoesNotExistAnswers401() throws Exception {
        assertEquals(401, server.delete(COURSE, new SessionToken("token-inventado")).status());
    }

    @Test
    void deletingChecksTheSessionBeforeTheId() throws Exception {
        assertEquals(401, server.delete(UNKNOWN_COURSE, null).status());
        assertEquals(401, server.delete("no-es-un-uuid", null).status());
    }

    // ---- Sesión: 401 antes que cualquier otra cosa ----

    @Test
    void withoutTheAuthorizationHeaderBothRoutesAnswer401() throws Exception {
        assertEquals(401, server.put(COURSE, null, "{\"stars\": 4.5}").status());
        assertEquals(UNAUTHENTICATED, server.put(COURSE, null, "{\"stars\": 4.5}").body());
        assertEquals(401, server.get(COURSE, null).status());
        assertEquals(UNAUTHENTICATED, server.get(COURSE, null).body());
    }

    @Test
    void withATokenThatDoesNotExistBothRoutesAnswer401() throws Exception {
        SessionToken invented = new SessionToken("token-inventado");

        assertEquals(401, server.put(COURSE, invented, "{\"stars\": 4.5}").status());
        assertEquals(401, server.get(COURSE, invented).status());
    }

    @Test
    void theSessionIsCheckedBeforeTheIdTheBodyAndTheCourse() throws Exception {
        assertEquals(401, server.put(UNKNOWN_COURSE, null, "{\"stars\": 4.5}").status());
        assertEquals(401, server.put("no-es-un-uuid", null, "no es JSON").status());
        assertEquals(401, server.get(UNKNOWN_COURSE, null).status());
        assertEquals(401, server.get("no-es-un-uuid", null).status());
    }

    @Test
    void aRejectedRequestWithoutSessionSavesNothing() throws Exception {
        server.put(COURSE, null, "{\"stars\": 4.5}");

        assertEquals("{\"stars\":null}", server.get(COURSE, BEN_TOKEN).body());
    }
}
