package es.ulpgc.pamn.dominio.backend.web.opinion;

import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.InMemorySessionRepository;
import es.ulpgc.pamn.dominio.backend.application.InMemoryUserRepository;
import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.DeleteMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.FindMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.InMemoryOpinionRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.ListCourseOpinions;
import es.ulpgc.pamn.dominio.backend.application.opinion.PublishOpinion;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.Email;
import es.ulpgc.pamn.dominio.backend.domain.PasswordHash;
import es.ulpgc.pamn.dominio.backend.domain.TermsAcceptance;
import es.ulpgc.pamn.dominio.backend.domain.User;
import es.ulpgc.pamn.dominio.backend.domain.UserName;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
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
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;

/**
 * Un Javalin real en el puerto 0 con las cuatro rutas de opiniones, sin base de datos: casos de uso reales sobre
 * repositorios en memoria y {@link RequireSession} real. Ana es la autora del curso publicado; Ben, Carla y Dani
 * son lectores inscritos y Eva es una lectora sin inscripción. Las rutas se registran aquí a mano: en {@code App} están dentro de {@code main}.
 */
final class OpinionTestServer implements AutoCloseable {

    record Reply(int status, String body, String contentType) {
    }

    static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");
    private static final PasswordHash HASH = new PasswordHash("fake$Gradus2026!");

    private static final User ANA = user(AUTHOR.id(), "Ana", "ana@ulpgc.es");
    static final User BEN = user(readerId(2), "Ben", "ben@ulpgc.es");
    static final User CARLA = user(readerId(3), "Carla", "carla@ulpgc.es");
    static final User DANI = user(readerId(4), "Dani", "dani@ulpgc.es");
    static final User EVA = user(readerId(5), "Eva", "eva@ulpgc.es");

    static final SessionToken ANA_TOKEN = new SessionToken("token-de-ana");
    static final SessionToken BEN_TOKEN = new SessionToken("token-de-ben");
    static final SessionToken CARLA_TOKEN = new SessionToken("token-de-carla");
    static final SessionToken DANI_TOKEN = new SessionToken("token-de-dani");
    static final SessionToken EVA_TOKEN = new SessionToken("token-de-eva");
    static final String COURSE = COURSE_ID.toString();
    static final String UNKNOWN_COURSE = "00000000-0000-0000-0000-0000000000ff";

    private final AdjustableClock clock = new AdjustableClock(NOW);
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final HttpClient client = HttpClient.newHttpClient();
    private final Javalin server;

    OpinionTestServer() {
        InMemoryCourseRepository courses = new InMemoryCourseRepository();
        courses.create(COURSE_ID, AUTHOR, draft());
        List<User> everyone = List.of(ANA, BEN, CARLA, DANI, EVA);
        InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
        List.of(BEN, CARLA, DANI).forEach(reader -> enrollments.enroll(reader.id(), COURSE_ID));
        Map<UUID, String> names = everyone.stream()
                .collect(Collectors.toMap(User::id, user -> user.name().value()));
        InMemoryOpinionRepository opinions = new InMemoryOpinionRepository(names, ratings);

        InMemoryUserRepository users = new InMemoryUserRepository();
        everyone.forEach(users::add);
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        Map.of(ANA, ANA_TOKEN, BEN, BEN_TOKEN, CARLA, CARLA_TOKEN, DANI, DANI_TOKEN, EVA, EVA_TOKEN).forEach((user, token) ->
                sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(), user.id(), token.hash(), NOW)));

        RequireSession requireSession = new RequireSession(new Authenticate(sessions, users, SessionPolicy.STANDARD, clock));
        OpinionController controller = new OpinionController(
                new PublishOpinion(courses, opinions, enrollments, clock),
                new FindMyOpinion(courses, opinions),
                new DeleteMyOpinion(courses, opinions),
                new ListCourseOpinions(courses, ratings, opinions));

        server = Javalin.create(config -> {
            config.jetty.port = 0;
            config.startup.showJavalinBanner = false;
            config.routes.put("/api/courses/{id}/opinions/me", requireSession.around(controller::publish));
            config.routes.get("/api/courses/{id}/opinions/me", requireSession.around(controller::mine));
            config.routes.delete("/api/courses/{id}/opinions/me", requireSession.around(controller::deleteMine));
            config.routes.get("/api/courses/{id}/opinions", controller::list);
            config.routes.exception(JacksonException.class, ExceptionHandlers::invalidJson);
        }).start();
    }

    private static UUID readerId(int number) {
        return UUID.fromString("00000000-0000-0000-0000-00000000000" + number);
    }

    private static User user(UUID id, String name, String email) {
        return new User(id, new UserName(name), new Email(email), HASH, NOW, new TermsAcceptance(NOW));
    }

    /** Guarda una valoración sin pasar por HTTP: las rutas de valoraciones tienen sus propios tests. */
    void rate(User user, int halfStars) {
        ratings.save(COURSE_ID, user.id(), new RatingScore(halfStars), clock.instant());
    }

    void advance(Duration duration) {
        clock.advance(duration);
    }

    private Reply send(String path, SessionToken token, Function<HttpRequest.Builder, HttpRequest.Builder> method)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + server.port() + "/api/courses/" + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token.value());
        }
        HttpResponse<String> response = client.send(method.apply(request).build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body(),
                response.headers().firstValue("Content-Type").orElse(""));
    }

    Reply put(String courseId, SessionToken token, String body) throws IOException, InterruptedException {
        return send(courseId + "/opinions/me", token,
                request -> request.PUT(HttpRequest.BodyPublishers.ofString(body)));
    }

    Reply mine(String courseId, SessionToken token) throws IOException, InterruptedException {
        return send(courseId + "/opinions/me", token, HttpRequest.Builder::GET);
    }

    Reply delete(String courseId, SessionToken token) throws IOException, InterruptedException {
        return send(courseId + "/opinions/me", token, HttpRequest.Builder::DELETE);
    }

    /** El listado público, sin cabecera de sesión. @param query vacía o desde la {@code ?} */
    Reply list(String courseId, String query) throws IOException, InterruptedException {
        return list(courseId, query, null);
    }

    Reply list(String courseId, String query, SessionToken token) throws IOException, InterruptedException {
        return send(courseId + "/opinions" + query, token, HttpRequest.Builder::GET);
    }

    @Override
    public void close() {
        server.stop();
    }
}
