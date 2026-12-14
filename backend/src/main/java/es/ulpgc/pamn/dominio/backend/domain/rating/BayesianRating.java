package es.ulpgc.pamn.dominio.backend.domain.rating;

import java.util.OptionalDouble;

/**
 * La puntuación con la que se ordena por valoración: una media bayesiana con un prior fijo de
 * {@value #PRIOR_COUNT} votos de 3,5 estrellas ({@value #PRIOR_HALF_STARS} medias estrellas). Así un curso
 * con un solo voto de 5★ no supera a uno con muchos votos de 4,7★. Es la única fuente de las constantes: el
 * SQL de la búsqueda se construye a partir de ellas.
 */
public final class BayesianRating {

    /** Votos «imaginarios» del prior. */
    public static final int PRIOR_COUNT = 5;
    /** Nota de esos votos, en medias estrellas (7 = 3,5★). */
    public static final int PRIOR_HALF_STARS = 7;

    private BayesianRating() {
    }

    /**
     * {@code (halfStarSum + PRIOR_COUNT · PRIOR_HALF_STARS) / (2 · (count + PRIOR_COUNT))}, en estrellas;
     * vacía sin valoraciones (esos cursos no se puntúan: van siempre al final).
     */
    public static OptionalDouble score(RatingSummary summary) {
        if (summary.count() == 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of((summary.halfStarSum() + (double) PRIOR_COUNT * PRIOR_HALF_STARS)
                / (2.0 * (summary.count() + PRIOR_COUNT)));
    }
}
