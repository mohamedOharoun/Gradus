package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: los cursos publicados por el usuario autenticado (docs/tareas/subida-cursos.md, paso 1a).
 * Devuelve únicamente la última versión de cada curso junto con el resumen de sus valoraciones, sin cargar el
 * JSON completo de hasta 2 MiB.
 */
public final class ListMyCourses {

    private final CourseRepository courses;
    private final RatingRepository ratings;

    public ListMyCourses(CourseRepository courses, RatingRepository ratings) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
    }

    /** {@code authorId} sale de la sesión: cada usuario solo lista sus propios cursos. */
    public List<RatedCourse> list(UUID authorId) {
        Objects.requireNonNull(authorId, "authorId");
        List<CourseSummary> found = courses.findByAuthor(authorId);
        if (found.isEmpty()) {
            return List.of();
        }
        Map<UUID, RatingSummary> summaries = ratings.summariesOf(found.stream().map(CourseSummary::id).toList());
        return found.stream()
                .map(course -> new RatedCourse(course, summaries.getOrDefault(course.id(), RatingSummary.NONE)))
                .toList();
    }
}
