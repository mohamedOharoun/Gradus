package es.ulpgc.pamn.dominio.backend.web.course;

import es.ulpgc.pamn.dominio.backend.application.course.FindCourse;
import es.ulpgc.pamn.dominio.backend.application.course.RatedCourseVersion;
import es.ulpgc.pamn.dominio.backend.application.course.SearchCourses;
import es.ulpgc.pamn.dominio.backend.application.course.SearchCoursesQuery;
import es.ulpgc.pamn.dominio.backend.application.course.SearchResult;
import es.ulpgc.pamn.dominio.backend.application.course.SuggestCourseTags;
import es.ulpgc.pamn.dominio.backend.web.ErrorResponse;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.Objects;
import java.util.Optional;

/**
 * Traduce HTTP ↔ casos de uso de consulta (§4.3). Las cuatro rutas son públicas: buscar y descargar cursos no
 * necesita sesión. Sin reglas de negocio: los parámetros se pasan tal como llegan.
 */
public final class CourseCatalogController {

    private final FindCourse findCourse;
    private final SearchCourses searchCourses;
    private final SuggestCourseTags suggestCourseTags;

    public CourseCatalogController(FindCourse findCourse, SearchCourses searchCourses,
                                   SuggestCourseTags suggestCourseTags) {
        this.findCourse = Objects.requireNonNull(findCourse, "findCourse");
        this.searchCourses = Objects.requireNonNull(searchCourses, "searchCourses");
        this.suggestCourseTags = Objects.requireNonNull(suggestCourseTags, "suggestCourseTags");
    }

    /** {@code GET /api/courses/tags?q=}: siempre 200; {@code q} ausente o en blanco da las más frecuentes. */
    public void tags(Context ctx) {
        ctx.json(CourseTagListResponse.from(suggestCourseTags.suggest(ctx.queryParam("q"))));
    }

    /**
     * {@code GET /api/courses?q=&tag=&language=&author=&published=&sort=&dir=&page=&size=}: 200 o 400.
     * {@code tag} puede repetirse.
     */
    public void search(Context ctx) {
        SearchCoursesQuery query = new SearchCoursesQuery(ctx.queryParam("q"), ctx.queryParams("tag"),
                ctx.queryParam("language"), ctx.queryParam("author"), ctx.queryParam("published"),
                ctx.queryParam("sort"), ctx.queryParam("dir"), ctx.queryParam("page"), ctx.queryParam("size"));
        switch (searchCourses.search(query)) {
            case SearchResult.Found found -> ctx.json(CoursePageResponse.from(found.page()));
            case SearchResult.Rejected rejected -> ctx.status(HttpStatus.BAD_REQUEST)
                    .json(new ErrorResponse(rejected.errors()));
        }
    }

    /** {@code GET /api/courses/{id}}: la última versión, con contenido; 404. */
    public void latest(Context ctx) {
        respond(ctx, PathIds.courseId(ctx.pathParam("id")).flatMap(findCourse::latest),
                () -> CourseErrors.notFound(ctx, "id"));
    }

    /** {@code GET /api/courses/{id}/versions/{version}}: una versión concreta, con contenido; 404. */
    public void version(Context ctx) {
        Optional<RatedCourseVersion> found = PathIds.courseId(ctx.pathParam("id"))
                .flatMap(id -> PathIds.version(ctx.pathParam("version")).flatMap(number -> findCourse.version(id, number)));
        respond(ctx, found, () -> CourseErrors.versionNotFound(ctx));
    }

    private static void respond(Context ctx, Optional<RatedCourseVersion> version, Runnable notFound) {
        version.ifPresentOrElse(found -> ctx.json(CourseVersionResponse.from(found)), notFound);
    }
}
