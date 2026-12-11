package es.ulpgc.pamn.dominio.backend.web.opinion;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.Reply;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.StreamSupport;

import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.BEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.BEN_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.CARLA;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.CARLA_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.COURSE;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.DANI_TOKEN;
import static es.ulpgc.pamn.dominio.backend.web.opinion.OpinionTestServer.UNKNOWN_COURSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code GET /api/courses/{id}/opinions}: la ruta pública, con sus parámetros y el orden de las comprobaciones. */
class OpinionListEndpointsTest {

    private static final String EMPTY_RATING = "{\"average\":null,\"count\":0,"
            + "\"distribution\":{\"1\":0,\"2\":0,\"3\":0,\"4\":0,\"5\":0}}";
    private static final String SORT_ERROR = "{\"field\":\"sort\",\"code\":\"INVALID_PARAMETER\","
            + "\"message\":\"Debe ser «recent», «highest» o «lowest».\"}";
    private static final String PAGE_ERROR = "{\"field\":\"page\",\"code\":\"INVALID_PARAMETER\","
            + "\"message\":\"Debe ser un número entero desde 0.\"}";
    private static final String SIZE_ERROR = "{\"field\":\"size\",\"code\":\"INVALID_PARAMETER\","
            + "\"message\":\"Debe ser un número entero entre 1 y 100.\"}";
    private static final ObjectMapper TREE = new ObjectMapper();

    private OpinionTestServer server;

    @BeforeEach
    void startTheServer() {
        server = new OpinionTestServer();
    }

    @AfterEach
    void stopTheServer() {
        server.close();
    }

    /** Ben (5 ★), después Carla (1 ★) y por último Dani, que no ha valorado. */
    private void threeOpinions() throws Exception {
        server.rate(BEN, 10);
        server.put(COURSE, BEN_TOKEN, "{\"comment\": \"De Ben\"}");
        server.advance(Duration.ofMinutes(1));
        server.rate(CARLA, 2);
        server.put(COURSE, CARLA_TOKEN, "{\"comment\": \"De Carla\"}");
        server.advance(Duration.ofMinutes(1));
        server.put(COURSE, DANI_TOKEN, "{\"comment\": \"De Dani\"}");
    }

    private static List<String> authorsOf(Reply reply) throws Exception {
        return StreamSupport.stream(TREE.readTree(reply.body()).get("items").spliterator(), false)
                .map(item -> item.get("author").get("name").asText())
                .toList();
    }

    @Test
    void aCourseWithoutOpinionsOrVotesAnswers200WithTheEmptyShape() throws Exception {
        Reply reply = server.list(COURSE, "");

        assertEquals(200, reply.status());
        assertEquals("{\"rating\":" + EMPTY_RATING + ",\"items\":[],\"page\":0,\"size\":20,\"total\":0}",
                reply.body());
        assertTrue(reply.contentType().startsWith("application/json"));
    }

    @Test
    void eachItemCarriesItsAuthorItsStarsItsTextAndItsDates() throws Exception {
        server.rate(BEN, 9);
        server.put(COURSE, BEN_TOKEN, "{\"comment\": \"Muy claro\"}");

        assertEquals("{\"rating\":{\"average\":4.5,\"count\":1,"
                        + "\"distribution\":{\"1\":0,\"2\":0,\"3\":0,\"4\":0,\"5\":1}},"
                        + "\"items\":[{\"author\":{\"id\":\"00000000-0000-0000-0000-000000000002\",\"name\":\"Ben\"},"
                        + "\"stars\":4.5,\"comment\":\"Muy claro\",\"createdAt\":\"2026-11-28T10:00:00Z\","
                        + "\"updatedAt\":\"2026-11-28T10:00:00Z\"}],\"page\":0,\"size\":20,\"total\":1}",
                server.list(COURSE, "").body());
    }

