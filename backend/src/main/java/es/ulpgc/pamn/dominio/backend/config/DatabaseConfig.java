package es.ulpgc.pamn.dominio.backend.config;

import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Datos de conexión a PostgreSQL, leídos de las mismas variables GRADUS_DB_* que usa docker-compose.
 * GRADUS_DB_SSLMODE es opcional: en local no se pone; en Neon (que exige SSL) vale «require».
 */
public record DatabaseConfig(String jdbcUrl, String user, String password) {

    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 5432;
    // Los modos del driver de PostgreSQL. Solo estos: nada más de la variable llega a la URL.
    private static final Set<String> SSL_MODES = Set.of("disable", "allow", "prefer", "require", "verify-ca", "verify-full");

    public static DatabaseConfig fromEnvironment(Map<String, String> env) {
        String host = Environment.optional(env, "GRADUS_DB_HOST", DEFAULT_HOST);
        int port = Environment.port(env, "GRADUS_DB_PORT", DEFAULT_PORT);
        String name = Environment.required(env, "GRADUS_DB_NAME");
        return new DatabaseConfig(
                "jdbc:postgresql://" + host + ":" + port + "/" + name + sslParameter(env),
                Environment.required(env, "GRADUS_DB_USER"),
                Environment.required(env, "GRADUS_DB_PASSWORD"));
    }

    // «?sslmode=require» o nada si la variable no está (o está vacía).
    private static String sslParameter(Map<String, String> env) {
        return Optional.of(Environment.optional(env, "GRADUS_DB_SSLMODE", ""))
                .filter(mode -> !mode.isEmpty())
                .map(DatabaseConfig::checkedSslMode)
                .map(mode -> "?sslmode=" + mode)
                .orElse("");
    }

    private static String checkedSslMode(String mode) {
        if (!SSL_MODES.contains(mode)) {
            throw new IllegalStateException("La variable GRADUS_DB_SSLMODE debe ser uno de " + SSL_MODES + ": " + mode);
        }
        return mode;
    }

    public DataSource dataSource() {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(jdbcUrl);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        return dataSource;
    }

    /** Evita que la contraseña de la base de datos acabe en los logs. */
    @Override
    public String toString() {
        return "DatabaseConfig[jdbcUrl=" + jdbcUrl + ", user=" + user + ", password=****]";
    }
}
