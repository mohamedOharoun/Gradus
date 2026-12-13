package es.ulpgc.pamn.dominio.backend.web.course;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** El cuerpo de {@code GET /api/courses/tags}. */
class CourseTagResponsesTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void twoTagsAreSerializedInOrderUnderTags() throws JsonProcessingException {
        CourseTagListResponse response = CourseTagListResponse.from(
                List.of(new TagCount("grafos", 3), new TagCount("estructuras de datos", 1)));

        assertEquals(JSON.readTree("""
                {"tags": [{"name": "grafos", "courseCount": 3},
                          {"name": "estructuras de datos", "courseCount": 1}]}"""),
                JSON.readTree(JSON.writeValueAsString(response)));
    }

    @Test
    void noTagsIsAnEmptyArrayNotNull() throws JsonProcessingException {
        assertEquals(JSON.readTree("""
                {"tags": []}"""),
                JSON.readTree(JSON.writeValueAsString(CourseTagListResponse.from(List.of()))));
    }

    @Test
    void accentsAreKept() throws JsonProcessingException {
        assertEquals("álgebra", JSON.readTree(JSON.writeValueAsString(
                CourseTagListResponse.from(List.of(new TagCount("álgebra", 2))))).at("/tags/0/name").asText());
    }
}
