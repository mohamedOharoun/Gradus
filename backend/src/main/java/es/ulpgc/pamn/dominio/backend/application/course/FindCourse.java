package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Caso de uso: leer un curso publicado con su contenido, en su última versión o en una concreta (§4.3). */
public final class FindCourse {

    private final CourseRepository repository;
    private final RatingRepository ratings;

    public FindCourse(CourseRepository repository, RatingRepository ratings) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
    }

    public Optional<RatedCourseVersion> latest(UUID courseId) {
        return repository.findLatest(courseId).map(this::withRating);
    }

    /** Una versión que no es un entero positivo no existe: ni se pregunta al repositorio. */
    public Optional<RatedCourseVersion> version(UUID courseId, int version) {
        return version < CourseSummary.FIRST_VERSION
                ? Optional.empty()
                : repository.findVersion(courseId, version).map(this::withRating);
    }

    /** Las valoraciones son del curso, no de la versión (decisión C). Solo se consulta si existe. */
    private RatedCourseVersion withRating(CourseVersion found) {
        return new RatedCourseVersion(found, ratings.summaryOf(found.summary().id()));
    }
}
