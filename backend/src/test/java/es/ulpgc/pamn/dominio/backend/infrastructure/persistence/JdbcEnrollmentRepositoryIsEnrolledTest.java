package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios de {@link JdbcEnrollmentRepository#isEnrolled(UUID, UUID)} sin base de datos (doble JDBC
 * con {@link Proxy}, como en {@link JdbcEnrollmentRepositoryDeleteTest}): fijan que es una consulta de
 * existencia parametrizada, de una sola fila, sin traer inscripciones ni módulos.
 */
class JdbcEnrollmentRepositoryIsEnrolledTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID COURSE_ID = UUID.fromString("0b8f6d2e-0000-4000-8000-000000000001");

    @Test
    void asksOnlyWhetherARowExistsForTheUserAndTheCourse() {
        RecordingJdbc jdbc = new RecordingJdbc(true, null);

        new JdbcEnrollmentRepository(jdbc.dataSource()).isEnrolled(USER_ID, COURSE_ID);

        assertEquals("SELECT EXISTS (SELECT 1 FROM enrollments WHERE user_id = ? AND course_id = ?)",
                jdbc.normalizedSql());
        assertEquals(List.of(
                "setAutoCommit(false)",
                "prepareStatement",
                "setObject(1, " + USER_ID + ")",
                "setObject(2, " + COURSE_ID + ")",
                "executeQuery",
                "next",
                "getBoolean(1)",
                "commit",
                "close"), jdbc.calls());
    }

    @Test
    void answersTrueWhenTheDatabaseSaysTheRowExists() {
        RecordingJdbc jdbc = new RecordingJdbc(true, null);

        assertTrue(new JdbcEnrollmentRepository(jdbc.dataSource()).isEnrolled(USER_ID, COURSE_ID));
    }

    @Test
    void answersFalseWhenTheDatabaseSaysItDoesNot() {
        RecordingJdbc jdbc = new RecordingJdbc(false, null);

        assertFalse(new JdbcEnrollmentRepository(jdbc.dataSource()).isEnrolled(USER_ID, COURSE_ID));
    }

    @Test
    void sqlErrorPropagatesAsIllegalStateException() {
        SQLException cause = new SQLException("se perdió la conexión");
        RecordingJdbc jdbc = new RecordingJdbc(true, cause);
        JdbcEnrollmentRepository repository = new JdbcEnrollmentRepository(jdbc.dataSource());

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> repository.isEnrolled(USER_ID, COURSE_ID));

        assertSame(cause, thrown.getCause());
    }

    @Test
    void rejectsNullIdsWithoutTouchingTheDatabase() {
        JdbcEnrollmentRepository repository = new JdbcEnrollmentRepository(NoConnectionDataSource.create());

        assertThrows(NullPointerException.class, () -> repository.isEnrolled(null, COURSE_ID));
        assertThrows(NullPointerException.class, () -> repository.isEnrolled(USER_ID, null));
    }

    /** Doble JDBC mínimo: registra las llamadas y el SQL preparado y responde con una fila de un booleano. */
    private static final class RecordingJdbc {

        private final List<String> calls = new ArrayList<>();
        private final boolean exists;
        private final SQLException queryFailure;
        private String preparedSql;

        private RecordingJdbc(boolean exists, SQLException queryFailure) {
            this.exists = exists;
            this.queryFailure = queryFailure;
        }

        List<String> calls() {
            return List.copyOf(calls);
        }

        String normalizedSql() {
            return preparedSql == null ? "" : preparedSql.trim().replaceAll("\\s+", " ");
        }

        DataSource dataSource() {
            ResultSet rows = (ResultSet) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{ResultSet.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "next" -> {
                            calls.add("next");
                            yield true;
                        }
                        case "getBoolean" -> {
                            calls.add("getBoolean(" + args[0] + ")");
                            yield exists;
                        }
                        case "close" -> null;
                        default -> throw new UnsupportedOperationException(method.getName());
                    });

            PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{PreparedStatement.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setObject" -> {
                            calls.add("setObject(" + args[0] + ", " + args[1] + ")");
                            yield null;
                        }
                        case "executeQuery" -> {
                            calls.add("executeQuery");
                            if (queryFailure != null) {
                                throw queryFailure;
                            }
                            yield rows;
                        }
                        case "close" -> null;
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
