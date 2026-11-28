package es.ulpgc.pamn.dominio.backend.web.course;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.ulpgc.pamn.dominio.backend.application.course.RatedCourse;
import es.ulpgc.pamn.dominio.backend.application.course.RatedCourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los cuerpos de la consulta (§4.4 y §4.5). */
class CatalogResponsesTest {

    static final ObjectMapper JSON = new ObjectMapper();

    /** Contenido con espacios y saltos de línea propios del autor: deben llegar tal cual. */
    static final String AUTHOR_TEXT = "{\n  \"formatVersion\": 1,   \"title\":\"Grafos\"\n}";

    static CourseVersion version() {
        CourseVersionDraft draft = CourseVersionDraft.of(PublishedCourses.DOCUMENT, new CourseContent(AUTHOR_TEXT),
                PublishedCourses.PUBLISHED_AT);
        return CourseVersion.of(PublishedCourses.COURSE_ID, 1, PublishedCourses.AUTHOR, draft);
    }

    @Test
    void aVersionIsItsMetadataPlusTheContentAsJsonWithRatingUnwrappedAtRootLevel() throws JsonProcessingException {
        RatedCourseVersion ratedVersion = new RatedCourseVersion(version(), RatingSummary.NONE);
        String rawJson = JSON.writeValueAsString(CourseVersionResponse.from(ratedVersion));
        JsonNode json = JSON.readTree(rawJson);

        assertEquals("00000000-0000-0000-0000-0000000000c1", json.get("id").asText());
        assertEquals("Ana", json.get("author").get("name").asText());
        // @JsonUnwrapped: rating aparece al mismo nivel que id y content, nunca dentro de un objeto «course»
        assertFalse(json.has("course"));
        assertTrue(json.has("rating"));
        assertTrue(json.get("rating").get("average").isNull());
        assertEquals(0, json.get("rating").get("count").asLong());
        assertTrue(rawJson.contains("\"average\":null"), rawJson);

        // «content» es un objeto JSON, no un texto con el JSON dentro.
        assertTrue(json.get("content").isObject());
        assertEquals("Grafos", json.get("content").get("title").asText());
    }

    @Test
    void aRatedVersionUnwrapsRatingAtRootLevelWithoutRounding() throws JsonProcessingException {
        RatingSummary rating = new RatingSummary(3, 26); // 4.333333333333333
        RatedCourseVersion ratedVersion = new RatedCourseVersion(version(), rating);
        String rawJson = JSON.writeValueAsString(CourseVersionResponse.from(ratedVersion));
        JsonNode json = JSON.readTree(rawJson);

        assertFalse(json.has("course"));
        assertTrue(json.has("rating"));
        assertEquals(4.333333333333333, json.get("rating").get("average").asDouble());
        assertEquals(3, json.get("rating").get("count").asLong());
        assertTrue(rawJson.contains("\"rating\":{\"average\":4.333333333333333,\"count\":3}"), rawJson);
    }

    @Test
    void theContentIsInsertedExactlyAsItWasPublished() throws JsonProcessingException {
        RatedCourseVersion ratedVersion = new RatedCourseVersion(version(), RatingSummary.NONE);
        String json = JSON.writeValueAsString(CourseVersionResponse.from(ratedVersion));

        // Ni se reformatea ni se vuelve a serializar: los mismos caracteres, y por tanto los mismos bytes.
        assertTrue(json.endsWith(",\"content\":" + AUTHOR_TEXT + "}"), json);
    }

    @Test
    void aPageListsItsItemsWithItsPositionAndTheTotal() throws JsonProcessingException {
        RatedCourse unrated = RatedCourse.unrated(PublishedCourses.summary(1));
        RatedCourse rated = new RatedCourse(PublishedCourses.summary(2), new RatingSummary(2, 17));
        Page<RatedCourse> page = new Page<>(List.of(unrated, rated), new PageRequest(2, 2), 37);

        assertEquals(JSON.readTree("""
                {"items": [%s, %s], "page": 2, "size": 2, "total": 37}"""
                        .formatted(JSON.writeValueAsString(CourseResponse.from(unrated)),
                                JSON.writeValueAsString(CourseResponse.from(rated)))),
                JSON.readTree(JSON.writeValueAsString(CoursePageResponse.from(page))));
    }

    @Test
    void aCourseListWrapsEachCourseResponseUnderCourses() throws JsonProcessingException {
        RatedCourse first = RatedCourse.unrated(PublishedCourses.summary(1));
        RatedCourse second = new RatedCourse(PublishedCourses.summary(2), new RatingSummary(1, 9));

        assertEquals(JSON.readTree("""
                {"courses": [%s, %s]}"""
                        .formatted(JSON.writeValueAsString(CourseResponse.from(first)),
                                JSON.writeValueAsString(CourseResponse.from(second)))),
                JSON.readTree(JSON.writeValueAsString(CourseListResponse.from(List.of(first, second)))));
    }

    @Test
    void anEmptyCourseListSerializesAsEmptyCoursesArray() throws JsonProcessingException {
        assertEquals(JSON.readTree("""
                {"courses": []}"""),
                JSON.readTree(JSON.writeValueAsString(CourseListResponse.from(List.of()))));
    }
}