    @Test
    void anOpinionWithoutAVoteHasExplicitNullStarsAndDoesNotChangeTheRating() throws Exception {
        server.put(COURSE, BEN_TOKEN, "{\"comment\": \"Sin nota\"}");

        String body = server.list(COURSE, "").body();

        assertTrue(body.contains("\"stars\":null"));
        assertTrue(body.startsWith("{\"rating\":" + EMPTY_RATING));
        assertTrue(body.endsWith("\"total\":1}"));
    }

    @Test
    void aVoteWithoutATextCountsInTheRatingButNotInTheList() throws Exception {
        server.rate(BEN, 10);

        String body = server.list(COURSE, "").body();

        assertTrue(body.contains("\"count\":1"));
        assertTrue(body.endsWith("\"items\":[],\"page\":0,\"size\":20,\"total\":0}"));
    }

    @Test
    void theListIsPublicAndIgnoresWhateverSessionHeaderArrives() throws Exception {
        assertEquals(200, server.list(COURSE, "").status());
        assertEquals(200, server.list(COURSE, "", new SessionToken("token-inventado")).status());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "''            | Dani,Carla,Ben",
            "?sort=        | Dani,Carla,Ben",
            "?sort=recent  | Dani,Carla,Ben",
            "?sort=highest | Ben,Carla,Dani",
            "?sort=lowest  | Carla,Ben,Dani"})
    void theSortParameterOrdersTheList(String query, String expected) throws Exception {
        threeOpinions();

        assertEquals(List.of(expected.split(",")), authorsOf(server.list(COURSE, query)));
    }

    @Test
    void pageAndSizeCutTheListAndTotalCountsEveryOpinion() throws Exception {
        threeOpinions();

        Reply second = server.list(COURSE, "?page=1&size=2");

        assertEquals(List.of("Ben"), authorsOf(second));
        assertTrue(second.body().endsWith("\"page\":1,\"size\":2,\"total\":3}"));
        assertEquals(List.of(), authorsOf(server.list(COURSE, "?page=9&size=2")));
        assertEquals(200, server.list(COURSE, "?size=100").status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?sort=best", "?sort=Recent", "?sort=%20recent%20"})
    void anUnknownSortAnswers400InTheSortField(String query) throws Exception {
        Reply reply = server.list(COURSE, query);

        assertEquals(400, reply.status());
        assertEquals("{\"errors\":[" + SORT_ERROR + "]}", reply.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?page=abc", "?page=1.5"})
    void aBadPageAnswers400InThePageField(String query) throws Exception {
        assertEquals("{\"errors\":[" + PAGE_ERROR + "]}", server.list(COURSE, query).body());
        assertEquals(400, server.list(COURSE, query).status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?size=0", "?size=101", "?size=abc"})
    void aBadSizeAnswers400InTheSizeField(String query) throws Exception {
        assertEquals("{\"errors\":[" + SIZE_ERROR + "]}", server.list(COURSE, query).body());
        assertEquals(400, server.list(COURSE, query).status());
    }

    @Test
    void allTheBadParametersAreReportedTogetherInOrder() throws Exception {
        Reply reply = server.list(COURSE, "?size=0&page=-1&sort=best");

        assertEquals(400, reply.status());
        assertEquals("{\"errors\":[" + SORT_ERROR + "," + PAGE_ERROR + "," + SIZE_ERROR + "]}", reply.body());
    }

    @Test
    void theParametersAreCheckedBeforeTheCourseIsLookedUp() throws Exception {
        assertEquals(400, server.list(UNKNOWN_COURSE, "?sort=best").status());
    }

    @Test
    void anUnknownCourseAnswers404InTheIdField() throws Exception {
        Reply reply = server.list(UNKNOWN_COURSE, "");

        assertEquals(404, reply.status());
        assertEquals("{\"errors\":[{\"field\":\"id\",\"code\":\"COURSE_NOT_FOUND\","
                + "\"message\":\"No existe ese curso.\"}]}", reply.body());
    }

    @Test
    void anIdThatIsNotAUuidAnswers404BeforeTheParametersAreChecked() throws Exception {
        assertEquals(404, server.list("no-es-un-uuid", "?sort=best&size=0").status());
    }
}
