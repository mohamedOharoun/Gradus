package es.ulpgc.pamn.dominio.backend.domain.course;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TagQueryTest {

    @Test
    void nullGivesAnEmptyFragment() {
        assertEquals("", TagQuery.of(null).fragment());
    }

    @Test
    void blankGivesAnEmptyFragment() {
        assertEquals("", TagQuery.of("  \t ").fragment());
    }

    @Test
    void anEmptyFragmentAcceptsAnyTag() {
        assertTrue(TagQuery.of(null).matches("grafos"));
        assertTrue(TagQuery.of("").matches("árboles"));
    }

    @Test
    void normalizesCaseSpacesAndTrimming() {
        TagQuery query = TagQuery.of("  Estructuras   DE ");

        assertEquals("estructuras de", query.fragment());
        assertTrue(query.matches("estructuras de datos"));
    }

    @Test
    void keepsAccents() {
        assertFalse(TagQuery.of("arbol").matches("árboles"));
        assertTrue(TagQuery.of("árbol").matches("árboles"));
    }

    @Test
    void matchesASubstringAnywhere() {
        TagQuery query = TagQuery.of("datos");

        assertTrue(query.matches("datos"));
        assertTrue(query.matches("datos abiertos"));
        assertTrue(query.matches("bases de datos"));
        assertTrue(query.matches("grandes datos masivos"));
        assertFalse(query.matches("grafos"));
    }

    @Test
    void anInnerSpaceIsLiteral() {
        assertTrue(TagQuery.of("estructuras de").matches("estructuras de datos"));
        assertFalse(TagQuery.of("estructuras de").matches("estructuras-de-datos"));
    }

    @Test
    void percentIsLiteral() {
        TagQuery query = TagQuery.of("%");

        assertFalse(query.matches("grafos"));
        assertTrue(query.matches("100% teoria"));
    }

    @Test
    void underscoreIsLiteral() {
        TagQuery query = TagQuery.of("_");

        assertFalse(query.matches("grafos"));
        assertTrue(query.matches("big_data"));
    }

    @Test
    void hashIsLiteral() {
        assertFalse(TagQuery.of("#datos").matches("datos"));
        assertTrue(TagQuery.of("#datos").matches("#datos"));
    }

    @Test
    void limitIsTen() {
        assertEquals(10, TagQuery.LIMIT);
    }

    @Test
    void requiresAFragment() {
        assertThrows(NullPointerException.class, () -> new TagQuery(null));
    }
}
