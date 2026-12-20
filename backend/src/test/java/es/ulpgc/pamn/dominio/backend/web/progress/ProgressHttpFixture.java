package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.InMemorySessionRepository;
import es.ulpgc.pamn.dominio.backend.application.InMemoryUserRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.SyncProgress;
import es.ulpgc.pamn.dominio.backend.application.progress.UnenrollCourse;
import es.ulpgc.pamn.dominio.backend.domain.Email;
import es.ulpgc.pamn.dominio.backend.domain.PasswordHash;
import es.ulpgc.pamn.dominio.backend.domain.TermsAcceptance;
import es.ulpgc.pamn.dominio.backend.domain.User;
import es.ulpgc.pamn.dominio.backend.domain.UserName;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionPolicy;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.web.RequireSession;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * El servidor de los tests HTTP de progreso: repositorios en memoria, Ana con la sesión iniciada, Luis, y las
 * dos rutas protegidas. Cada test arranca uno nuevo.
 */
abstract class ProgressHttpFixture {

    static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final ObjectMapper MAPPER = new ObjectMapper();

    static final User ANA = new User(
            UUID.fromString("00000000-0000-0000-0000-000000000001"),
            new UserName("Ana"), new Email("ana@ulpgc.es"), new PasswordHash("fake$hash"),
            NOW, new TermsAcceptance(NOW));
    static final User LUIS = new User(
            UUID.fromString("00000000-0000-0000-0000-000000000002"),
            new UserName("Luis"), new Email("luis@ulpgc.es"), new PasswordHash("fake$hash"),
            NOW, new TermsAcceptance(NOW));

    static final SessionToken ANA_TOKEN = new SessionToken("token-de-ana");
    static final SessionToken LUIS_TOKEN = new SessionToken("token-de-luis");
    static final UUID COURSE_A = UUID.fromString("0b8f1e2a-3c4d-4e5f-8a9b-0c1d2e3f4a5b");

    InMemoryEnrollmentRepository enrollments;
    private Javalin app;
    private HttpClient client;

    @BeforeEach
    void startServer() {
        enrollments = new InMemoryEnrollmentRepository();
        InMemoryUserRepository users = new InMemoryUserRepository();
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        users.add(ANA);
        users.add(LUIS);
        sessions.add(SessionPolicy.STANDARD.start(
                UUID.fromString("00000000-0000-0000-0000-00000000000a"), ANA.id(), ANA_TOKEN.hash(), NOW));
        sessions.add(SessionPolicy.STANDARD.start(
                UUID.fromString("00000000-0000-0000-0000-00000000000b"), LUIS.id(), LUIS_TOKEN.hash(), NOW));

        RequireSession requireSession = new RequireSession(
                new Authenticate(sessions, users, SessionPolicy.STANDARD, CLOCK));
        ProgressController controller = new ProgressController(
                new ProgressRequestReader(),
                new SyncProgress(enrollments, ids -> ids, CLOCK),
                new UnenrollCourse(enrollments));

        app = Javalin.create(config -> {
            config.routes.post("/api/progress/sync", requireSession.around(controller::sync));
            config.routes.delete("/api/progress/enrollments/{courseId}", requireSession.around(controller::unenroll));
        }).start(0);
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void stopServer() {
        if (client != null) {
            client.close();
        }
        if (app != null) {
            app.stop();
        }
    }

    HttpResponse<String> delete(String path, String authorization) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).DELETE();
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> post(String path, String authorization, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + app.port() + path);
    }

    static String bearer(SessionToken token) {
        return "Bearer " + token.value();
    }
}
