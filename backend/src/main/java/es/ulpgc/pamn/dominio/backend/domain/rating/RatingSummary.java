package es.ulpgc.pamn.dominio.backend.domain.rating;

import java.util.OptionalDouble;

/**
 * Valoraciones de un curso: cuántas hay y la suma de sus medias estrellas. La media no se guarda: se
 * calcula al pedirla. Como cada nota vale de 1 a 10 medias estrellas, la suma está entre el número y
 * diez veces el número.
 */
public record RatingSummary(long count, long halfStarSum) {

    /** Un curso sin valoraciones. */
    public static final RatingSummary NONE = new RatingSummary(0, 0);

    public RatingSummary {
        if (count < 0) {
            throw new IllegalArgumentException("count negativo: " + count);
        }
        if (halfStarSum < count * RatingScore.MIN_HALF_STARS || halfStarSum > count * RatingScore.MAX_HALF_STARS) {
            throw new IllegalArgumentException(
                    "halfStarSum " + halfStarSum + " imposible con " + count + " valoraciones");
        }
    }

    /** Media en estrellas, sin redondear; vacía si no hay valoraciones (nunca 0, que sería una nota). */
    public OptionalDouble average() {
        return count == 0 ? OptionalDouble.empty() : OptionalDouble.of(halfStarSum / (2.0 * count));
    }
}
