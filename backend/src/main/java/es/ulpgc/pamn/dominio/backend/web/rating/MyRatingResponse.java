package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;

import java.util.Optional;

/** 200 de {@code GET …/ratings/me}: la nota del usuario, o {@code "stars": null} si aún no ha valorado. */
public record MyRatingResponse(Double stars) {

    public static MyRatingResponse from(Optional<RatingScore> score) {
        return new MyRatingResponse(score.map(RatingScore::value).orElse(null));
    }
}
