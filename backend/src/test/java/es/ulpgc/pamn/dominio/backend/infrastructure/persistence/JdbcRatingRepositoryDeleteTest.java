package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests unitarios de {@link JdbcRatingRepository#delete(UUID, UUID)} sin base de datos, usando
 * {@link Proxy} sobre {@link DataSource}, {@link Connection} y {@link PreparedStatement} (como en
 * {@link TransactionsTest}).
 */
class JdbcRatingRepositoryDeleteTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID COURSE_ID = UUID.fromString("0b8f6d2e-0000-4000-8000-000000000001");

    @Test
    void deleteExecutesParameterizedDeleteInsideATransaction() {
        RecordingJdbc jdbc = new RecordingJdbc(null);
        JdbcRatingRepository repository = new JdbcRatingRepository(jdbc.dataSource());

        repository.delete(COURSE_ID, USER_ID);

        assertEquals("DELETE FROM course_ratings WHERE course_id = ? AND user_id = ?", jdbc.normalizedSql());
        assertEquals(List.of(
                "setAutoCommit(false)",
                "prepareStatement",
                "setObject(1, " + COURSE_ID + ")",
                "setObject(2, " + USER_ID + ")",
                "executeUpdate",
                "statement.close",
                "commit",
                "close"), jdbc.calls());
    }

    @Test
    void sqlErrorDuringDeleteRollsBackClosesConnectionAndPropagatesIllegalStateException() {
        SQLException cause = new SQLException("se perdió la conexión");
        RecordingJdbc jdbc = new RecordingJdbc(cause);
        JdbcRatingRepository repository = new JdbcRatingRepository(jdbc.dataSource());

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> repository.delete(COURSE_ID, USER_ID));

        assertSame(cause, thrown.getCause());
        assertEquals(List.of(
                "setAutoCommit(false)",
                "prepareStatement",
                "setObject(1, " + COURSE_ID + ")",
                "setObject(2, " + USER_ID + ")",
                "executeUpdate",
                "statement.close",
                "rollback",
                "close"), jdbc.calls());
    }

    @Test
    void rejectsNullUserIdWithoutTouchingTheDatabase() {
        JdbcRatingRepository repository = new JdbcRatingRepository(NoConnectionDataSource.create());

        assertThrows(NullPointerException.class, () -> repository.delete(COURSE_ID, null));
    }

    @Test
    void rejectsNullCourseIdWithoutTouchingTheDatabase() {
        JdbcRatingRepository repository = new JdbcRatingRepository(NoConnectionDataSource.create());

        assertThrows(NullPointerException.class, () -> repository.delete(null, USER_ID));
    }

    /** Doble JDBC mínimo en memoria que registra la secuencia exacta de llamadas y el SQL preparado. */
    private static final class RecordingJdbc {

        private final List<String> calls = new ArrayList<>();
        private final SQLException updateFailure;
        private String preparedSql;

        private RecordingJdbc(SQLException updateFailure) {
            this.updateFailure = updateFailure;
        }

        List<String> calls() {
            return List.copyOf(calls);
        }

        String normalizedSql() {
            return preparedSql == null ? "" : preparedSql.trim().replaceAll("\\s+", " ");
        }

        DataSource dataSource() {
            PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{PreparedStatement.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setObject" -> {
                            calls.add("setObject(" + args[0] + ", " + args[1] + ")");
                            yield null;
                        }
                        case "executeUpdate" -> {
                            calls.add("executeUpdate");
                            if (updateFailure != null) {
                                throw updateFailure;
                            }
                            yield 1;
                        }
                        case "close" -> {
                            calls.add("statement.close");
                            yield null;
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });

            Connection connection = (Connection) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "prepareStatement" -> {
                            preparedSql = (String) args[0];
                            calls.add("prepareStatement");
                            yield statement;
                        }
                        default -> {
                            calls.add(args == null ? method.getName() : method.getName() + "(" + args[0] + ")");
                            yield null;
                        }
                    });

            return (DataSource) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{DataSource.class},
                    (proxy, method, args) -> {
                        if (method.getName().equals("getConnection")) {
                            return connection;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
        }
    }
}
