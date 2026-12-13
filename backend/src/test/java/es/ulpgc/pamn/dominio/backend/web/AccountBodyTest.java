package es.ulpgc.pamn.dominio.backend.web;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

import java.io.IOException;

import static es.ulpgc.pamn.dominio.backend.web.AccountTestServer.ANA_EMAIL;
import static es.ulpgc.pamn.dominio.backend.web.AccountTestServer.ANA_PASSWORD;
import static es.ulpgc.pamn.dominio.backend.web.AccountTestServer.ANA_TOKEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El cuerpo de las rutas de usuarios y sesiones. Uno literalmente {@code null} hace que Javalin lance una
 * {@code NullPointerException}, no una {@code JacksonException}: sin {@link RequestBody} sería un 500.
 */
class AccountBodyTest {

    private static final String MALFORMED_BODY = "{\"errors\":[{\"field\":\"body\",\"code\":\"MALFORMED_BODY\","
            + "\"message\":\"El cuerpo de la petición no es un JSON válido.\"}]}";

    /** Las cinco rutas que leen cuerpo, cada una con uno válido para la cuenta de Ana. */
    private enum Endpoint {
        REGISTER("POST", "/api/users", 201,
                "{\"name\":\"Eva\",\"email\":\"eva@ulpgc.es\",\"password\":\"Gradus2026!\",\"acceptedTerms\":true}"),
        LOG_IN("POST", "/api/sessions", 201,
                "{\"email\":\"" + ANA_EMAIL + "\",\"password\":\"" + ANA_PASSWORD + "\"}"),
        RENAME("PATCH", "/api/users/me", 200, "{\"name\":\"Ana María\"}"),
        CHANGE_PASSWORD("PUT", "/api/users/me/password", 204,
                "{\"currentPassword\":\"" + ANA_PASSWORD + "\",\"newPassword\":\"Gradus2027!\"}"),
        DELETE_ACCOUNT("DELETE", "/api/users/me", 204, "{\"password\":\"" + ANA_PASSWORD + "\"}");

        private final String method;
        private final String path;
        private final int success;
        private final String validBody;

        Endpoint(String method, String path, int success, String validBody) {
            this.method = method;
            this.path = path;
            this.success = success;
            this.validBody = validBody;
        }
    }

    private AccountTestServer server;

    @BeforeEach
    void startTheServer() {
        server = new AccountTestServer();
    }

    @AfterEach
    void stopTheServer() {
        server.close();
    }

    private AccountTestServer.Reply send(Endpoint endpoint, String body) throws IOException, InterruptedException {
        return server.send(endpoint.method, endpoint.path, ANA_TOKEN, body);
    }

    private void assertMalformedBody(Endpoint endpoint, String body) throws IOException, InterruptedException {
        AccountTestServer.Reply reply = send(endpoint, body);

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void aBodyThatIsLiterallyNullAnswers400AsAMalformedBody(Endpoint endpoint) throws Exception {
        assertMalformedBody(endpoint, "null");
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void theNullWithWhitespaceAroundItIsTheSame(Endpoint endpoint) throws Exception {
        assertMalformedBody(endpoint, "\r\n  null \n");
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void anEmptyBodyIsMalformedToo(Endpoint endpoint) throws Exception {
        assertMalformedBody(endpoint, "");
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void brokenJsonIsMalformed(Endpoint endpoint) throws Exception {
        assertMalformedBody(endpoint, "{\"name\":");
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void jsonThatIsNotAnObjectIsMalformed(Endpoint endpoint) throws Exception {
        assertMalformedBody(endpoint, "[]");
    }

    @ParameterizedTest
    @EnumSource(Endpoint.class)
    void aValidBodyStillWorksAfterANullOne(Endpoint endpoint) throws Exception {
        send(endpoint, "null");

        assertEquals(endpoint.success, send(endpoint, endpoint.validBody).status());
    }

    @ParameterizedTest
    @EnumSource(value = Endpoint.class, mode = Mode.EXCLUDE, names = {"REGISTER", "LOG_IN"})
    void theSessionIsStillCheckedFirstWithANullBody(Endpoint endpoint) throws Exception {
        assertEquals(401, server.send(endpoint.method, endpoint.path, null, "null").status());
    }

    @Test
    void aNullBodyRegistersNobody() throws Exception {
        send(Endpoint.REGISTER, "null");

        assertFalse(server.hasUser("eva@ulpgc.es"));
    }

    @Test
    void aNullBodyDoesNotDeleteTheAccount() throws Exception {
        send(Endpoint.DELETE_ACCOUNT, "null");

        assertTrue(server.hasUser(ANA_EMAIL));
    }
}
