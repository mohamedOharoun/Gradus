package es.ulpgc.pamn.dominio.backend.web;

import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.ChangePassword;
import es.ulpgc.pamn.dominio.backend.application.DeleteAccount;
import es.ulpgc.pamn.dominio.backend.application.FakePasswordHasher;
import es.ulpgc.pamn.dominio.backend.application.InMemorySessionRepository;
import es.ulpgc.pamn.dominio.backend.application.InMemoryUserRepository;
import es.ulpgc.pamn.dominio.backend.application.LogIn;
import es.ulpgc.pamn.dominio.backend.application.LogOut;
import es.ulpgc.pamn.dominio.backend.application.PasswordHasher;
import es.ulpgc.pamn.dominio.backend.application.RegisterUser;
import es.ulpgc.pamn.dominio.backend.application.RenameUser;
import es.ulpgc.pamn.dominio.backend.domain.Email;
import es.ulpgc.pamn.dominio.backend.domain.TermsAcceptance;
import es.ulpgc.pamn.dominio.backend.domain.User;
import es.ulpgc.pamn.dominio.backend.domain.UserName;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionPolicy;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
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

/**
 * Un Javalin real en el puerto 0 con las rutas de usuarios y sesiones que leen cuerpo, sin base de datos: casos
 * de uso reales sobre repositorios en memoria y {@link RequireSession} real con la sesión de Ana. Las rutas se
 * registran aquí a mano: en {@code App} están dentro de {@code main}.
 */
final class AccountTestServer implements AutoCloseable {

    record Reply(int status, String body) {
    }

    static final String ANA_EMAIL = "ana@ulpgc.es";
    static final String ANA_PASSWORD = "Gradus2026!";
    static final SessionToken ANA_TOKEN = new SessionToken("token-de-ana");

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private final HttpClient client = HttpClient.newHttpClient();
    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final Javalin server;

    AccountTestServer() {
        PasswordHasher hasher = new FakePasswordHasher();
        users.add(new User(UUID.randomUUID(), new UserName("Ana"), new Email(ANA_EMAIL),
                FakePasswordHasher.hashOf(ANA_PASSWORD), NOW, new TermsAcceptance(NOW)));
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        sessions.add(SessionPolicy.STANDARD.start(UUID.randomUUID(),
                users.findByEmail(new Email(ANA_EMAIL)).orElseThrow().id(), ANA_TOKEN.hash(), NOW));

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        RequireSession requireSession = new RequireSession(
                new Authenticate(sessions, users, SessionPolicy.STANDARD, clock));
        UserController userController = new UserController(
                new RegisterUser(users, hasher, clock, UUID::randomUUID),
                new RenameUser(users),
                new ChangePassword(users, sessions, hasher),
                new DeleteAccount(users, hasher));
        SessionController sessionController = new SessionController(
                new LogIn(users, sessions, hasher, SessionPolicy.STANDARD, clock, UUID::randomUUID,
                        SessionToken::generate),
                new LogOut(sessions));

        server = Javalin.create(config -> {
            config.jetty.port = 0;
            config.startup.showJavalinBanner = false;
            config.routes.post("/api/users", userController::register);
            config.routes.post("/api/sessions", sessionController::logIn);
            config.routes.patch("/api/users/me", requireSession.around(userController::rename));
            config.routes.put("/api/users/me/password", requireSession.around(userController::changePassword));
            config.routes.delete("/api/users/me", requireSession.around(userController::deleteAccount));
            config.routes.exception(JacksonException.class, ExceptionHandlers::invalidJson);
        }).start();
    }

    /** La petición con el token que se indique; sin cabecera {@code Authorization} si es {@code null}. */
    Reply send(String method, String path, SessionToken token, String body)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path))
                .method(method, HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token.value());
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body());
    }

    boolean hasUser(String email) {
        return users.findByEmail(new Email(email)).isPresent();
    }

    @Override
    public void close() {
        server.stop();
    }
}
