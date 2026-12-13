package es.ulpgc.pamn.dominio.backend;

import es.ulpgc.pamn.dominio.backend.application.Authenticate;
import es.ulpgc.pamn.dominio.backend.application.ChangePassword;
import es.ulpgc.pamn.dominio.backend.application.DeleteAccount;
import es.ulpgc.pamn.dominio.backend.application.LogIn;
import es.ulpgc.pamn.dominio.backend.application.LogOut;
import es.ulpgc.pamn.dominio.backend.application.PasswordHasher;
import es.ulpgc.pamn.dominio.backend.application.RegisterUser;
import es.ulpgc.pamn.dominio.backend.application.RenameUser;
import es.ulpgc.pamn.dominio.backend.application.SessionRepository;
import es.ulpgc.pamn.dominio.backend.application.UserRepository;
import es.ulpgc.pamn.dominio.backend.application.course.CourseInspector;
import es.ulpgc.pamn.dominio.backend.application.course.CourseReader;
import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;
import es.ulpgc.pamn.dominio.backend.application.course.FindCourse;
import es.ulpgc.pamn.dominio.backend.application.course.ListMyCourses;
import es.ulpgc.pamn.dominio.backend.application.course.SearchCourses;
import es.ulpgc.pamn.dominio.backend.application.course.SuggestCourseTags;
import es.ulpgc.pamn.dominio.backend.application.course.PublishCourse;
import es.ulpgc.pamn.dominio.backend.application.course.PublishCourseVersion;
import es.ulpgc.pamn.dominio.backend.application.course.ValidateCourse;
import es.ulpgc.pamn.dominio.backend.application.course.ValidateCourseVersion;
import es.ulpgc.pamn.dominio.backend.application.opinion.DeleteMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.FindMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.ListCourseOpinions;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.PublishOpinion;
import es.ulpgc.pamn.dominio.backend.application.progress.EnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.SyncProgress;
import es.ulpgc.pamn.dominio.backend.application.progress.UnenrollCourse;
import es.ulpgc.pamn.dominio.backend.application.rating.DeleteMyRating;
import es.ulpgc.pamn.dominio.backend.application.rating.FindMyRating;
import es.ulpgc.pamn.dominio.backend.application.rating.RateCourse;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.application.submission.DownloadSubmissionPhoto;
import es.ulpgc.pamn.dominio.backend.application.submission.ListMySubmissions;
import es.ulpgc.pamn.dominio.backend.application.submission.SubmissionRepository;
import es.ulpgc.pamn.dominio.backend.application.submission.SubmitPhoto;
import es.ulpgc.pamn.dominio.backend.config.DatabaseConfig;
import es.ulpgc.pamn.dominio.backend.config.HttpConfig;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionPolicy;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.rules.CourseValidator;
import es.ulpgc.pamn.dominio.backend.domain.session.SessionToken;
import es.ulpgc.pamn.dominio.backend.infrastructure.course.CourseSchema;
import es.ulpgc.pamn.dominio.backend.infrastructure.course.JacksonCourseReader;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcCourseExistence;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcCourseRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcCourseTagRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcOpinionRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcRatingRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcSessionRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcSubmissionRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.JdbcUserRepository;
import es.ulpgc.pamn.dominio.backend.infrastructure.security.Pbkdf2PasswordHasher;
import com.fasterxml.jackson.core.JacksonException;
import es.ulpgc.pamn.dominio.backend.web.ExceptionHandlers;
import es.ulpgc.pamn.dominio.backend.web.RequireSession;
import es.ulpgc.pamn.dominio.backend.web.SessionController;
import es.ulpgc.pamn.dominio.backend.web.UserController;
import es.ulpgc.pamn.dominio.backend.web.course.CourseCatalogController;
import es.ulpgc.pamn.dominio.backend.web.course.CoursePublicationController;
import es.ulpgc.pamn.dominio.backend.web.course.MyCoursesController;
import es.ulpgc.pamn.dominio.backend.web.opinion.OpinionController;
import es.ulpgc.pamn.dominio.backend.web.progress.ProgressController;
import es.ulpgc.pamn.dominio.backend.web.progress.ProgressRequestReader;
import es.ulpgc.pamn.dominio.backend.web.rating.RatingController;
import es.ulpgc.pamn.dominio.backend.web.submission.MultipartErrors;
import es.ulpgc.pamn.dominio.backend.web.submission.SubmissionController;
import es.ulpgc.pamn.dominio.backend.web.submission.UploadLimit;
import io.javalin.Javalin;
import io.javalin.config.SizeUnit;
import jakarta.servlet.ServletException;

