package es.ulpgc.pamn.dominio.backend.web.rating;

import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.InMemorySessionRepository;
import es.ulpgc.pamn.dominio.backend.application.InMemoryUserRepository;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.DeleteMyRating;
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

/**
 * Un Javalin real en el puerto 0 con las tres rutas de valoraciones, sin base de datos: casos de uso reales sobre
 * repositorios en memoria y {@link RequireSession} real con tres sesiones (Ana, la autora del curso publicado;
 * Ben, un lector inscrito, y Carla, una lectora sin inscripción). Las rutas se registran aquí a mano: en {@code App} están dentro de {@code main}.
 */
final class RatingTestServer implements AutoCloseable {

    record Reply(int status, String body, String contentType) {
    }

    private static final Instant NOW = Instant.parse("2026-11-24T10:00:00Z");
    private static final PasswordHash HASH = new PasswordHash("fake$Gradus2026!");
    /** La autora del curso publicado ({@code PublishedCourses.AUTHOR}). */
    private static final User ANA = user(AUTHOR.id(), "Ana", "ana@ulpgc.es");
    private static final User BEN = user(UUID.fromString("00000000-0000-0000-0000-000000000002"), "Ben", "ben@ulpgc.es");
    private static final User CARLA = user(UUID.fromString("00000000-0000-0000-0000-000000000003"), "Carla", "carla@ulpgc.es");

    static final SessionToken ANA_TOKEN = new SessionToken("token-de-ana");
    static final SessionToken BEN_TOKEN = new SessionToken("token-de-ben");
    /** Carla no está inscrita en el curso. */
    static final SessionToken CARLA_TOKEN = new SessionToken("token-de-carla");
    static final String COURSE = COURSE_ID.toString();
    static final String UNKNOWN_COURSE = "00000000-0000-0000-0000-0000000000ff";

    private final HttpClient client = HttpClient.newHttpClient();
    private final Javalin server;

    RatingTestServer() {
        InMemoryCourseRepository courses = new InMemoryCourseRepository();
        courses.create(COURSE_ID, AUTHOR, draft());
        InMemoryRatingRepository ratings = new InMemoryRatingRepository();

        InMemoryUserRepository users = new InMemoryUserRepository();
        users.add(ANA);
        users.add(BEN);
        users.add(CARLA);
        InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
        enrollments.enroll(BEN.id(), COURSE_ID);
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), ANA.id(), ANA_TOKEN.hash(), NOW));
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), BEN.id(), BEN_TOKEN.hash(), NOW));
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), CARLA.id(), CARLA_TOKEN.hash(), NOW));

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        RequireSession requireSession = new RequireSession(new Authenticate(sessions, users, SessionPolicy.STANDARD, clock));
        RatingController controller = new RatingController(new RateCourse(courses, ratings, enrollments, clock),
                new FindMyRating(courses, ratings), new DeleteMyRating(courses, ratings));

        server = Javalin.create(config -> {
            config.jetty.port = 0;
            config.startup.showJavalinBanner = false;
            config.routes.put("/api/courses/{id}/ratings/me", requireSession.around(controller::rate));
            config.routes.get("/api/courses/{id}/ratings/me", requireSession.around(controller::mine));
            config.routes.delete("/api/courses/{id}/ratings/me", requireSession.around(controller::deleteMine));
            config.routes.exception(JacksonException.class, ExceptionHandlers::invalidJson);
        }).start();
    }

    private static User user(UUID id, String name, String email) {
        return new User(id, new UserName(name), new Email(email), HASH, NOW, new TermsAcceptance(NOW));
    }

    private HttpRequest.Builder request(String courseId, SessionToken token) {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + server.port() + "/api/courses/" + courseId + "/ratings/me"));
        return token == null ? request : request.header("Authorization", "Bearer " + token.value());
    }

    private Reply send(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body(),
                response.headers().firstValue("Content-Type").orElse(""));
    }

    Reply put(String courseId, SessionToken token, String body) throws IOException, InterruptedException {
        return send(request(courseId, token).PUT(HttpRequest.BodyPublishers.ofString(body)));
    }

    Reply get(String courseId, SessionToken token) throws IOException, InterruptedException {
        return send(request(courseId, token).GET());
    }

    Reply delete(String courseId, SessionToken token) throws IOException, InterruptedException {
        return send(request(courseId, token).DELETE());
    }

    @Override
    public void close() {
        server.stop();
    }
}
