package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.application.AuthenticationResult;
import es.ulpgc.pamn.dominio.backend.application.rating.DeleteMyRating;
import es.ulpgc.pamn.dominio.backend.application.rating.FindMyRating;
import es.ulpgc.pamn.dominio.backend.application.rating.FindMyRatingResult;
import es.ulpgc.pamn.dominio.backend.application.rating.RateCourse;
import es.ulpgc.pamn.dominio.backend.application.rating.RateCourseResult;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.web.ErrorResponse;
import es.ulpgc.pamn.dominio.backend.web.ExceptionHandlers;
import es.ulpgc.pamn.dominio.backend.web.RequestBody;
import es.ulpgc.pamn.dominio.backend.web.course.CourseErrors;
import es.ulpgc.pamn.dominio.backend.web.course.PathIds;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Traduce HTTP ↔ casos de uso de valoraciones. Sin reglas de negocio: lee el id y el cuerpo y elige la
 * respuesta con un {@code switch} sin {@code default} sobre cada resultado sellado, de modo que si se añade un
 * resultado, el compilador avisa. Las tres rutas están protegidas con {@code RequireSession}: la nota es
 * siempre la del usuario de la sesión.
 */
public final class RatingController {

    private final RateCourse rateCourse;
    private final FindMyRating findMyRating;
    private final DeleteMyRating deleteMyRating;

    public RatingController(RateCourse rateCourse, FindMyRating findMyRating, DeleteMyRating deleteMyRating) {
        this.rateCourse = Objects.requireNonNull(rateCourse, "rateCourse");
        this.findMyRating = Objects.requireNonNull(findMyRating, "findMyRating");
        this.deleteMyRating = Objects.requireNonNull(deleteMyRating, "deleteMyRating");
    }

    /**
     * {@code PUT /api/courses/{id}/ratings/me}: 200, 400, 403 o 404. Un {@code {id}} que no es un UUID da 404
     * sin leer el cuerpo; un cuerpo que no es JSON válido, o es literalmente {@code null}, da 400
     * {@code MALFORMED_BODY} (lo responden {@code ExceptionHandlers} y {@link RequestBody}) antes de consultar el
     * curso.
     */
    public void rate(Context ctx, AuthenticationResult.Authenticated authenticated) {
        Optional<UUID> courseId = PathIds.courseId(ctx.pathParam("id"));
        if (courseId.isEmpty()) {
            CourseErrors.notFound(ctx, "id");
            return;
        }
        Optional<RateCourseRequest> request = RequestBody.read(ctx, RateCourseRequest.class);
        if (request.isEmpty()) {
            ExceptionHandlers.malformedBody(ctx);
            return;
        }
        RateCourseResult result = rateCourse.rate(authenticated.user().id(), courseId.get(), request.get().stars());
        switch (result) {
            case RatingOutcome.Rated rated -> ctx.json(RateCourseResponse.from(rated.score(), rated.summary()));
            case RatingOutcome.Rejected rejected -> ctx.status(HttpStatus.BAD_REQUEST)
                    .json(new ErrorResponse(rejected.errors()));
            case RatingOutcome.OwnCourse ignored -> ctx.status(HttpStatus.FORBIDDEN).json(ErrorResponse.of(
                    "id", ErrorCode.CANNOT_RATE_OWN_COURSE, "No puedes valorar tu propio curso."));
            case RatingOutcome.NotEnrolled ignored -> ctx.status(HttpStatus.FORBIDDEN).json(ErrorResponse.of(
                    "id", ErrorCode.NOT_ENROLLED, "Debes estar inscrito en el curso para valorarlo."));
            case RatingOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
        }
    }

    /** {@code GET /api/courses/{id}/ratings/me}: 200 (con la nota o con {@code null}) o 404. */
    public void mine(Context ctx, AuthenticationResult.Authenticated authenticated) {
        Optional<UUID> courseId = PathIds.courseId(ctx.pathParam("id"));
        if (courseId.isEmpty()) {
            CourseErrors.notFound(ctx, "id");
            return;
        }
        FindMyRatingResult result = findMyRating.find(authenticated.user().id(), courseId.get());
        switch (result) {
            case RatingOutcome.Found found -> ctx.json(MyRatingResponse.from(found.score()));
            case RatingOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
        }
    }

    /** {@code DELETE /api/courses/{id}/ratings/me}: 204 sin cuerpo (hubiera nota o no) o 404. */
    public void deleteMine(Context ctx, AuthenticationResult.Authenticated authenticated) {
        Optional<UUID> courseId = PathIds.courseId(ctx.pathParam("id"));
        if (courseId.isEmpty()) {
            CourseErrors.notFound(ctx, "id");
            return;
        }
        switch (deleteMyRating.delete(authenticated.user().id(), courseId.get())) {
            case RatingOutcome.Deleted ignored -> ctx.status(HttpStatus.NO_CONTENT);
            case RatingOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
        }
    }
}
