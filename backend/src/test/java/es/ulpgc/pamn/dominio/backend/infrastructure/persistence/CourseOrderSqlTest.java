package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseOrder;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSort;
import es.ulpgc.pamn.dominio.backend.domain.course.SortDirection;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Los cuatro órdenes de la búsqueda, con el SQL literal que llega a PostgreSQL. El desempate por id hace que el
 * orden sea total entre páginas; {@code NULLS LAST} deja al final, en los dos sentidos, a los cursos sin
 * valoraciones.
 */
class CourseOrderSqlTest {

    @Test
    void dateDescendingIsNewestFirstAndTiesById() {
        assertEquals("ORDER BY v.published_at DESC, c.id ASC",
                CourseOrderSql.orderBy(new CourseOrder(CourseSort.DATE, SortDirection.DESC)));
    }

    @Test
    void dateAscendingIsOldestFirstAndTiesById() {
        assertEquals("ORDER BY v.published_at ASC, c.id ASC",
                CourseOrderSql.orderBy(new CourseOrder(CourseSort.DATE, SortDirection.ASC)));
    }

    @Test
    void ratingDescendingIsBestFirstWithUnratedLast() {
        assertEquals("ORDER BY (r.half_star_sum::double precision + 35) / (2 * (r.rating_count + 5)) DESC NULLS LAST,"
                        + " v.published_at DESC, c.id ASC",
                CourseOrderSql.orderBy(new CourseOrder(CourseSort.RATING, SortDirection.DESC)));
    }

    @Test
    void ratingAscendingIsWorstFirstWithUnratedStillLast() {
        assertEquals("ORDER BY (r.half_star_sum::double precision + 35) / (2 * (r.rating_count + 5)) ASC NULLS LAST,"
                        + " v.published_at DESC, c.id ASC",
                CourseOrderSql.orderBy(new CourseOrder(CourseSort.RATING, SortDirection.ASC)));
    }

    @Test
    void scoreUsesThePriorOf5VotesOf3Point5Stars() {
        assertEquals("(r.half_star_sum::double precision + 35) / (2 * (r.rating_count + 5))", CourseOrderSql.SCORE);
    }
}
