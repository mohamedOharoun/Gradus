package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Los desenlaces de los casos de uso de opiniones (mismo patrón que {@code RatingOutcome}): cada record
 * implementa solo los resultados en los que puede aparecer, así borrar nunca da, por ejemplo,
 * {@code OwnCourse}.
 */
public final class OpinionOutcome {

    private OpinionOutcome() {
    }

    /** 200: la opinión tal como ha quedado guardada. */
    public record Published(SavedOpinion opinion) implements PublishOpinionResult {
        public Published {
            Objects.requireNonNull(opinion, "opinion");
        }
    }

    /** 400: el texto no es válido. */
    public record Rejected(List<ValidationError> errors) implements PublishOpinionResult {
        public Rejected {
            errors = List.copyOf(errors);
        }
    }

    /** 403: el autor no puede opinar sobre su propio curso. */
    public record OwnCourse(UUID courseId) implements PublishOpinionResult {
    }

    /** 403: quien opina no está inscrito en el curso. */
    public record NotEnrolled(UUID courseId) implements PublishOpinionResult {
    }

    /** 404. */
    public record CourseNotFound(UUID courseId) implements PublishOpinionResult, FindMyOpinionResult,
            DeleteMyOpinionResult, ListCourseOpinionsResult {
    }

    /** 200: la opinión del usuario, o vacío si no ha opinado (no es un error). */
    public record Found(Optional<SavedOpinion> opinion) implements FindMyOpinionResult {
        public Found {
            Objects.requireNonNull(opinion, "opinion");
        }
    }

    /** 204: el usuario se ha quedado sin opinión en ese curso, la tuviera antes o no. */
    public record Deleted() implements DeleteMyOpinionResult {
    }

    /** 200: el resumen y el histograma de las valoraciones, y una página de opiniones. */
    public record Listed(RatingSummary rating, RatingDistribution distribution, Page<CourseOpinion> opinions)
            implements ListCourseOpinionsResult {
        public Listed {
            Objects.requireNonNull(rating, "rating");
            Objects.requireNonNull(distribution, "distribution");
            Objects.requireNonNull(opinions, "opinions");
        }
    }

    /** 400: todos los parámetros de la consulta que no son válidos. */
    public record InvalidQuery(List<ValidationError> errors) implements ListCourseOpinionsResult {
        public InvalidQuery {
            errors = List.copyOf(errors);
        }
    }
}
