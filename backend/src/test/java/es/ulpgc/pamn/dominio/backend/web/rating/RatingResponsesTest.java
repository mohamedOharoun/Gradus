package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import es.ulpgc.pamn.dominio.backend.web.ErrorResponse;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Los cuerpos JSON de las valoraciones: son el contrato con la app. Se escriben con {@link JavalinJackson},
 * la clase que usa el servidor en {@code ctx.json}.
 */
class RatingResponsesTest {

    static final JavalinJackson JSON = new JavalinJackson();

    private static String json(Object body) {
        return JSON.toJsonString(body, body.getClass());
    }

    @Test
    void ratingACourseAnswersWithTheNoteAndTheSummaryThatIncludesIt() {
        // 3 valoraciones que suman 26 medias estrellas: 26 / 6 = 4,333…
        assertEquals("{\"stars\":4.5,\"rating\":{\"average\":4.333333333333333,\"count\":3}}",
                json(RateCourseResponse.from(new RatingScore(9), new RatingSummary(3, 26))));
    }

    @Test
    void theAverageIsSentWithoutRounding() {
        assertEquals("{\"average\":4.333333333333333,\"count\":3}",
                json(RatingSummaryResponse.from(new RatingSummary(3, 26))));
    }

    @Test
    void aWholeNumberOfStarsIsWrittenWithADecimalPoint() {
        assertEquals("{\"stars\":5.0,\"rating\":{\"average\":5.0,\"count\":1}}",
                json(RateCourseResponse.from(new RatingScore(10), new RatingSummary(1, 10))));
    }

    @Test
    void withoutRatingsTheAverageIsNullAndNotZero() {
        assertEquals("{\"average\":null,\"count\":0}", json(RatingSummaryResponse.from(RatingSummary.NONE)));
    }

    @Test
    void theNullAverageIsWrittenAndNotOmitted() {
        assertEquals(true, json(RatingSummaryResponse.from(RatingSummary.NONE)).contains("\"average\":null"));
    }

    @Test
    void myRatingIsTheNoteInStars() {
        assertEquals("{\"stars\":4.5}", json(MyRatingResponse.from(Optional.of(new RatingScore(9)))));
    }

    @Test
    void myRatingWhenIHaveNotRatedIsNullAndNotOmitted() {
        assertEquals("{\"stars\":null}", json(MyRatingResponse.from(Optional.empty())));
    }

    @Test
    void theErrorOfAnInvalidRatingIsInTheStarsField() {
        List<ValidationError> errors = RatingScore.of(4.3).fold(failures -> failures, score -> List.of());

        assertEquals("{\"errors\":[{\"field\":\"stars\",\"code\":\"INVALID_RATING\","
                        + "\"message\":\"La valoración va de 0,5 a 5 estrellas, en pasos de 0,5.\"}]}",
                json(new ErrorResponse(errors)));
    }

    @Test
    void theErrorOfRatingYourOwnCourseIsInTheIdField() {
        assertEquals("{\"errors\":[{\"field\":\"id\",\"code\":\"CANNOT_RATE_OWN_COURSE\","
                        + "\"message\":\"No puedes valorar tu propio curso.\"}]}",
                json(ErrorResponse.of("id", ErrorCode.CANNOT_RATE_OWN_COURSE, "No puedes valorar tu propio curso.")));
    }
}
