package es.ulpgc.pamn.dominio.backend.web.opinion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.ANA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.BEN_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.COURSE;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.UNKNOWN_COURSE;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Un cuerpo que es literalmente {@code null} debe responder 400 {@code MALFORMED_BODY}, no 500. */
class OpinionNullBodyTest {

    private static final String MALFORMED_BODY = "{\"errors\":[{\"field\":\"body\",\"code\":\"MALFORMED_BODY\","
            + "\"message\":\"El cuerpo de la petición no es un JSON válido.\"}]}";

    private OpinionTestServer server;

    @BeforeEach
    void startTheServer() {
        server = new OpinionTestServer();
    }

    @AfterEach
    void stopTheServer() {
        server.close();
    }

    @Test
    void aBodyThatIsLiterallyNullAnswers400AsAMalformedBody() throws Exception {
        OpinionTestServer.Reply reply = server.put(COURSE, BEN_TOKEN, "null");

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
        assertEquals(MALFORMED_BODY, server.put(COURSE, BEN_TOKEN, "\r\n  null  ").body());
    }

    @Test
    void theNullBodyIsReportedBeforeTheCourseIsLookedUp() throws Exception {
        assertEquals(400, server.put(UNKNOWN_COURSE, BEN_TOKEN, "null").status());
        assertEquals(400, server.put(COURSE, ANA_TOKEN, "null").status());
    }

    @Test
    void theIdAndTheSessionAreStillCheckedFirst() throws Exception {
        assertEquals(404, server.put("no-es-un-uuid", BEN_TOKEN, "null").status());
        assertEquals(401, server.put(COURSE, null, "null").status());
    }

    @Test
    void aValidBodyStillWorksAfterANullOne() throws Exception {
        server.put(COURSE, BEN_TOKEN, "null");

        assertEquals(200, server.put(COURSE, BEN_TOKEN, "{\"comment\": \"Bien\"}").status());
    }
}
