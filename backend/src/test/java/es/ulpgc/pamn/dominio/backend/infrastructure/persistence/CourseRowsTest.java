package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.course.RatedCourse;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CourseRowsTest {

    private static final UUID COURSE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID AUTHOR = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Las columnas que lee {@code CourseRows.summary}, más las dos del agregado de valoraciones. */
    private static Map<String, Object> row(long ratingCount, long halfStarSum) {
        Map<String, Object> columns = new HashMap<>();
        columns.put("course_id", COURSE);
        columns.put("version", 2);
        columns.put("author_id", AUTHOR);
        columns.put("author_name", "Ana");
        columns.put("published_at", OffsetDateTime.parse("2026-11-18T08:35:00Z"));
        columns.put("format_version", 1);
        columns.put("title", "Grafos");
        columns.put("description", "Recorridos.");
        columns.put("language", "es");
        columns.put("tags", new String[]{"grafos", "algoritmos"});
        columns.put("search_tags", new String[]{"grafos", "algoritmos"});
        columns.put("search_text", "grafos recorridos");
        columns.put("module_count", 3);
        columns.put("sha256", "a".repeat(64));
        columns.put("size_bytes", 120);
        columns.put("rating_count", ratingCount);
        columns.put("half_star_sum", halfStarSum);
        return columns;
    }

    @Test
    void aRatedCourseReadsItsRatingCountAndHalfStarSum() throws SQLException {
        RatedCourse rated = CourseRows.ratedCourse(FakeRow.of(row(20, 188)));

        assertEquals(new RatingSummary(20, 188), rated.rating());
    }

    @Test
    void aRatedCourseWithoutRatingsHasNoRating() throws SQLException {
        RatedCourse rated = CourseRows.ratedCourse(FakeRow.of(row(0, 0)));

        assertEquals(RatingSummary.NONE, rated.rating());
    }

    @Test
    void aRatedCourseKeepsTheSummaryOfTheSameRow() throws SQLException {
        CourseSummary expected = CourseRows.summary(FakeRow.of(row(1, 10)));
        RatedCourse rated = CourseRows.ratedCourse(FakeRow.of(row(1, 10)));

        assertEquals(expected, rated.course());
        assertEquals(COURSE, rated.course().id());
    }
}