import javax.sql.DataSource;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/** Composition root: el único sitio que conoce las implementaciones concretas y las conecta. */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        Map<String, String> env = System.getenv();
        HttpConfig http = HttpConfig.fromEnvironment(env);
        DataSource dataSource = DatabaseConfig.fromEnvironment(env).dataSource();

        // Una sola instancia de cada pieza compartida: el hasher calcula su hash señuelo al crearse.
        UserRepository userRepository = new JdbcUserRepository(dataSource);
        SessionRepository sessionRepository = new JdbcSessionRepository(dataSource);
        PasswordHasher hasher = Pbkdf2PasswordHasher.withDefaults();
        Clock clock = Clock.systemUTC();

        UserController users = new UserController(
                new RegisterUser(userRepository, hasher, clock, UUID::randomUUID),
                new RenameUser(userRepository),
                new ChangePassword(userRepository, sessionRepository, hasher),
                new DeleteAccount(userRepository, hasher));
        SessionController sessions = new SessionController(
                new LogIn(userRepository, sessionRepository, hasher, SessionPolicy.STANDARD, clock,
                        UUID::randomUUID, SessionToken::generate),
                new LogOut(sessionRepository));
        RequireSession requireSession = new RequireSession(
                new Authenticate(sessionRepository, userRepository, SessionPolicy.STANDARD, clock));

        // Cursos: el schema se compila una sola vez y el lector y el validador se comparten.
        CourseReader courseReader = new JacksonCourseReader(CourseSchema.load());
        CourseInspector courseInspector = new CourseInspector(courseReader, CourseValidator.standard());
        CourseRepository courseRepository = new JdbcCourseRepository(dataSource);
        RatingRepository ratingRepository = new JdbcRatingRepository(dataSource);
        CoursePublicationController coursePublication = new CoursePublicationController(
                new ValidateCourse(courseInspector),
                new ValidateCourseVersion(courseInspector, courseReader, courseRepository),
                new PublishCourse(courseInspector, courseRepository, clock, UUID::randomUUID),
                new PublishCourseVersion(courseInspector, courseReader, courseRepository, ratingRepository, clock));
        CourseCatalogController courseCatalog = new CourseCatalogController(
                new FindCourse(courseRepository, ratingRepository),
                new SearchCourses(courseRepository, clock),
                new SuggestCourseTags(new JdbcCourseTagRepository(dataSource)));
        MyCoursesController myCourses = new MyCoursesController(new ListMyCourses(courseRepository, ratingRepository));
        // Inscripciones: las comparten valorar y opinar (hay que estar inscrito), la sincronización y la baja.
        EnrollmentRepository enrollmentRepository = new JdbcEnrollmentRepository(dataSource);
        RatingController ratingController = new RatingController(
                new RateCourse(courseRepository, ratingRepository, enrollmentRepository, clock),
                new FindMyRating(courseRepository, ratingRepository),
                new DeleteMyRating(courseRepository, ratingRepository));
        OpinionRepository opinionRepository = new JdbcOpinionRepository(dataSource);
        OpinionController opinionController = new OpinionController(
                new PublishOpinion(courseRepository, opinionRepository, enrollmentRepository, clock),
                new FindMyOpinion(courseRepository, opinionRepository),
                new DeleteMyOpinion(courseRepository, opinionRepository),
                new ListCourseOpinions(courseRepository, ratingRepository, opinionRepository));

        // Progreso: el repositorio de inscripciones es el mismo de arriba; el lector es inmutable.
        ProgressController progress = new ProgressController(
                new ProgressRequestReader(),
                new SyncProgress(enrollmentRepository, new JdbcCourseExistence(dataSource), clock),
                new UnenrollCourse(enrollmentRepository));

        // Entregas con foto (docs/tareas/ejercicio-foto.md): comparten el lector de cursos y el repositorio.
        SubmissionRepository submissionRepository = new JdbcSubmissionRepository(dataSource);
        SubmissionController submissions = new SubmissionController(
                new SubmitPhoto(courseRepository, courseReader, submissionRepository, clock, UUID::randomUUID),
                new ListMySubmissions(submissionRepository),
                new DownloadSubmissionPhoto(submissionRepository));

        Javalin.create(config -> {
            config.jetty.port = http.port();
            // 2 MiB (§4.7). Javalin trae 1 000 000 bytes por defecto: sin esto, rechazaría los cursos más grandes.
            config.http.maxRequestSize = CourseContent.MAX_SIZE_BYTES;
            // maxRequestSize no limita el multipart, que por defecto no tiene límite (decisión N). En memoria,
            // no en el disco temporal: cabe de sobra.
            config.jetty.multipartConfig.maxTotalRequestSize(UploadLimit.MAX_REQUEST_BYTES, SizeUnit.BYTES);
            config.jetty.multipartConfig.maxFileSize(UploadLimit.MAX_REQUEST_BYTES, SizeUnit.BYTES);
            config.jetty.multipartConfig.maxInMemoryFileSize(UploadLimit.MAX_REQUEST_BYTES, SizeUnit.BYTES);
            config.routes.post("/api/users", users::register);
            config.routes.post("/api/sessions", sessions::logIn);
            // Rutas protegidas: sin un token válido responden 401 sin llegar al controlador.
            config.routes.get("/api/users/me", requireSession.around(users::me));
            config.routes.patch("/api/users/me", requireSession.around(users::rename));
            config.routes.put("/api/users/me/password", requireSession.around(users::changePassword));
            config.routes.delete("/api/users/me", requireSession.around(users::deleteAccount));
            config.routes.get("/api/users/me/courses", requireSession.around(myCourses::mine));
            config.routes.delete("/api/sessions/current", requireSession.around(sessions::logOut));
            config.routes.post("/api/courses/validate", requireSession.around(coursePublication::validate));
            config.routes.post("/api/courses", requireSession.around(coursePublication::publish));
            config.routes.post("/api/courses/{id}/versions/validate",
                    requireSession.around(coursePublication::validateVersion));
            config.routes.post("/api/courses/{id}/versions", requireSession.around(coursePublication::publishVersion));
            config.routes.put("/api/courses/{id}/ratings/me", requireSession.around(ratingController::rate));
            config.routes.get("/api/courses/{id}/ratings/me", requireSession.around(ratingController::mine));
            config.routes.delete("/api/courses/{id}/ratings/me", requireSession.around(ratingController::deleteMine));
            config.routes.put("/api/courses/{id}/opinions/me", requireSession.around(opinionController::publish));
            config.routes.get("/api/courses/{id}/opinions/me", requireSession.around(opinionController::mine));
            config.routes.delete("/api/courses/{id}/opinions/me", requireSession.around(opinionController::deleteMine));
            config.routes.post("/api/progress/sync", requireSession.around(progress::sync));
            config.routes.delete("/api/progress/enrollments/{courseId}", requireSession.around(progress::unenroll));
            config.routes.post("/api/courses/{id}/exercises/{exerciseId}/submissions",
                    requireSession.around(submissions::submit));
            config.routes.get("/api/submissions/mine", requireSession.around(submissions::mine));
            config.routes.get("/api/submissions/{id}/photo", requireSession.around(submissions::photo));
            // Consulta pública: buscar y descargar cursos no necesita sesión.
            config.routes.get("/api/courses", courseCatalog::search);
            // Antes que /{id}: si no, «tags» se leería como el id de un curso y daría 404.
            config.routes.get("/api/courses/tags", courseCatalog::tags);
            config.routes.get("/api/courses/{id}", courseCatalog::latest);
            config.routes.get("/api/courses/{id}/versions/{version}", courseCatalog::version);
            config.routes.get("/api/courses/{id}/opinions", opinionController::list);
            config.routes.exception(JacksonException.class, ExceptionHandlers::invalidJson);
            config.routes.exception(ServletException.class, MultipartErrors::unreadable);
        }).start();
    }
}
