package es.ulpgc.pamn.dominio.backend.domain.rating;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.util.List;

/**
 * Nota que un usuario da a un curso: de 0,5 a 5 estrellas en pasos de 0,5. Se guarda como un entero de
 * medias estrellas (4,5 ★ → 9), así que «pasos de 0,5» es «entero entre 1 y 10» y sumar notas es exacto.
 */
public record RatingScore(int halfStars) {

    public static final int MIN_HALF_STARS = 1;
    public static final int MAX_HALF_STARS = 10;

    private static final String FIELD = "stars";
    private static final String OUT_OF_SCALE = "La valoración va de 0,5 a 5 estrellas, en pasos de 0,5.";

    public RatingScore {
        if (halfStars < MIN_HALF_STARS || halfStars > MAX_HALF_STARS) {
            throw new IllegalArgumentException("halfStars fuera de la escala: " + halfStars);
        }
    }

    /** @param stars la nota en estrellas, como llega en la API; {@code null} (campo ausente) no es válida. */
    public static Result<RatingScore> of(Double stars) {
        return isOnTheScale(stars)
                ? Result.success(new RatingScore((int) (stars * 2)))
                : Result.failure(List.of(new ValidationError(FIELD, ErrorCode.INVALID_RATING, OUT_OF_SCALE)));
    }

    /** NaN no es igual a sí mismo redondeado y los infinitos se salen del rango: ambos se rechazan. */
    private static boolean isOnTheScale(Double stars) {
        if (stars == null) {
            return false;
        }
        double halfStars = stars * 2;
        return halfStars == Math.rint(halfStars) && halfStars >= MIN_HALF_STARS && halfStars <= MAX_HALF_STARS;
    }

    /** La nota en estrellas (9 medias estrellas → 4,5). */
    public double value() {
        return halfStars / 2.0;
    }
}
