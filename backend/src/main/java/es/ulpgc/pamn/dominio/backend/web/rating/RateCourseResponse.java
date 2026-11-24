package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

/** 200 de {@code PUT …/ratings/me}: la nota guardada y la valoración del curso, que ya la incluye. */
public record RateCourseResponse(double stars, RatingSummaryResponse rating) {

    public static RateCourseResponse from(RatingScore score, RatingSummary summary) {
        return new RateCourseResponse(score.value(), RatingSummaryResponse.from(summary));
    }
}
