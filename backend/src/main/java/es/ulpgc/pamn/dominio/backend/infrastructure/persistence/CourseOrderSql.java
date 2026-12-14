package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseOrder;
import es.ulpgc.pamn.dominio.backend.domain.rating.BayesianRating;

/**
 * Traduce {@link CourseOrder} a la cláusula {@code ORDER BY} de la búsqueda, con las columnas de
 * {@code course_versions} (alias {@code v}), {@code courses} ({@code c}) y el agregado de
 * {@link CourseRows#RATINGS_JOIN} ({@code r}). Son textos fijos: nada de lo que envía el cliente llega al SQL.
 */
final class CourseOrderSql {

    /**
     * {@link BayesianRating#score} en SQL, construido con sus mismas constantes. Usa {@code r.rating_count} y
     * {@code r.half_star_sum} sin {@code COALESCE}: sin valoraciones son NULL, la puntuación es NULL y
     * {@code NULLS LAST} deja ese curso al final. Se calcula en {@code double precision} y no en
     * {@code numeric}: así la división se redondea igual que en Java, dos fracciones iguales dan el mismo valor
     * y el empate coincide con el de {@code InMemoryCourseRepository}.
     */
    static final String SCORE = "(r.half_star_sum::double precision + "
            + BayesianRating.PRIOR_COUNT * BayesianRating.PRIOR_HALF_STARS
            + ") / (2 * (r.rating_count + " + BayesianRating.PRIOR_COUNT + "))";

    // El último criterio desempata: sin un orden total, un curso podría repetirse o saltarse entre páginas.
    private static final String NEWEST_THEN_ID = "v.published_at DESC, c.id ASC";

    private CourseOrderSql() {
    }

    static String orderBy(CourseOrder order) {
        return "ORDER BY " + switch (order.sort()) {
            case DATE -> switch (order.direction()) {
                case DESC -> NEWEST_THEN_ID;
                case ASC -> "v.published_at ASC, c.id ASC";
            };
            case RATING -> SCORE + switch (order.direction()) {
                case DESC -> " DESC";
                case ASC -> " ASC";
            } + " NULLS LAST, " + NEWEST_THEN_ID;
        };
    }
}
