package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Las tres ordenaciones de O4. El desempate por usuario hace que el orden sea total entre páginas. */
class OpinionOrderSqlTest {

    @Test
    void recentIsNewestFirstAndTiesByUser() {
        assertEquals("ORDER BY o.updated_at DESC, o.user_id ASC", OpinionOrderSql.orderBy(OpinionSort.RECENT));
    }

    @Test
    void highestIsBestFirstWithUnratedLast() {
        assertEquals("ORDER BY r.half_stars DESC NULLS LAST, o.updated_at DESC, o.user_id ASC",
                OpinionOrderSql.orderBy(OpinionSort.HIGHEST));
    }

    @Test
    void lowestIsWorstFirstWithUnratedStillLast() {
        assertEquals("ORDER BY r.half_stars ASC NULLS LAST, o.updated_at DESC, o.user_id ASC",
                OpinionOrderSql.orderBy(OpinionSort.LOWEST));
    }
}
