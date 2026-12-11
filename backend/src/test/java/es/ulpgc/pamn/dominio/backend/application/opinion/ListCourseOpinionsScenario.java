package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Listed;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import org.junit.jupiter.api.BeforeEach;

import java.time.Duration;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** Un curso publicado y atajos para opinar, valorar y listar, comunes a los tests del listado. */
abstract class ListCourseOpinionsScenario {

    final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    final InMemoryOpinionRepository opinions = new InMemoryOpinionRepository(NAMES, ratings);
    final ListCourseOpinions listCourseOpinions = new ListCourseOpinions(courses, ratings, opinions);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
    }

    /** Opina {@code after} después del instante inicial. */
    void opine(UUID user, Duration after) {
        opinions.save(COURSE_ID, user, new OpinionComment("Bien"), START.plus(after));
    }

    void rate(UUID user, int halfStars) {
        ratings.save(COURSE_ID, user, new RatingScore(halfStars), START);
    }

    Listed listed(String sort, String page, String size) {
        return assertInstanceOf(Listed.class,
                listCourseOpinions.list(COURSE_ID, new ListOpinionsQuery(sort, page, size)));
    }
}
