package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.opinion.CourseOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionAuthor;
import es.ulpgc.pamn.dominio.backend.application.opinion.SavedOpinion;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpinionRowsTest {

    private static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-02-01T00:00:00Z");

    /** Un {@code HashMap} porque {@code half_stars} puede ser {@code null}. */
    private static Map<String, Object> listRow(Integer halfStars) {
        Map<String, Object> columns = new HashMap<>();
        columns.put("user_id", ANA);
        columns.put("author_name", "Ana");
        columns.put("half_stars", halfStars);
        columns.put("comment", "Muy claro");
        columns.put("created_at", OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        columns.put("updated_at", OffsetDateTime.parse("2026-02-01T01:00:00+01:00"));
        return columns;
    }

    @Test
    void aSavedOpinionTakesItsTextAndBothDatesFromTheRow() throws SQLException {
        SavedOpinion saved = OpinionRows.saved(FakeRow.of(listRow(9)));

        assertEquals(new SavedOpinion(new OpinionComment("Muy claro"), CREATED, UPDATED), saved);
    }

    @Test
    void anOpinionOfTheListCarriesItsAuthorAndStars() throws SQLException {
        CourseOpinion opinion = OpinionRows.courseOpinion(FakeRow.of(listRow(9)));

        assertEquals(new CourseOpinion(new OpinionAuthor(ANA, "Ana"), Optional.of(new RatingScore(9)),
                new OpinionComment("Muy claro"), CREATED, UPDATED), opinion);
    }

    @Test
    void anOpinionWithoutRatingHasNoStars() throws SQLException {
        CourseOpinion opinion = OpinionRows.courseOpinion(FakeRow.of(listRow(null)));

        assertEquals(Optional.empty(), opinion.stars());
    }
}
