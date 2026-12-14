package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import java.lang.reflect.Proxy;
import java.sql.Array;
import java.sql.ResultSet;
import java.util.Map;

/**
 * Ayuda de test: la fila actual de un {@link ResultSet} de mentira, con sus valores por nombre de columna.
 * Una columna con valor {@code null} es un {@code NULL} de SQL: {@code getInt} devuelve 0 y
 * {@code wasNull} lo avisa, como en JDBC. Pedir una columna que no está hace fallar el test.
 */
final class FakeRow {

    private FakeRow() {
    }

    static ResultSet of(Map<String, Object> columns) {
        boolean[] lastWasNull = new boolean[1];
        return (ResultSet) Proxy.newProxyInstance(FakeRow.class.getClassLoader(),
                new Class<?>[]{ResultSet.class}, (proxy, method, args) -> {
                    if (method.getName().equals("wasNull")) {
                        return lastWasNull[0];
                    }
                    if (!columns.containsKey((String) args[0])) {
                        throw new AssertionError("La fila no tiene la columna " + args[0]);
                    }
                    Object value = columns.get((String) args[0]);
                    lastWasNull[0] = value == null;
                    return switch (method.getName()) {
                        case "getInt" -> value == null ? 0 : ((Number) value).intValue();
                        case "getLong" -> value == null ? 0L : ((Number) value).longValue();
                        case "getArray" -> value == null ? null : sqlArray((String[]) value);
                        case "getString", "getObject" -> value;
                        default -> throw new AssertionError("Método no esperado: " + method.getName());
                    };
                });
    }

    /** Un {@code java.sql.Array} de textos: {@code getArray} da los valores y {@code free} no hace nada. */
    private static Array sqlArray(String[] values) {
        return (Array) Proxy.newProxyInstance(FakeRow.class.getClassLoader(), new Class<?>[]{Array.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getArray" -> values;
                    case "free" -> null;
                    default -> throw new AssertionError("Método no esperado: " + method.getName());
                });
    }
}
