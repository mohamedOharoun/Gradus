package es.ulpgc.pamn.dominio.backend.web.course;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import es.ulpgc.pamn.dominio.backend.application.course.Publication;
import es.ulpgc.pamn.dominio.backend.application.course.RatedCourse;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseIssueCode;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseReport;
import es.ulpgc.pamn.dominio.backend.domain.course.Issue;
import es.ulpgc.pamn.dominio.backend.domain.course.JsonPointer;
import es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los cuerpos JSON de §3.7 y §4.4: son el contrato con la app y con los autores. */
class CourseResponsesTest {

    static final ObjectMapper JSON = new ObjectMapper();

    static final Issue ERROR = Issue.at(JsonPointer.root().key("modules").index(1).key("requires").index(0),
            CourseIssueCode.UNKNOWN_PREREQUISITE, "El módulo «bfs» requiere «colas».");
    static final Issue WARNING = Issue.at(JsonPointer.root().key("tags").index(1),
            CourseIssueCode.DUPLICATE_TAG, "Etiqueta repetida.");

    @Test
    void theReportListsErrorsAndWarningsSeparately() throws JsonProcessingException {
        CourseReport report = new CourseReport(List.of(WARNING, ERROR));

        assertEquals("""
                {"valid":false,\
                "errors":[{"code":"UNKNOWN_PREREQUISITE","path":"/modules/1/requires/0",\
                "message":"El módulo «bfs» requiere «colas»."}],\
                "warnings":[{"code":"DUPLICATE_TAG","path":"/tags/1","message":"Etiqueta repetida."}]}""",
                JSON.writeValueAsString(CourseReportResponse.from(report)));
    }

    @Test
    void aReportWithoutErrorsIsValid() throws JsonProcessingException {
        assertEquals("{\"valid\":true,\"errors\":[],\"warnings\":[]}",
                JSON.writeValueAsString(CourseReportResponse.from(CourseReport.EMPTY)));
    }

    @Test
    void theMetadataOfAnUnratedCourseHasNullAverageAndZeroCount() throws JsonProcessingException {
        String sha256 = PublishedCourses.CONTENT.sha256();
        String json = JSON.writeValueAsString(CourseResponse.from(RatedCourse.unrated(PublishedCourses.summary(2))));

        assertEquals("""
                {"id":"00000000-0000-0000-0000-0000000000c1","version":2,\
                "author":{"id":"00000000-0000-0000-0000-000000000001","name":"Ana"},\
                "publishedAt":"2026-11-18T08:35:00Z",\
                "rating":{"average":null,"count":0},\
                "formatVersion":1,\
                "title":"Introducción a los grafos",\
                "description":"Cómo se guarda un grafo en memoria y cómo se recorre en anchura.",\
                "language":"es","tags":["grafos","algoritmos"],"moduleCount":2,\
                "sha256":"%s"}""".formatted(sha256),
                json);

        // «average: null» debe escribirse explícitamente y nunca omitirse.
        assertTrue(json.contains("\"average\":null"), json);
    }

    @Test
    void theMetadataOfARatedCourseIncludesUnroundedAverageAndCount() throws JsonProcessingException {
        RatingSummary rating = new RatingSummary(3, 26); // 26 / (2 * 3) = 4.333333333333333
        RatedCourse ratedCourse = new RatedCourse(PublishedCourses.summary(2), rating);
        String json = JSON.writeValueAsString(CourseResponse.from(ratedCourse));

        JsonNode tree = JSON.readTree(json);
        assertTrue(tree.has("rating"));
        assertEquals(4.333333333333333, tree.get("rating").get("average").asDouble());
        assertEquals(3, tree.get("rating").get("count").asLong());
        assertTrue(json.contains("\"rating\":{\"average\":4.333333333333333,\"count\":3}"), json);
    }

    @Test
    void anUnratedPublishedCourseComesWithItsWarningsAndRatingNone() throws JsonProcessingException {
        RatedCourse unrated = RatedCourse.unrated(PublishedCourses.summary(1));
        Publication.Published published = new Publication.Published(unrated, new CourseReport(List.of(WARNING)));

        String json = JSON.writeValueAsString(PublishedCourseResponse.from(published));

        JsonNode tree = JSON.readTree(json);
        assertEquals(JSON.readTree("""
                {"course": %s, "warnings": [{"code":"DUPLICATE_TAG","path":"/tags/1","message":"Etiqueta repetida."}]}"""
                        .formatted(JSON.writeValueAsString(CourseResponse.from(unrated)))),
                tree);
        assertTrue(tree.get("course").has("rating"));
        assertTrue(tree.get("course").get("rating").get("average").isNull());
        assertEquals(0, tree.get("course").get("rating").get("count").asLong());
    }

    @Test
    void aRatedPublishedCourseKeepsCourseRating() throws JsonProcessingException {
        RatingSummary rating = new RatingSummary(2, 18); // 4.5
        RatedCourse rated = new RatedCourse(PublishedCourses.summary(2), rating);
        Publication.Published published = new Publication.Published(rated, CourseReport.EMPTY);

        String json = JSON.writeValueAsString(PublishedCourseResponse.from(published));

        JsonNode tree = JSON.readTree(json);
        assertEquals(4.5, tree.get("course").get("rating").get("average").asDouble());
        assertEquals(2, tree.get("course").get("rating").get("count").asLong());
    }

    @Test
    void theSearchFieldsNeverLeaveTheServer() throws JsonProcessingException {
        String json = JSON.writeValueAsString(CourseResponse.from(RatedCourse.unrated(PublishedCourses.summary(1))));

        assertFalse(json.contains("searchText") || json.contains("searchTags") || json.contains("sizeBytes"));
    }
}
