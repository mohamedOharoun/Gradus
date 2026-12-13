package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.Reply;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.ANA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.BEN_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.CARLA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.COURSE;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.EVA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.UNKNOWN_COURSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Las tres rutas de la opinión propia sobre {@link OpinionTestServer}: qué estado, {@code Content-Type} y cuerpo
 * da cada resultado, y el orden de las comprobaciones HTTP. El listado público está en
 * {@code OpinionListEndpointsTest}.
 */
class OpinionEndpointsTest {

    private static final String UNAUTHENTICATED = "{\"errors\":[{\"field\":\"authorization\",\"code\":\"UNAUTHENTICATED\","
            + "\"message\":\"La sesión no es válida o ha caducado. Inicia sesión de nuevo.\"}]}";
    private static final String COURSE_NOT_FOUND = "{\"errors\":[{\"field\":\"id\",\"code\":\"COURSE_NOT_FOUND\","
            + "\"message\":\"No existe ese curso.\"}]}";
    private static final String INVALID_OPINION = "{\"errors\":[{\"field\":\"comment\",\"code\":\"INVALID_OPINION\","
            + "\"message\":\"La opinión debe tener entre 1 y 500 caracteres.\"}]}";
    private static final String OWN_COURSE = "{\"errors\":[{\"field\":\"id\",\"code\":\"CANNOT_OPINE_OWN_COURSE\","
            + "\"message\":\"No puedes opinar sobre tu propio curso.\"}]}";
    private static final String NOT_ENROLLED = "{\"errors\":[{\"field\":\"id\",\"code\":\"NOT_ENROLLED\","
            + "\"message\":\"Debes estar inscrito en el curso para opinar sobre él.\"}]}";
    private static final String MALFORMED_BODY = "{\"errors\":[{\"field\":\"body\",\"code\":\"MALFORMED_BODY\","
            + "\"message\":\"El cuerpo de la petición no es un JSON válido.\"}]}";
    private static final String NO_OPINION = "{\"comment\":null,\"createdAt\":null,\"updatedAt\":null}";
    private static final String GOOD = "{\"comment\": \"Muy claro\"}";
    private static final String SAVED = "{\"comment\":\"Muy claro\",\"createdAt\":\"2026-11-28T10:00:00Z\","
            + "\"updatedAt\":\"2026-11-28T10:00:00Z\"}";

    private OpinionTestServer server;

    @BeforeEach
    void startTheServer() {
        server = new OpinionTestServer();
    }

    @AfterEach
    void stopTheServer() {
        server.close();
    }

    // ---- PUT ----

