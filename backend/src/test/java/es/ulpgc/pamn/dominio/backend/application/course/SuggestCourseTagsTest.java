package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseAuthor;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.TestCourses.course;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SuggestCourseTagsTest {

    static final Instant AT = Instant.parse("2026-11-18T09:00:00Z");
    static final CourseAuthor LUIS =
            new CourseAuthor(UUID.fromString("00000000-0000-0000-0000-000000000002"), "Luis Pérez");

    private final InMemoryCourseRepository repository = new InMemoryCourseRepository();
    private final SuggestCourseTags suggestCourseTags = new SuggestCourseTags(repository);
    private int published;

    UUID publish(CourseAuthor author, String... tags) {
        UUID id = new UUID(0, ++published);
        repository.create(id, author, CourseVersionDraft.of(course().tags(tags).build(), new CourseContent(id + " v1"), AT));
        return id;
    }

    UUID publish(String... tags) {
        return publish(AUTHOR, tags);
    }

    List<String> names(String q) {
        return suggestCourseTags.suggest(q).stream().map(TagCount::name).toList();
    }

    @Test
    void requiresARepository() {
        assertThrows(NullPointerException.class, () -> new SuggestCourseTags(null));
    }

    @Test
    void anEmptyCatalogGivesNoSuggestions() {
        assertEquals(List.of(), suggestCourseTags.suggest("grafos"));
        assertEquals(List.of(), suggestCourseTags.suggest(null));
    }

    @Test
    void nullQueryGivesTheMostFrequent() {
        publish("grafos", "árboles");
        publish("grafos");

        assertEquals(List.of(new TagCount("grafos", 2), new TagCount("árboles", 1)), suggestCourseTags.suggest(null));
    }

    @Test
    void blankQueryGivesTheMostFrequent() {
        publish("grafos", "árboles");
        publish("grafos");

        assertEquals(List.of(new TagCount("grafos", 2), new TagCount("árboles", 1)), suggestCourseTags.suggest("   "));
    }

    @Test
    void matchesASubstring() {
        publish("bases de datos", "grafos", "datos abiertos");

        assertEquals(List.of("bases de datos", "datos abiertos"), names("datos"));
    }

    @Test
    void ignoresCaseInTheQuery() {
        publish("grafos", "árboles");

        assertEquals(List.of("grafos"), names("GRAF"));
    }

    @Test
    void ignoresExtraSpacesInTheQuery() {
        publish("estructuras de datos", "grafos");

        assertEquals(List.of("estructuras de datos"), names("  Estructuras   DE "));
    }

    @Test
    void percentIsLiteral() {
        publish("grafos", "100% teoria");

        assertEquals(List.of("100% teoria"), names("%"));
    }

    @Test
    void underscoreIsLiteral() {
        publish("grafos", "big_data");

        assertEquals(List.of("big_data"), names("_"));
    }

    @Test
    void aTagRemovedInTheLatestVersionDisappears() {
        UUID id = publish("grafos", "obsoleta");
        repository.appendVersion(id, AUTHOR.id(), CourseVersionDraft.of(
                course().tags("grafos").build(), new CourseContent("v2"), AT));

        assertEquals(List.of(new TagCount("grafos", 1)), suggestCourseTags.suggest(null));
    }

    @Test
    void aTagAddedInTheLatestVersionAppears() {
        UUID id = publish("grafos");
        repository.appendVersion(id, AUTHOR.id(), CourseVersionDraft.of(
                course().tags("grafos", "nueva").build(), new CourseContent("v2"), AT));

        assertEquals(List.of(new TagCount("grafos", 1), new TagCount("nueva", 1)), suggestCourseTags.suggest(null));
    }

    @Test
    void aTagRepeatedInOneCourseCountsOnce() {
        publish("Grafos", "grafos", "GRAFOS");

        assertEquals(List.of(new TagCount("grafos", 1)), suggestCourseTags.suggest(null));
    }

    @Test
    void groupsTagsThatDifferInCaseAcrossAuthors() {
        publish(AUTHOR, "Grafos");
        publish(LUIS, "grafos");

        assertEquals(List.of(new TagCount("grafos", 2)), suggestCourseTags.suggest(null));
    }

    @Test
    void ordersByCountThenAlphabetically() {
        publish("b", "a", "c");
        publish("b", "a");
        publish("d");
        publish("d");
        publish("d");

        assertEquals(List.of(new TagCount("d", 3), new TagCount("a", 2), new TagCount("b", 2), new TagCount("c", 1)),
                suggestCourseTags.suggest(null));
    }

    @Test
    void returnsAtMostTheLimit() {
        List<String> all = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            all.add(String.format("t%02d", i));
        }
        // Un curso admite como mucho 10 etiquetas: 12 distintas en total necesitan dos cursos.
        publish(all.subList(0, 10).toArray(String[]::new));
        publish("t09", "t10", "t11", "t12");

        assertEquals(List.of("t09", "t10", "t01", "t02", "t03", "t04", "t05", "t06", "t07", "t08"), names(null));
    }

    @Test
    void returnsTheNormalizedName() {
        publish("Árboles   BINARIOS");

        assertEquals(List.of("árboles binarios"), names(null));
    }

    @Test
    void theLimitParameterOfTheRepositoryIsRespected() {
        // Contrato del puerto CourseTagRepository: el 8b tendrá que cumplir lo mismo en SQL.
        publish("a", "b", "c", "d");

        assertEquals(List.of(new TagCount("a", 1), new TagCount("b", 1), new TagCount("c", 1)),
                repository.countTags(TagQuery.of(null), 3));
    }

    @Test
    void delegatesWithTheFixedLimit() {
        List<Object> received = new ArrayList<>();
        CourseTagRepository spy = (query, limit) -> {
            received.add(query);
            received.add(limit);
            return List.of();
        };

        new SuggestCourseTags(spy).suggest("  GRAFOS ");

        assertEquals(List.of(TagQuery.of("grafos"), TagQuery.LIMIT), received);
    }
}
