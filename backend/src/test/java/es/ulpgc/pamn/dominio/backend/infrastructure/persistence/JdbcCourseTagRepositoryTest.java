package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El SQL literal de las sugerencias de etiquetas, tal como llega a PostgreSQL. {@code mvn test} no lo ejecuta:
 * la prueba contra la base es la del Paso 8b en vivo.
 */
class JdbcCourseTagRepositoryTest {

    @Test
    void theSqlIsExactlyThisText() {
        assertEquals("""
                SELECT t.tag AS name, COUNT(DISTINCT c.id) AS course_count
                FROM courses c
                JOIN course_versions v ON v.course_id = c.id AND v.version = c.latest_version
                JOIN users u ON u.id = c.author_id
                CROSS JOIN LATERAL unnest(v.search_tags) AS t(tag)
                WHERE t.tag LIKE ? ESCAPE '\\'
                GROUP BY t.tag
                ORDER BY course_count DESC, t.tag COLLATE "C" ASC
                LIMIT ?""", JdbcCourseTagRepository.SELECT_TAGS);
    }

    @Test
    void onlyTheLatestVersionOfEachCourseCounts() {
        assertTrue(JdbcCourseTagRepository.SELECT_TAGS.contains(CourseRows.FROM_LATEST));
    }

    @Test
    void aCourseCountsOnceEvenIfItRepeatsTheTag() {
        assertTrue(JdbcCourseTagRepository.SELECT_TAGS.contains("COUNT(DISTINCT c.id)"));
    }

    @Test
    void theOrderIsMostCoursesFirstThenByCodePoint() {
        assertTrue(JdbcCourseTagRepository.SELECT_TAGS
                .contains("ORDER BY course_count DESC, t.tag COLLATE \"C\" ASC"));
    }

    @Test
    void anEmptyFragmentGivesThePatternThatAcceptsEveryTag() {
        assertEquals("%%", JdbcCourseTagRepository.pattern(TagQuery.of(null)));
    }

    @Test
    void theHashIsLiteralAndTheWildcardsAreEscaped() {
        assertEquals("%#100\\%\\_\\\\%", JdbcCourseTagRepository.pattern(TagQuery.of("#100%_\\")));
    }

    @Test
    void aDataSourceIsRequired() {
        assertThrows(NullPointerException.class, () -> new JdbcCourseTagRepository(null));
    }
}