    @Test
    void publishingAnOpinionAnswers200WithTheSavedTextAndItsDates() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, GOOD);

        assertEquals(200, reply.status());
        assertEquals(SAVED, reply.body());
        assertTrue(reply.contentType().startsWith("application/json"));
    }

    @Test
    void theTextIsSavedWithoutTheSpacesAtItsEnds() throws Exception {
        assertEquals(SAVED, server.put(COURSE, BEN_TOKEN, "{\"comment\": \"  Muy claro\\n\"}").body());
    }

    @Test
    void editingReplacesTheTextKeepsCreatedAtAndMovesUpdatedAt() throws Exception {
        server.put(COURSE, BEN_TOKEN, GOOD);
        server.advance(Duration.ofMinutes(5));

        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"comment\": \"Mejor aún\"}");

        assertEquals(200, reply.status());
        assertEquals("{\"comment\":\"Mejor aún\",\"createdAt\":\"2026-11-28T10:00:00Z\","
                + "\"updatedAt\":\"2026-11-28T10:05:00Z\"}", reply.body());
    }

    @Test
    void aCommentOfExactly500CharactersIsAccepted() throws Exception {
        assertEquals(200, server.put(COURSE, BEN_TOKEN, "{\"comment\": \"" + "a".repeat(500) + "\"}").status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"comment\": null}", "{\"comment\": \"\"}", "{\"comment\": \" \\n \"}"})
    void aMissingOrBlankCommentAnswers400InTheCommentFieldAndSavesNothing(String body) throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, body);

        assertEquals(400, reply.status());
        assertEquals(INVALID_OPINION, reply.body());
        assertEquals(NO_OPINION, server.mine(COURSE, BEN_TOKEN).body());
    }

    @Test
    void aCommentOf501CharactersAnswers400() throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"comment\": \"" + "a".repeat(501) + "\"}");

        assertEquals(400, reply.status());
        assertEquals(INVALID_OPINION, reply.body());
    }

    @Test
    void anEnrolledReaderWithAnInvalidCommentStillAnswers400() throws Exception {
        assertEquals(INVALID_OPINION, server.put(COURSE, BEN_TOKEN, "{}").body());
    }

    @Test
    void aCommentWithTheNullCharacterAnswers400AndNeverReachesTheRepository() throws Exception {
        // El texto JSON lleva el escape de seis caracteres; Jackson lo convierte en U+0000.
        Reply reply = server.put(COURSE, BEN_TOKEN, "{\"comment\": \"Muy\\u0000claro\"}");

        assertEquals(400, reply.status());
        assertTrue(reply.body().contains("\"field\":\"comment\",\"code\":\"INVALID_OPINION\""));
        assertEquals(NO_OPINION, server.mine(COURSE, BEN_TOKEN).body());
    }

    @Test
    void theAuthorGets403InTheIdFieldAndNothingIsSaved() throws Exception {
        Reply reply = server.put(COURSE, ANA_TOKEN, GOOD);

        assertEquals(403, reply.status());
        assertEquals(OWN_COURSE, reply.body());
        assertEquals(NO_OPINION, server.mine(COURSE, ANA_TOKEN).body());
    }

    @Test
    void aReaderNotEnrolledGets403InTheIdFieldAndNothingIsSaved() throws Exception {
        Reply reply = server.put(COURSE, EVA_TOKEN, GOOD);

        assertEquals(403, reply.status());
        assertEquals(NOT_ENROLLED, reply.body());
        assertEquals(NO_OPINION, server.mine(COURSE, EVA_TOKEN).body());
    }

    @Test
    void theMissingEnrollmentIsForbiddenBeforeTheCommentIsChecked() throws Exception {
        Reply reply = server.put(COURSE, EVA_TOKEN, "{}");

        assertEquals(403, reply.status());
        assertEquals(NOT_ENROLLED, reply.body());
    }

    @Test
    void anUnknownCourseIsNotFoundBeforeTheEnrollmentIsChecked() throws Exception {
        assertEquals(404, server.put(UNKNOWN_COURSE, EVA_TOKEN, GOOD).status());
    }

    @Test
    void aMalformedBodyIsReportedBeforeTheEnrollmentIsChecked() throws Exception {
        assertEquals(400, server.put(COURSE, EVA_TOKEN, "no es JSON").status());
    }

    @Test
    void deletingAndReadingStillWorkWithoutEnrollment() throws Exception {
        assertEquals(204, server.delete(COURSE, EVA_TOKEN).status());
        assertEquals(NO_OPINION, server.mine(COURSE, EVA_TOKEN).body());
        assertEquals(200, server.list(COURSE, "").status());
    }

    @Test
    void theOwnCourseIsForbiddenBeforeTheCommentIsChecked() throws Exception {
        assertEquals(403, server.put(COURSE, ANA_TOKEN, "{}").status());
    }

    @Test
    void anUnknownCourseAnswers404BeforeTheCommentIsChecked() throws Exception {
        Reply reply = server.put(UNKNOWN_COURSE, BEN_TOKEN, "{}");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void anIdThatIsNotAUuidAnswers404WithoutReadingTheBody() throws Exception {
        Reply reply = server.put("no-es-un-uuid", BEN_TOKEN, "esto ni es JSON");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"no es JSON", "", "[]", "{\"comment\": \"a\"", "{\"comment\": \"a\", \"stars\": 5}",
            "{\"comment\": [\"a\"]}"})
    void aBodyThatCannotBeReadAnswers400AsAMalformedBody(String body) throws Exception {
        Reply reply = server.put(COURSE, BEN_TOKEN, body);

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
    }

    @Test
    void aMalformedBodyIsReportedBeforeTheCourseIsLookedUp() throws Exception {
        assertEquals(400, server.put(UNKNOWN_COURSE, BEN_TOKEN, "no es JSON").status());
        assertEquals(400, server.put(COURSE, ANA_TOKEN, "no es JSON").status());
    }

    // ---- GET mía ----

    @Test
    void myOpinionIsTheOneIJustPublished() throws Exception {
        server.put(COURSE, BEN_TOKEN, GOOD);

        Reply reply = server.mine(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals(SAVED, reply.body());
        assertTrue(reply.contentType().startsWith("application/json"));
        assertEquals(NO_OPINION, server.mine(COURSE, CARLA_TOKEN).body());
    }

    @Test
    void withoutAnOpinionTheAnswerIs200WithThreeExplicitNulls() throws Exception {
        Reply reply = server.mine(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals(NO_OPINION, reply.body());
        assertEquals(NO_OPINION, server.mine(COURSE, ANA_TOKEN).body());
    }

    @Test
    void askingAboutAnUnknownCourseOrABadIdAnswers404() throws Exception {
        assertEquals(COURSE_NOT_FOUND, server.mine(UNKNOWN_COURSE, BEN_TOKEN).body());
        assertEquals(404, server.mine(UNKNOWN_COURSE, BEN_TOKEN).status());
        assertEquals(COURSE_NOT_FOUND, server.mine("no-es-un-uuid", BEN_TOKEN).body());
        assertEquals(404, server.mine("no-es-un-uuid", BEN_TOKEN).status());
    }

    // ---- DELETE ----

    @Test
    void deletingAnswers204WithoutBodyAndTheOpinionIsGone() throws Exception {
        server.put(COURSE, BEN_TOKEN, GOOD);

        Reply reply = server.delete(COURSE, BEN_TOKEN);

        assertEquals(204, reply.status());
        assertEquals("", reply.body());
        assertEquals(NO_OPINION, server.mine(COURSE, BEN_TOKEN).body());
    }

    @Test
    void deletingIsIdempotentAndTheAuthorGets204Too() throws Exception {
        assertEquals(204, server.delete(COURSE, BEN_TOKEN).status());
        assertEquals(204, server.delete(COURSE, BEN_TOKEN).status());
        assertEquals(204, server.delete(COURSE, ANA_TOKEN).status());
    }

    @Test
    void deletingOnlyRemovesMyOpinionAndKeepsTheStars() throws Exception {
        server.rate(OpinionTestServer.BEN, 9);
        server.put(COURSE, BEN_TOKEN, GOOD);
        server.put(COURSE, CARLA_TOKEN, GOOD);

        server.delete(COURSE, BEN_TOKEN);

        assertEquals(SAVED, server.mine(COURSE, CARLA_TOKEN).body());
        assertTrue(server.list(COURSE, "").body().contains("\"average\":4.5,\"count\":1"));
    }

    @Test
    void deletingInAnUnknownCourseOrWithABadIdAnswers404() throws Exception {
        assertEquals(404, server.delete(UNKNOWN_COURSE, BEN_TOKEN).status());
        assertEquals(COURSE_NOT_FOUND, server.delete(UNKNOWN_COURSE, BEN_TOKEN).body());
        assertEquals(404, server.delete("no-es-un-uuid", BEN_TOKEN).status());
        assertEquals(COURSE_NOT_FOUND, server.delete("no-es-un-uuid", BEN_TOKEN).body());
    }

    // ---- Sesión: 401 antes que cualquier otra cosa ----

    @Test
    void withoutASessionTheThreeRoutesAnswer401BeforeAnyOtherCheck() throws Exception {
        SessionToken invented = new SessionToken("token-inventado");

        for (SessionToken token : new SessionToken[]{null, invented}) {
            assertEquals(401, server.put("no-es-un-uuid", token, "no es JSON").status());
            assertEquals(UNAUTHENTICATED, server.put(UNKNOWN_COURSE, token, GOOD).body());
            assertEquals(401, server.mine("no-es-un-uuid", token).status());
            assertEquals(UNAUTHENTICATED, server.mine(COURSE, token).body());
            assertEquals(401, server.delete("no-es-un-uuid", token).status());
            assertEquals(UNAUTHENTICATED, server.delete(COURSE, token).body());
        }
    }

    @Test
    void aDeleteWithoutSessionRemovesNothing() throws Exception {
        server.put(COURSE, BEN_TOKEN, GOOD);

        server.delete(COURSE, null);

        assertEquals(SAVED, server.mine(COURSE, BEN_TOKEN).body());
    }
}
