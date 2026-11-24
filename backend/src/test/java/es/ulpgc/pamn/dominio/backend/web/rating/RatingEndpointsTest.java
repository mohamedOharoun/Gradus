package es.ulpgc.pamn.dominio.backend.web.rating;

import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.InMemorySessionRepository;
import es.ulpgc.pamn.dominio.backend.application.InMemoryUserRepository;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.FindMyRating;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.RateCourse;
import es.ulpgc.pamn.dominio.backend.domain.Email;
import es.ulpgc.pamn.dominio.backend.domain.PasswordHash;
import es.ulpgc.pamn.dominio.backend.domain.TermsAcceptance;
import es.ulpgc.pamn.dominio.backend.domain.User;
import es.ulpgc.pamn.dominio.backend.domain.UserName;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionPolicy;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.web.ExceptionHandlers;
import es.ulpgc.pamn.dominio.backend.web.RequireSession;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Las dos rutas de valoraciones con un Javalin de verdad en el puerto 0, pero sin base de datos: casos de uso
 * reales sobre repositorios en memoria y {@link RequireSession} real con una sesión en memoria. Prueba lo que
 * ningún otro test cubre: qué estado y qué cuerpo da cada resultado, y el orden de las comprobaciones HTTP.
 * Las rutas se registran aquí a mano (en {@code App} están dentro de {@code main}): el cableado de {@code App}
 * lo prueba Yaak.
 */
class RatingEndpointsTest {

    private static final Instant NOW = Instant.parse("2026-11-24T10:00:00Z");
    private static final PasswordHash HASH = new PasswordHash("fake$Gradus2026!");
    /** La autora del curso publicado ({@code PublishedCourses.AUTHOR}). */
    private static final User ANA = user(AUTHOR.id(), "Ana", "ana@ulpgc.es");
    private static final User BEN = user(UUID.fromString("00000000-0000-0000-0000-000000000002"), "Ben", "ben@ulpgc.es");
    private static final SessionToken ANA_TOKEN = new SessionToken("token-de-ana");
    private static final SessionToken BEN_TOKEN = new SessionToken("token-de-ben");
    private static final String UNKNOWN_COURSE = "00000000-0000-0000-0000-0000000000ff";

    private static final String UNAUTHENTICATED = "{\"errors\":[{\"field\":\"authorization\",\"code\":\"UNAUTHENTICATED\","
            + "\"message\":\"La sesión no es válida o ha caducado. Inicia sesión de nuevo.\"}]}";
    private static final String COURSE_NOT_FOUND = "{\"errors\":[{\"field\":\"id\",\"code\":\"COURSE_NOT_FOUND\","
            + "\"message\":\"No existe ese curso.\"}]}";
    private static final String INVALID_RATING = "{\"errors\":[{\"field\":\"stars\",\"code\":\"INVALID_RATING\","
            + "\"message\":\"La valoración va de 0,5 a 5 estrellas, en pasos de 0,5.\"}]}";
    private static final String OWN_COURSE = "{\"errors\":[{\"field\":\"id\",\"code\":\"CANNOT_RATE_OWN_COURSE\","
            + "\"message\":\"No puedes valorar tu propio curso.\"}]}";
    private static final String MALFORMED_BODY = "{\"errors\":[{\"field\":\"body\",\"code\":\"MALFORMED_BODY\","
            + "\"message\":\"El cuerpo de la petición no es un JSON válido.\"}]}";

    private record Reply(int status, String body, String contentType) {
    }

    private final HttpClient client = HttpClient.newHttpClient();
    private Javalin server;

    private static User user(UUID id, String name, String email) {
        return new User(id, new UserName(name), new Email(email), HASH, NOW, new TermsAcceptance(NOW));
    }

