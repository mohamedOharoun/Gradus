package es.ulpgc.pamn.dominio.backend.web.rating;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.ANA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.BEN_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.COURSE;
import static es.ulpgc.pamn.dominio.backend.web.rating.RatingTestServer.UNKNOWN_COURSE;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Un cuerpo que es literalmente {@code null}: Javalin no lanza una {@code JacksonException} sino una
 * {@code NullPointerException} (el {@code readValue} devuelve {@code null} y su código Kotlin lo rechaza), así que
 * el manejador de errores de JSON no lo recoge. Debe responder 400 {@code MALFORMED_BODY}, no 500.
 */
class RatingNullBodyTest {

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

    @Test
    void aBodyThatIsLiterallyNullAnswers400AsAMalformedBody() throws Exception {
        RatingTestServer.Reply reply = server.put(COURSE, BEN_TOKEN, "null");

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
    }

    @Test
    void theNullWithWhitespaceAroundItIsTheSame() throws Exception {
        assertEquals(400, server.put(COURSE, BEN_TOKEN, " null\n").status());
        assertEquals(MALFORMED_BODY, server.put(COURSE, BEN_TOKEN, "\r\n  null  ").body());
    }

    @Test
    void theNullBodyIsReportedBeforeTheCourseIsLookedUpLikeAnyBrokenJson() throws Exception {
        assertEquals(400, server.put(UNKNOWN_COURSE, BEN_TOKEN, "null").status());
        assertEquals(400, server.put(COURSE, ANA_TOKEN, "null").status());
    }

    @Test
    void anIdThatIsNotAUuidIsStillNotFoundWithANullBody() throws Exception {
        assertEquals(404, server.put("no-es-un-uuid", BEN_TOKEN, "null").status());
    }

    @Test
    void theSessionIsStillCheckedFirstWithANullBody() throws Exception {
        assertEquals(401, server.put(COURSE, null, "null").status());
    }

    @Test
    void aNullBodySavesNothing() throws Exception {
        server.put(COURSE, BEN_TOKEN, "null");

        assertEquals("{\"stars\":null}", server.get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void aValidBodyStillWorksAfterANullOne() throws Exception {
        server.put(COURSE, BEN_TOKEN, "null");

        RatingTestServer.Reply reply = server.put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":4.5,\"rating\":{\"average\":4.5,\"count\":1}}", reply.body());
    }
}
