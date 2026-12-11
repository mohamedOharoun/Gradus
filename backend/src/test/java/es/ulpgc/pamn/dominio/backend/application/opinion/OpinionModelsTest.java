package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Found;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.InvalidQuery;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Listed;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Published;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Rejected;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Invariantes de los modelos y de los resultados: sin huecos y con listas que nadie puede cambiar. */
class OpinionModelsTest {

    private static final OpinionComment TEXT = new OpinionComment("Bien");
    private static final OpinionAuthor LAURA = new OpinionAuthor(READER_1, "Laura M.");
    private static final Page<CourseOpinion> NO_OPINIONS = new Page<>(List.of(), PageRequest.first(), 0);

    private static void assertAllRejected(List<Executable> constructions) {
        constructions.forEach(construction -> assertThrows(NullPointerException.class, construction));
    }

    @Test
    void theModelsHaveNoNullFields() {
        assertAllRejected(List.of(
                () -> new SavedOpinion(null, START, START),
                () -> new SavedOpinion(TEXT, null, START),
                () -> new SavedOpinion(TEXT, START, null),
                () -> new OpinionAuthor(null, "Laura M."),
                () -> new OpinionAuthor(READER_1, null),
                () -> new CourseOpinion(null, Optional.empty(), TEXT, START, START),
                () -> new CourseOpinion(LAURA, null, TEXT, START, START),
                () -> new CourseOpinion(LAURA, Optional.empty(), null, START, START),
                () -> new CourseOpinion(LAURA, Optional.empty(), TEXT, null, START),
                () -> new CourseOpinion(LAURA, Optional.empty(), TEXT, START, null)));
    }

    @Test
    void theResultsHaveNoNullFields() {
        assertAllRejected(List.of(
                () -> new Published(null),
                () -> new Found(null),
                () -> new Rejected(null),
                () -> new InvalidQuery(null),
                () -> new Listed(null, RatingDistribution.EMPTY, NO_OPINIONS),
                () -> new Listed(RatingSummary.NONE, null, NO_OPINIONS),
                () -> new Listed(RatingSummary.NONE, RatingDistribution.EMPTY, null)));
    }

    @Test
    void theErrorListsAreCopied() {
        List<ValidationError> errors =
                new ArrayList<>(List.of(new ValidationError("sort", ErrorCode.INVALID_PARAMETER, "mal")));
        Rejected rejected = new Rejected(errors);
        InvalidQuery invalid = new InvalidQuery(errors);

        errors.clear();

        assertEquals(1, rejected.errors().size());
        assertEquals(1, invalid.errors().size());
        assertThrows(UnsupportedOperationException.class, () -> invalid.errors().clear());
    }
}
