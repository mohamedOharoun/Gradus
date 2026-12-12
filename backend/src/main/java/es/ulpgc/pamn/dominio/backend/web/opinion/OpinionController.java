package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.application.AuthenticationResult;
import es.ulpgc.pamn.dominio.backend.application.opinion.DeleteMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.FindMyOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.ListCourseOpinions;
import es.ulpgc.pamn.dominio.backend.application.opinion.ListOpinionsQuery;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome;
import es.ulpgc.pamn.dominio.backend.application.opinion.PublishOpinion;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.web.ErrorResponse;
import es.ulpgc.pamn.dominio.backend.web.ExceptionHandlers;
import es.ulpgc.pamn.dominio.backend.web.RequestBody;
import es.ulpgc.pamn.dominio.backend.web.course.CourseErrors;
import es.ulpgc.pamn.dominio.backend.web.course.PathIds;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Traduce HTTP ↔ casos de uso de opiniones. Sin reglas de negocio: lee el id, el cuerpo y los parámetros y
 * elige la respuesta con un {@code switch} sin {@code default} sobre cada resultado sellado. Las rutas
 * {@code /me} están protegidas con {@code RequireSession}; el listado es público.
 */
public final class OpinionController {

    private final PublishOpinion publishOpinion;
    private final FindMyOpinion findMyOpinion;
    private final DeleteMyOpinion deleteMyOpinion;
    private final ListCourseOpinions listCourseOpinions;

    public OpinionController(PublishOpinion publishOpinion, FindMyOpinion findMyOpinion,
                             DeleteMyOpinion deleteMyOpinion, ListCourseOpinions listCourseOpinions) {
        this.publishOpinion = Objects.requireNonNull(publishOpinion, "publishOpinion");
        this.findMyOpinion = Objects.requireNonNull(findMyOpinion, "findMyOpinion");
        this.deleteMyOpinion = Objects.requireNonNull(deleteMyOpinion, "deleteMyOpinion");
        this.listCourseOpinions = Objects.requireNonNull(listCourseOpinions, "listCourseOpinions");
    }

    /**
     * {@code PUT /api/courses/{id}/opinions/me}: 200, 400, 403 o 404. Un {@code {id}} que no es un UUID da 404
     * sin leer el cuerpo; un cuerpo ilegible da 400 {@code MALFORMED_BODY} antes de consultar el curso.
     */
    public void publish(Context ctx, AuthenticationResult.Authenticated authenticated) {
        forCourse(ctx, courseId -> RequestBody.read(ctx, PublishOpinionRequest.class).ifPresentOrElse(
                request -> publish(ctx, authenticated.user().id(), courseId, request.comment()),
                () -> ExceptionHandlers.malformedBody(ctx)));
    }

    /** {@code GET /api/courses/{id}/opinions/me}: 200 (con la opinión o con sus campos a {@code null}) o 404. */
    public void mine(Context ctx, AuthenticationResult.Authenticated authenticated) {
        forCourse(ctx, courseId -> {
            switch (findMyOpinion.find(authenticated.user().id(), courseId)) {
                case OpinionOutcome.Found found -> ctx.json(MyOpinionResponse.from(found.opinion()));
                case OpinionOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
            }
        });
    }

    /** {@code DELETE /api/courses/{id}/opinions/me}: 204 (hubiera opinión o no) o 404. */
    public void deleteMine(Context ctx, AuthenticationResult.Authenticated authenticated) {
        forCourse(ctx, courseId -> {
            switch (deleteMyOpinion.delete(authenticated.user().id(), courseId)) {
                case OpinionOutcome.Deleted ignored -> ctx.status(HttpStatus.NO_CONTENT);
                case OpinionOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
            }
        });
    }

    /** {@code GET /api/courses/{id}/opinions?sort=&page=&size=}: 200, 400 o 404. */
    public void list(Context ctx) {
        forCourse(ctx, courseId -> {
            ListOpinionsQuery query = new ListOpinionsQuery(
                    ctx.queryParam("sort"), ctx.queryParam("page"), ctx.queryParam("size"));
            switch (listCourseOpinions.list(courseId, query)) {
                case OpinionOutcome.Listed listed -> ctx.json(OpinionPageResponse.from(listed));
                case OpinionOutcome.InvalidQuery invalid -> ctx.status(HttpStatus.BAD_REQUEST)
                        .json(new ErrorResponse(invalid.errors()));
                case OpinionOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
            }
        });
    }

    private void publish(Context ctx, UUID userId, UUID courseId, String comment) {
        switch (publishOpinion.publish(userId, courseId, comment)) {
            case OpinionOutcome.Published published -> ctx.json(MyOpinionResponse.from(published.opinion()));
            case OpinionOutcome.Rejected rejected -> ctx.status(HttpStatus.BAD_REQUEST)
                    .json(new ErrorResponse(rejected.errors()));
            case OpinionOutcome.OwnCourse ignored -> ctx.status(HttpStatus.FORBIDDEN).json(ErrorResponse.of(
                    "id", ErrorCode.CANNOT_OPINE_OWN_COURSE, "No puedes opinar sobre tu propio curso."));
            case OpinionOutcome.NotEnrolled ignored -> ctx.status(HttpStatus.FORBIDDEN).json(ErrorResponse.of(
                    "id", ErrorCode.NOT_ENROLLED, "Debes estar inscrito en el curso para opinar sobre él."));
            case OpinionOutcome.CourseNotFound ignored -> CourseErrors.notFound(ctx, "id");
        }
    }

    /** Ejecuta {@code action} con el id de la ruta, o responde 404 si no es un UUID. */
    private static void forCourse(Context ctx, Consumer<UUID> action) {
        PathIds.courseId(ctx.pathParam("id"))
                .ifPresentOrElse(action, () -> CourseErrors.notFound(ctx, "id"));
    }
}
