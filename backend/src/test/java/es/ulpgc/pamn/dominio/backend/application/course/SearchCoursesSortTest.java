package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.TestCourses.course;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** El orden de la búsqueda (§4.5): {@code sort} y {@code dir}, con la media bayesiana de las valoraciones. */
class SearchCoursesSortTest {

    static final Instant MONDAY = Instant.parse("2026-11-16T09:00:00Z");
    static final Instant TUESDAY = Instant.parse("2026-11-17T09:00:00Z");
    static final Instant WEDNESDAY = Instant.parse("2026-11-18T09:00:00Z");
    static final Instant NOW = Instant.parse("2026-11-22T10:00:00Z");

    /** Con el mismo instante, «7…» va antes que «8…» como texto, pero después según {@code UUID.compareTo}. */
    static final UUID SEVEN = UUID.fromString("70000000-0000-0000-0000-000000000001");
    static final UUID EIGHT = UUID.fromString("80000000-0000-0000-0000-000000000001");

    static final UUID A = id(1);
    static final UUID B = id(2);
    static final UUID C = id(3);
    static final UUID D = id(4);
    static final UUID E = id(5);

    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final InMemoryCourseRepository repository = new InMemoryCourseRepository(ratings);
    private final SearchCourses searchCourses = new SearchCourses(repository, new AdjustableClock(NOW));
    private int voters;

    static UUID id(int n) {
        return new UUID(0, n);
    }

    static SearchCoursesQuery sorted(String sort, String dir) {
        return new SearchCoursesQuery(null, List.of(), null, null, null, sort, dir, null, null);
    }

    static SearchCoursesQuery paged(String sort, String dir, int page, int size) {
        return new SearchCoursesQuery(null, List.of(), null, null, null, sort, dir, String.valueOf(page),
                String.valueOf(size));
    }

    static void publish(InMemoryCourseRepository target, UUID id, Instant at) {
        target.create(id, AUTHOR, CourseVersionDraft.of(course().title("Curso " + id).build(),
                new CourseContent(id + " v1"), at));
    }

    void publish(UUID id, Instant at) {
        publish(repository, id, at);
    }

    /** Una valoración de cada una de las medias estrellas dadas, de lectores distintos. */
    void rate(UUID course, int... halfStars) {
        for (int value : halfStars) {
            ratings.save(course, id(1000 + voters++), new RatingScore(value), NOW);
        }
    }

    Page<RatedCourse> found(SearchCoursesQuery query) {
        return assertInstanceOf(SearchResult.Found.class, searchCourses.search(query)).page();
    }

    List<UUID> ids(SearchCoursesQuery query) {
        return found(query).items().stream().map(rated -> rated.course().id()).toList();
    }

    SearchResult.Rejected rejected(SearchCoursesQuery query) {
        return assertInstanceOf(SearchResult.Rejected.class, searchCourses.search(query), query.toString());
    }

