package es.ulpgc.pamn.dominio.backend.application.opinion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_3;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_HIGH_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los tres órdenes, las opiniones sin nota al final y los desempates. */
class ListCourseOpinionsOrderTest extends ListCourseOpinionsScenario {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private List<UUID> order(String sort) {
        return listed(sort, null, null).opinions().items().stream().map(opinion -> opinion.author().id()).toList();
    }

    /** READER_1 (el más antiguo) puntúa 5, READER_2 no puntúa y READER_3 (el más reciente) puntúa 2. */
    private void threeOpinions() {
        opine(READER_1, Duration.ZERO);
        opine(READER_2, MINUTE);
        opine(READER_3, MINUTE.multipliedBy(2));
        rate(READER_1, 10);
        rate(READER_3, 4);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "recent")
    void recentPutsTheLastEditedFirst(String sort) {
        threeOpinions();

        assertEquals(List.of(READER_3, READER_2, READER_1), order(sort));
    }

    @Test
    void editingAnOpinionMovesItToTheTop() {
        threeOpinions();
        opine(READER_1, MINUTE.multipliedBy(3));

        assertEquals(List.of(READER_1, READER_3, READER_2), order("recent"));
    }

    @Test
    void highestPutsTheBestScoreFirstAndTheUnratedLast() {
        threeOpinions();

        assertEquals(List.of(READER_1, READER_3, READER_2), order("highest"));
    }

    @Test
    void lowestPutsTheWorstScoreFirstAndTheUnratedAlsoLast() {
        threeOpinions();

        assertEquals(List.of(READER_3, READER_1, READER_2), order("lowest"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"highest", "lowest"})
    void theSameScoreIsOrderedByTheLastEdit(String sort) {
        opine(READER_1, Duration.ZERO);
        opine(READER_2, MINUTE);
        rate(READER_1, 8);
        rate(READER_2, 8);

        assertEquals(List.of(READER_2, READER_1), order(sort));
    }

    @ParameterizedTest
    @ValueSource(strings = {"highest", "lowest"})
    void theUnratedAreOrderedByTheLastEdit(String sort) {
        opine(READER_1, Duration.ZERO);
        opine(READER_2, MINUTE);

        assertEquals(List.of(READER_2, READER_1), order(sort));
    }

    @ParameterizedTest
    @ValueSource(strings = {"recent", "highest", "lowest"})
    void theLastTieBreakIsTheUserIdAsText(String sort) {
        // Mismo instante y sin nota: decide el id, como en PostgreSQL (UUID.compareTo pondría delante el «f…»).
        opine(READER_HIGH_ID, Duration.ZERO);
        opine(READER_2, Duration.ZERO);
        opine(READER_1, Duration.ZERO);

        assertEquals(List.of(READER_1, READER_2, READER_HIGH_ID), order(sort));
    }

    @Test
    void theOrderIsAppliedBeforeCuttingThePage() {
        threeOpinions();

        assertEquals(READER_1,
                listed("highest", "0", "1").opinions().items().getFirst().author().id());
    }
}
