package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;
import es.ulpgc.pamn.dominio.backend.application.course.PageParameters;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: las opiniones de un curso junto con el resumen y el histograma de sus valoraciones. Primero se
 * validan los parámetros (400, todos juntos y en orden {@code sort}, {@code page}, {@code size}) y después se
 * comprueba que el curso existe (404).
 */
public final class ListCourseOpinions {

    private record Criteria(OpinionSort sort, PageRequest page) {
    }

    private final CourseRepository courses;
    private final RatingRepository ratings;
    private final OpinionRepository opinions;

    public ListCourseOpinions(CourseRepository courses, RatingRepository ratings, OpinionRepository opinions) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.opinions = Objects.requireNonNull(opinions, "opinions");
    }

    public ListCourseOpinionsResult list(UUID courseId, ListOpinionsQuery query) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(query, "query");
        return Result.combine(OpinionSort.parse(query.sort()), PageParameters.parse(query.page(), query.size()),
                        Criteria::new)
                .fold(OpinionOutcome.InvalidQuery::new, criteria -> read(courseId, criteria));
    }

    private ListCourseOpinionsResult read(UUID courseId, Criteria criteria) {
        if (courses.findAuthorId(courseId).isEmpty()) {
            return new OpinionOutcome.CourseNotFound(courseId);
        }
        return new OpinionOutcome.Listed(
                ratings.summaryOf(courseId),
                ratings.distributionOf(courseId),
                opinions.list(courseId, criteria.sort(), criteria.page().page(), criteria.page().size()));
    }
}
