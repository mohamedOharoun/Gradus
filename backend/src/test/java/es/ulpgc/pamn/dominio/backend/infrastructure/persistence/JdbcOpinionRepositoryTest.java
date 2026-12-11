package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Lo que se puede comprobar sin base de datos; las consultas se prueban contra PostgreSQL. */
class JdbcOpinionRepositoryTest {

    private final JdbcOpinionRepository repository = new JdbcOpinionRepository(NoConnectionDataSource.create());

    @Test
    void aNegativePageIsRejectedWithoutTouchingTheDatabase() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.list(UUID.randomUUID(), OpinionSort.RECENT, -1, 20));
    }

    @Test
    void aSizeOutOfRangeIsRejectedWithoutTouchingTheDatabase() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.list(UUID.randomUUID(), OpinionSort.RECENT, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> repository.list(UUID.randomUUID(), OpinionSort.RECENT, 0, 101));
    }
}