    @BeforeEach
    void startTheServerWithACourseByAna() {
        InMemoryCourseRepository courses = new InMemoryCourseRepository();
        courses.create(COURSE_ID, AUTHOR, draft());
        InMemoryRatingRepository ratings = new InMemoryRatingRepository();

        InMemoryUserRepository users = new InMemoryUserRepository();
        users.add(ANA);
        users.add(BEN);
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), ANA.id(), ANA_TOKEN.hash(), NOW));
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), BEN.id(), BEN_TOKEN.hash(), NOW));

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        RequireSession requireSession = new RequireSession(new Authenticate(sessions, users, SessionPolicy.STANDARD, clock));
        RatingController controller = new RatingController(new RateCourse(courses, ratings, clock),
                new FindMyRating(courses, ratings));

        server = Javalin.create(config -> {
            config.jetty.port = 0;
            config.startup.showJavalinBanner = false;
            config.routes.put("/api/courses/{id}/ratings/me", requireSession.around(controller::rate));
            config.routes.get("/api/courses/{id}/ratings/me", requireSession.around(controller::mine));
            config.routes.exception(JacksonException.class, ExceptionHandlers::invalidJson);
        }).start();
    }

    @AfterEach
    void stopTheServer() {
        server.stop();
    }

    private Reply send(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body(),
                response.headers().firstValue("Content-Type").orElse(""));
    }

    private HttpRequest.Builder request(String courseId, SessionToken token) {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + server.port() + "/api/courses/" + courseId + "/ratings/me"));
        return token == null ? request : request.header("Authorization", "Bearer " + token.value());
    }

    private Reply put(String courseId, SessionToken token, String body) throws IOException, InterruptedException {
        return send(request(courseId, token).PUT(HttpRequest.BodyPublishers.ofString(body)));
    }

    private Reply get(String courseId, SessionToken token) throws IOException, InterruptedException {
        return send(request(courseId, token).GET());
    }

    private static final String COURSE = COURSE_ID.toString();

    // ---- PUT: un estado y un cuerpo por resultado ----

    @Test
    void ratingACourseAnswers200WithTheNoteAndTheSummaryThatIncludesIt() throws Exception {
        Reply reply = put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":4.5,\"rating\":{\"average\":4.5,\"count\":1}}", reply.body());
    }

    @Test
    void ratingAgainReplacesTheNoteAndTheCountDoesNotGrow() throws Exception {
        put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = put(COURSE, BEN_TOKEN, "{\"stars\": 3}");

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":3.0,\"rating\":{\"average\":3.0,\"count\":1}}", reply.body());
    }

    @Test
    void theAnswersAreJson() throws Exception {
        assertTrue(put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}").contentType().startsWith("application/json"));
        assertTrue(get(COURSE, BEN_TOKEN).contentType().startsWith("application/json"));
    }

    @Test
    void aNoteOffTheScaleAnswers400InTheStarsFieldAndSavesNothing() throws Exception {
        Reply reply = put(COURSE, BEN_TOKEN, "{\"stars\": 4.3}");

        assertEquals(400, reply.status());
        assertEquals(INVALID_RATING, reply.body());
        assertEquals("{\"stars\":null}", get(COURSE, BEN_TOKEN).body());
    }

    @Test
    void aBodyWithoutTheStarsFieldAnswers400AsAnInvalidRating() throws Exception {
        Reply reply = put(COURSE, BEN_TOKEN, "{}");

        assertEquals(400, reply.status());
        assertEquals(INVALID_RATING, reply.body());
    }

    @Test
    void theAuthorRatingTheirOwnCourseAnswers403InTheIdFieldAndSavesNothing() throws Exception {
        Reply reply = put(COURSE, ANA_TOKEN, "{\"stars\": 4.5}");

        assertEquals(403, reply.status());
        assertEquals(OWN_COURSE, reply.body());
        assertEquals("{\"stars\":null}", get(COURSE, ANA_TOKEN).body());
    }

    @Test
    void theOwnCourseIsForbiddenBeforeTheNoteIsChecked() throws Exception {
        assertEquals(403, put(COURSE, ANA_TOKEN, "{\"stars\": 4.3}").status());
    }

    @Test
    void anUnknownCourseAnswers404InTheIdField() throws Exception {
        Reply reply = put(UNKNOWN_COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void anUnknownCourseIsNotFoundBeforeTheNoteIsChecked() throws Exception {
        assertEquals(404, put(UNKNOWN_COURSE, BEN_TOKEN, "{\"stars\": 4.3}").status());
    }

    @Test
    void anIdThatIsNotAUuidAnswers404WithoutReadingTheBody() throws Exception {
        Reply reply = put("no-es-un-uuid", BEN_TOKEN, "esto ni es JSON");

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void aBodyThatIsNotValidAnswers400AsAMalformedBody() throws Exception {
        Reply reply = put(COURSE, BEN_TOKEN, "{\"stars\": \"abc\"}");

        assertEquals(400, reply.status());
        assertEquals(MALFORMED_BODY, reply.body());
    }

    @Test
    void aMalformedBodyIsReportedBeforeTheCourseIsLookedUp() throws Exception {
        // El cuerpo se lee antes de llamar al caso de uso: gana al 404 y al 403.
        assertEquals(400, put(UNKNOWN_COURSE, BEN_TOKEN, "no es JSON").status());
        assertEquals(400, put(COURSE, ANA_TOKEN, "no es JSON").status());
    }

    // ---- GET ----

    @Test
    void myRatingIsTheNoteIJustSaved() throws Exception {
        put(COURSE, BEN_TOKEN, "{\"stars\": 4.5}");

        Reply reply = get(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":4.5}", reply.body());
    }

    @Test
    void whenIHaveNotRatedTheCourseTheAnswerIs200WithANullNote() throws Exception {
        Reply reply = get(COURSE, BEN_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":null}", reply.body());
    }

    @Test
    void theAuthorAskingAboutTheirOwnCourseGets200WithANullNote() throws Exception {
        Reply reply = get(COURSE, ANA_TOKEN);

        assertEquals(200, reply.status());
        assertEquals("{\"stars\":null}", reply.body());
    }

    @Test
    void askingAboutAnUnknownCourseAnswers404() throws Exception {
        Reply reply = get(UNKNOWN_COURSE, BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    @Test
    void askingWithAnIdThatIsNotAUuidAnswers404() throws Exception {
        Reply reply = get("no-es-un-uuid", BEN_TOKEN);

        assertEquals(404, reply.status());
        assertEquals(COURSE_NOT_FOUND, reply.body());
    }

    // ---- Sesión: 401 antes que cualquier otra cosa ----

    @Test
    void withoutTheAuthorizationHeaderBothRoutesAnswer401() throws Exception {
        assertEquals(401, put(COURSE, null, "{\"stars\": 4.5}").status());
        assertEquals(UNAUTHENTICATED, put(COURSE, null, "{\"stars\": 4.5}").body());
        assertEquals(401, get(COURSE, null).status());
        assertEquals(UNAUTHENTICATED, get(COURSE, null).body());
    }

    @Test
    void withATokenThatDoesNotExistBothRoutesAnswer401() throws Exception {
        SessionToken invented = new SessionToken("token-inventado");

        assertEquals(401, put(COURSE, invented, "{\"stars\": 4.5}").status());
        assertEquals(401, get(COURSE, invented).status());
    }

    @Test
    void theSessionIsCheckedBeforeTheIdTheBodyAndTheCourse() throws Exception {
        assertEquals(401, put(UNKNOWN_COURSE, null, "{\"stars\": 4.5}").status());
        assertEquals(401, put("no-es-un-uuid", null, "no es JSON").status());
        assertEquals(401, get(UNKNOWN_COURSE, null).status());
        assertEquals(401, get("no-es-un-uuid", null).status());
    }

    @Test
    void aRejectedRequestWithoutSessionSavesNothing() throws Exception {
        put(COURSE, null, "{\"stars\": 4.5}");

        assertEquals("{\"stars\":null}", get(COURSE, BEN_TOKEN).body());
    }
}
