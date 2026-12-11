package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.CourseOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionAuthor;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome;
import es.ulpgc.pamn.dominio.backend.application.opinion.SavedOpinion;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los cuerpos JSON de las opiniones: son el contrato con la app. */
class OpinionResponsesTest {

    private static final JavalinJackson JSON = new JavalinJackson();
    private static final Instant CREATED = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-11-29T11:30:00.123456Z");
    private static final OpinionAuthor LAURA =
            new OpinionAuthor(UUID.fromString("00000000-0000-0000-0000-000000000011"), "Laura M.");

    private static String json(Object body) {
        return JSON.toJsonString(body, body.getClass());
    }

    private static CourseOpinion opinion(Optional<RatingScore> stars) {
        return new CourseOpinion(LAURA, stars, new OpinionComment("Muy claro"), CREATED, UPDATED);
    }

    @Test
    void myOpinionIsTheTextAndItsDatesInIso8601() {
        SavedOpinion saved = new SavedOpinion(new OpinionComment("Muy claro"), CREATED, UPDATED);

        assertEquals("{\"comment\":\"Muy claro\",\"createdAt\":\"2026-11-28T10:00:00Z\","
                        + "\"updatedAt\":\"2026-11-29T11:30:00.123456Z\"}",
                json(MyOpinionResponse.from(Optional.of(saved))));
    }

    @Test
    void whenIHaveNotWrittenOneTheThreeFieldsAreNullAndNotOmitted() {
        assertEquals("{\"comment\":null,\"createdAt\":null,\"updatedAt\":null}",
                json(MyOpinionResponse.from(Optional.empty())));
    }

    @Test
    void theDistributionAlwaysHasTheFiveKeysInOrder() {
        assertEquals("{\"average\":4.0,\"count\":3,\"distribution\":{\"1\":0,\"2\":1,\"3\":0,\"4\":0,\"5\":2}}",
                json(RatingDetailResponse.from(new RatingSummary(3, 24), new RatingDistribution(0, 1, 0, 0, 2))));
    }

    @Test
    void withoutVotesTheAverageIsNullAndTheFiveBarsAreZero() {
        assertEquals("{\"average\":null,\"count\":0,\"distribution\":{\"1\":0,\"2\":0,\"3\":0,\"4\":0,\"5\":0}}",
                json(RatingDetailResponse.from(RatingSummary.NONE, RatingDistribution.EMPTY)));
    }

    @Test
    void anOpinionWithoutAVoteWritesNullStars() {
        assertEquals("{\"author\":{\"id\":\"00000000-0000-0000-0000-000000000011\",\"name\":\"Laura M.\"},"
                        + "\"stars\":null,\"comment\":\"Muy claro\",\"createdAt\":\"2026-11-28T10:00:00Z\","
                        + "\"updatedAt\":\"2026-11-29T11:30:00.123456Z\"}",
                json(OpinionResponse.from(opinion(Optional.empty()))));
    }

    @Test
    void thePageCarriesTheRatingTheItemsAndWhereWeAre() {
        OpinionOutcome.Listed listed = new OpinionOutcome.Listed(new RatingSummary(1, 10),
                new RatingDistribution(0, 0, 0, 0, 1),
                new Page<>(List.of(opinion(Optional.of(new RatingScore(10)))), new PageRequest(1, 1), 2));

        assertEquals("{\"rating\":{\"average\":5.0,\"count\":1,"
                        + "\"distribution\":{\"1\":0,\"2\":0,\"3\":0,\"4\":0,\"5\":1}},"
                        + "\"items\":[" + json(OpinionResponse.from(opinion(Optional.of(new RatingScore(10))))) + "],"
                        + "\"page\":1,\"size\":1,\"total\":2}",
                json(OpinionPageResponse.from(listed)));
    }
}
