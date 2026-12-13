package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;

/**
 * Traduce {@link OpinionSort} a la cláusula {@code ORDER BY} del listado, con las columnas de
 * {@code course_opinions} (alias {@code o}) y {@code course_ratings} ({@code r}). Son textos fijos: nada de lo
 * que envía el cliente llega al SQL.
 */
final class OpinionOrderSql {

    // El segundo y tercer criterio desempatan: sin un orden total, una opinión podría repetirse o saltarse
    // entre páginas. NULLS LAST deja al final, en los dos sentidos, a quien opinó sin valorar.
    private static final String RECENT = "o.updated_at DESC, o.user_id ASC";

    private OpinionOrderSql() {
    }

    static String orderBy(OpinionSort sort) {
        return "ORDER BY " + switch (sort) {
            case RECENT -> RECENT;
            case HIGHEST -> "r.half_stars DESC NULLS LAST, " + RECENT;
            case LOWEST -> "r.half_stars ASC NULLS LAST, " + RECENT;
        };
    }
}
