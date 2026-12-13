package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.course.CourseTagRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * {@link CourseTagRepository} sobre PostgreSQL con JDBC (Adapter del puerto): una sola consulta por petición.
 * Cumple el contrato del puerto: últimas versiones ({@link CourseRows#FROM_LATEST}), agrupa por etiqueta
 * normalizada, cuenta cada curso una vez y ordena como {@link TagCount#RANKING}.
 */
public final class JdbcCourseTagRepository implements CourseTagRepository {

    /**
     * {@code COLLATE "C"} compara por punto de código, igual que {@code String.compareTo} en {@code RANKING}.
     * El fragmento llega como patrón {@code LIKE} (parámetro 1) y el límite es el parámetro 2.
     */
    static final String SELECT_TAGS = String.join("\n",
            "SELECT t.tag AS name, COUNT(DISTINCT c.id) AS course_count",
            CourseRows.FROM_LATEST,
            "CROSS JOIN LATERAL unnest(v.search_tags) AS t(tag)",
            "WHERE t.tag LIKE ? ESCAPE '\\'",
            "GROUP BY t.tag",
            "ORDER BY course_count DESC, t.tag COLLATE \"C\" ASC",
            "LIMIT ?");

    private final DataSource dataSource;

    public JdbcCourseTagRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /** El fragmento es literal; vacío da {@code %%}, que acepta todas, así que no hay dos SQL distintos. */
    static String pattern(TagQuery query) {
        return LikePattern.containing(query.fragment());
    }

    @Override
    public List<TagCount> countTags(TagQuery query, int limit) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT_TAGS)) {
            select.setString(1, pattern(query));
            select.setInt(2, limit);
            try (ResultSet rows = select.executeQuery()) {
                List<TagCount> tags = new ArrayList<>();
                while (rows.next()) {
                    tags.add(new TagCount(rows.getString("name"), Math.toIntExact(rows.getLong("course_count"))));
                }
                return List.copyOf(tags);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer las etiquetas de los cursos", e);
        }
    }
}
