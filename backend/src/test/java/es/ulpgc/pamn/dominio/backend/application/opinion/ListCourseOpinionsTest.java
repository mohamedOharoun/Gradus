package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Listed;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_3;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Listar: qué contiene la respuesta, cómo se combinan opiniones y notas y cómo se pagina. */
class ListCourseOpinionsTest extends ListCourseOpinionsScenario {

    private static List<UUID> authors(Listed listed) {
        return listed.opinions().items().stream().map(opinion -> opinion.author().id()).toList();
    }

    @Test
    void aCourseWithoutOpinionsNorRatingsIsEmpty() {
        Listed listed = listed(null, null, null);

        assertEquals(RatingSummary.NONE, listed.rating());
        assertEquals(RatingDistribution.EMPTY, listed.distribution());
        assertEquals(List.of(), listed.opinions().items());
        assertEquals(0, listed.opinions().total());
        assertEquals(PageRequest.first(), listed.opinions().request());
    }

    @Test
    void eachOpinionCarriesItsAuthorItsDatesAndItsStars() {
        opine(READER_1, Duration.ZERO);
        opinions.save(COURSE_ID, READER_1, new OpinionComment("Genial"), START.plusSeconds(60));
        rate(READER_1, 10);

        CourseOpinion expected = new CourseOpinion(new OpinionAuthor(READER_1, "Laura M."),
                Optional.of(new RatingScore(10)), new OpinionComment("Genial"), START, START.plusSeconds(60));

        assertEquals(List.of(expected), listed(null, null, null).opinions().items());
    }

    @Test
    void anOpinionWithoutRatingHasNoStarsAndDoesNotChangeTheRating() {
        opine(READER_1, Duration.ZERO);
        rate(READER_2, 8);

        Listed listed = listed(null, null, null);

        assertEquals(Optional.empty(), listed.opinions().items().getFirst().stars());
        assertEquals(new RatingSummary(1, 8), listed.rating());
        assertEquals(new RatingDistribution(0, 0, 0, 1, 0), listed.distribution());
    }

    @Test
    void ratingsWithoutOpinionCountInTheRatingButAreNotListed() {
        opine(READER_1, Duration.ZERO);
        rate(READER_1, 10);
        rate(READER_2, 4);
        rate(READER_3, 4);

        Listed listed = listed(null, null, null);

        assertEquals(1, listed.opinions().total());
        assertEquals(3, listed.rating().count());
        assertEquals(new RatingDistribution(0, 2, 0, 0, 1), listed.distribution());
        assertEquals(List.of(READER_1), authors(listed));
    }

    @Test
    void thereCanBeMoreOpinionsThanRatings() {
        opine(READER_1, Duration.ZERO);
        opine(READER_2, Duration.ofMinutes(1));

        Listed listed = listed(null, null, null);

        assertEquals(2, listed.opinions().total());
        assertEquals(0, listed.rating().count());
    }

    @Test
    void theOpinionsOfOtherCoursesAreNotListed() {
        opinions.save(OTHER_COURSE_ID, READER_1, new OpinionComment("Otro"), START);

        assertEquals(0, listed(null, null, null).opinions().total());
    }

    @Test
    void thePagesSplitTheOpinionsAndKeepTheTotal() {
        opine(READER_1, Duration.ofMinutes(1));
        opine(READER_2, Duration.ofMinutes(2));
        opine(READER_3, Duration.ofMinutes(3));

        Listed first = listed(null, "0", "2");
        Listed second = listed(null, "1", "2");

        assertEquals(List.of(READER_3, READER_2), authors(first));
        assertEquals(List.of(READER_1), authors(second));
        assertEquals(3, second.opinions().total());
        assertEquals(new PageRequest(1, 2), second.opinions().request());
    }

    @Test
    void aPageBeyondTheLastOneIsEmptyButKeepsTheTotal() {
        opine(READER_1, Duration.ZERO);

        Listed listed = listed(null, "7", "2");

        assertEquals(List.of(), listed.opinions().items());
        assertEquals(1, listed.opinions().total());
    }
}
