package es.ulpgc.pamn.dominio.backend.web.course;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.web.ErrorResponse;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

/**
 * El 404 {@code COURSE_NOT_FOUND} de las rutas que cuelgan de un curso, para que todos los controladores
 * respondan igual. Las rutas de entregas tienen su propia respuesta en {@code SubmissionReplies}.
 */
public final class CourseErrors {

    private CourseErrors() {
    }

    /** No existe el curso. {@code field} es el parámetro de la ruta que lo nombraba. */
    public static void notFound(Context ctx, String field) {
        reply(ctx, missingCourse(field));
    }

    /** No existe el curso o, existiendo, no tiene esa versión. */
    public static void versionNotFound(Context ctx) {
        reply(ctx, missingVersion());
    }

    static ErrorResponse missingCourse(String field) {
        return ErrorResponse.of(field, ErrorCode.COURSE_NOT_FOUND, "No existe ese curso.");
    }

    static ErrorResponse missingVersion() {
        return ErrorResponse.of("version", ErrorCode.COURSE_NOT_FOUND, "No existe ese curso o esa versión.");
    }

    private static void reply(Context ctx, ErrorResponse body) {
        ctx.status(HttpStatus.NOT_FOUND).json(body);
    }
}
