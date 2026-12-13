package es.ulpgc.pamn.dominio.backend.domain.course;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TagCountTest {

    @Test
    void requiresAName() {
        assertThrows(NullPointerException.class, () -> new TagCount(null, 1));
    }

    @Test
    void rejectsZeroCourses() {
        assertThrows(IllegalArgumentException.class, () -> new TagCount("grafos", 0));
    }

    @Test
    void rejectsNegativeCourses() {
        assertThrows(IllegalArgumentException.class, () -> new TagCount("grafos", -1));
    }

    @Test
    void acceptsOneCourse() {
        assertEquals(1, new TagCount("grafos", 1).courseCount());
    }

    @Test
    void rankingPutsMoreCoursesFirst() {
        List<TagCount> sorted = List.of(new TagCount("a", 1), new TagCount("z", 5), new TagCount("m", 3))
                .stream().sorted(TagCount.RANKING).toList();

        assertEquals(List.of(new TagCount("z", 5), new TagCount("m", 3), new TagCount("a", 1)), sorted);
    }

    @Test
    void rankingBreaksTiesAlphabetically() {
        List<TagCount> sorted = List.of(new TagCount("c", 2), new TagCount("a", 2), new TagCount("b", 2))
                .stream().sorted(TagCount.RANKING).toList();

        assertEquals(List.of(new TagCount("a", 2), new TagCount("b", 2), new TagCount("c", 2)), sorted);
    }

    @Test
    void rankingOrdersByCodePoint() {
        // Como COLLATE "C" en PostgreSQL: «z» (U+007A) va antes que «á» (U+00E1).
        List<TagCount> sorted = List.of(new TagCount("árboles", 1), new TagCount("zeta", 1))
                .stream().sorted(TagCount.RANKING).toList();

        assertEquals(List.of(new TagCount("zeta", 1), new TagCount("árboles", 1)), sorted);
    }
}