    @Test
    void missingOrBlankSortAndDirectionMeanDateDescending() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);
        publish(C, TUESDAY);

        assertEquals(List.of(B, C, A), ids(sorted(null, null)));
        assertEquals(List.of(B, C, A), ids(sorted(" ", "")));
        assertEquals(List.of(B, C, A), ids(sorted("date", "desc")));
    }

    @Test
    void theParametersAcceptSurroundingSpaces() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);

        assertEquals(List.of(A, B), ids(sorted(" date ", " asc ")));
    }

    @Test
    void dateAscendingGoesFromTheOldestToTheNewest() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);
        publish(C, TUESDAY);

        assertEquals(List.of(A, C, B), ids(sorted("date", "asc")));
    }

    @Test
    void dateAscendingResolvesAnInstantTieByIdAsText() {
        publish(EIGHT, MONDAY);
        publish(SEVEN, MONDAY);

        assertEquals(List.of(SEVEN, EIGHT), ids(sorted("date", "asc")));
    }

    @Test
    void dateDescendingResolvesAnInstantTieByIdAscendingAsText() {
        publish(EIGHT, MONDAY);
        publish(SEVEN, MONDAY);

        assertEquals(List.of(SEVEN, EIGHT), ids(sorted("date", "desc")));
    }

    @Test
    void ratingDescendingPrefersManyVotesOfFourPointSevenToOneFiveStarVote() {
        publish(A, MONDAY);
        publish(B, MONDAY);
        publish(C, MONDAY);
        rate(A, 10);
        rate(B, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 8, 8, 8, 8, 8, 8);
        rate(C, 8, 8);

        assertEquals(List.of(B, A, C), ids(sorted("rating", "desc")));
    }

    @Test
    void ratingAscendingGoesFromTheLowestScoreToTheHighest() {
        publish(A, MONDAY);
        publish(B, MONDAY);
        publish(C, MONDAY);
        rate(A, 10);
        rate(B, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 8, 8, 8, 8, 8, 8);
        rate(C, 8, 8);

        assertEquals(List.of(C, A, B), ids(sorted("rating", "asc")));
    }

    @Test
    void unratedCoursesGoLastInBothDirectionsEvenIfTheyAreNewer() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);
        publish(C, TUESDAY);
        rate(A, 2);

        assertEquals(List.of(A, B, C), ids(sorted("rating", "desc")));
        assertEquals(List.of(A, B, C), ids(sorted("rating", "asc")));
    }

    @Test
    void aScoreTieIsResolvedByNewestFirstInBothDirections() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);
        publish(C, TUESDAY);
        rate(A, 8);
        rate(B, 8);
        rate(C, 8);

        assertEquals(List.of(B, C, A), ids(sorted("rating", "desc")));
        assertEquals(List.of(B, C, A), ids(sorted("rating", "asc")));
    }

    @Test
    void aScoreAndDateTieIsResolvedByIdAscendingAsTextInBothDirections() {
        publish(EIGHT, MONDAY);
        publish(SEVEN, MONDAY);
        rate(EIGHT, 8);
        rate(SEVEN, 8);

        assertEquals(List.of(SEVEN, EIGHT), ids(sorted("rating", "desc")));
        assertEquals(List.of(SEVEN, EIGHT), ids(sorted("rating", "asc")));
    }

    @Test
    void ratingPaginationNeitherRepeatsNorSkipsCourses() {
        publish(A, MONDAY);
        publish(B, WEDNESDAY);
        publish(C, TUESDAY);
        publish(D, MONDAY);
        publish(E, WEDNESDAY);
        rate(A, 8);
        rate(B, 8);
        rate(C, 10, 10);

        for (String direction : List.of("desc", "asc")) {
            List<UUID> everything = ids(paged("rating", direction, 0, 100));
            List<UUID> byPages = new ArrayList<>();
            for (int page = 0; page < 3; page++) {
                Page<RatedCourse> result = found(paged("rating", direction, page, 2));
                assertEquals(5, result.total(), direction);
                result.items().forEach(rated -> byPages.add(rated.course().id()));
            }

            assertEquals(5, new HashSet<>(byPages).size(), direction);
            assertEquals(everything, byPages, direction);
        }
    }

    @Test
    void eachResultCarriesItsRatingSummary() {
        publish(A, MONDAY);
        publish(B, TUESDAY);
        rate(A, 9, 8);

        List<RatingSummary> summaries = found(sorted("date", "asc")).items().stream()
                .map(RatedCourse::rating).toList();

        assertEquals(List.of(new RatingSummary(2, 17), RatingSummary.NONE), summaries);
    }

    @Test
    void aRepositoryWithoutRatingsGivesNoRatingAndOrdersEverythingAsUnrated() {
        InMemoryCourseRepository withoutRatings = new InMemoryCourseRepository();
        publish(withoutRatings, A, MONDAY);
        publish(withoutRatings, B, WEDNESDAY);
        publish(withoutRatings, C, TUESDAY);
        SearchCourses unrated = new SearchCourses(withoutRatings, new AdjustableClock(NOW));

        for (String direction : List.of("desc", "asc")) {
            Page<RatedCourse> page = assertInstanceOf(SearchResult.Found.class,
                    unrated.search(sorted("rating", direction))).page();

            assertEquals(List.of(B, C, A), page.items().stream().map(rated -> rated.course().id()).toList(),
                    direction);
            assertEquals(List.of(RatingSummary.NONE, RatingSummary.NONE, RatingSummary.NONE),
                    page.items().stream().map(RatedCourse::rating).toList(), direction);
        }
    }

    @Test
    void anInvalidSortIsReportedByItsName() {
        for (String invalid : List.of("price", "DATE", "date,rating")) {
            SearchResult.Rejected rejected = rejected(sorted(invalid, null));

            assertEquals(List.of(new ValidationError("sort", ErrorCode.INVALID_PARAMETER,
                    "Debe ser «date» o «rating».")), rejected.errors(), invalid);
        }
    }

    @Test
    void anInvalidDirectionIsReportedByItsName() {
        for (String invalid : List.of("up", "ASC", "asc,desc")) {
            SearchResult.Rejected rejected = rejected(sorted(null, invalid));

            assertEquals(List.of(new ValidationError("dir", ErrorCode.INVALID_PARAMETER,
                    "Debe ser «desc» o «asc».")), rejected.errors(), invalid);
        }
    }

    @Test
    void everyInvalidParameterIsReportedInOrderPageSizePublishedSortDir() {
        SearchResult.Rejected rejected = rejected(
                new SearchCoursesQuery(null, List.of(), null, null, "week", "price", "up", "x", "1000"));

        assertEquals(List.of("page", "size", "published", "sort", "dir"),
                rejected.errors().stream().map(ValidationError::field).toList());
    }
}
