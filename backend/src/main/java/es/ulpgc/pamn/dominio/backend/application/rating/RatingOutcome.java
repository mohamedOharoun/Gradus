package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Los desenlaces de valorar, consultar y borrar la nota propia, compartidos por {@link RateCourseResult},
 * {@link FindMyRatingResult} y {@link DeleteMyRatingResult} (mismo patrón que {@code Publication}): cada
 * record implementa solo los resultados en los que puede aparecer, así consultar nunca da, por ejemplo,
 * {@code OwnCourse}.
 */
public final class RatingOutcome {

    private RatingOutcome() {
    }

    /** 200: la nota queda guardada y el resumen ya la incluye. */
    public record Rated(RatingScore score, RatingSummary summary) implements RateCourseResult {
        public Rated {
            Objects.requireNonNull(score, "score");
            Objects.requireNonNull(summary, "summary");
        }
    }

    /** 400: la nota no está en la escala. */
    public record Rejected(List<ValidationError> errors) implements RateCourseResult {
        public Rejected {
            errors = List.copyOf(errors);
        }
    }

    /** 403: el autor no puede valorar su propio curso. */
    public record OwnCourse(UUID courseId) implements RateCourseResult {
    }

    /** 403: quien valora no está inscrito en el curso. */
    public record NotEnrolled(UUID courseId) implements RateCourseResult {
    }

    /** 404. */
    public record CourseNotFound(UUID courseId) implements RateCourseResult, FindMyRatingResult, DeleteMyRatingResult {
    }

    /** 204: la nota ya no existe (la hubiera o no). */
    public record Deleted() implements DeleteMyRatingResult {
    }

    /** 200: la nota del usuario, o vacío si aún no ha valorado (no es un error). */
    public record Found(Optional<RatingScore> score) implements FindMyRatingResult {
        public Found {
            Objects.requireNonNull(score, "score");
        }
    }
}
