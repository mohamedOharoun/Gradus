package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;
import es.ulpgc.pamn.dominio.backend.application.progress.SyncProgress;
import es.ulpgc.pamn.dominio.backend.application.progress.UnenrollCourse;
import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.MasteredModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressControllerTest extends ProgressHttpFixture {

    private static final UUID COURSE_B = UUID.fromString("1c9a2f3b-4d5e-4f6a-9b0c-1d2e3f4a5b6c");
    private static final UUID COURSE_UNKNOWN = UUID.fromString("99999999-9999-4999-8999-999999999999");

    @Test
    void constructorRejectsNullDependencies() {
        ProgressRequestReader reader = new ProgressRequestReader();
        SyncProgress sync = new SyncProgress(enrollments, ids -> ids, CLOCK);
        UnenrollCourse unenroll = new UnenrollCourse(enrollments);

        assertThrows(NullPointerException.class, () -> new ProgressController(null, sync, unenroll));
        assertThrows(NullPointerException.class, () -> new ProgressController(reader, null, unenroll));
        assertThrows(NullPointerException.class, () -> new ProgressController(reader, sync, null));
    }

    @Test
    void unenrollReturns401WithoutAuthorizationHeader() throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1")));

        HttpResponse<String> response = delete("/api/progress/enrollments/" + COURSE_A, null);

        assertEquals(401, response.statusCode());
        assertEquals(Optional.of("Bearer"), response.headers().firstValue("WWW-Authenticate"));
        JsonNode errors = MAPPER.readTree(response.body()).get("errors");
        assertEquals(1, errors.size());
        assertEquals("authorization", errors.get(0).get("field").asText());
        assertEquals("UNAUTHENTICATED", errors.get(0).get("code").asText());
        assertTrue(enrollments.deleteCalls().isEmpty());
        assertEquals(1, enrollments.findAll(ANA.id()).size());
    }

    @Test
    void unenrollReturns401WithInvalidToken() throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1")));

        HttpResponse<String> response = delete("/api/progress/enrollments/" + COURSE_A, "Bearer token-invalido");

        assertEquals(401, response.statusCode());
        assertEquals(Optional.of("Bearer"), response.headers().firstValue("WWW-Authenticate"));
        JsonNode errors = MAPPER.readTree(response.body()).get("errors");
        assertEquals(1, errors.size());
        assertEquals("UNAUTHENTICATED", errors.get(0).get("code").asText());
        assertTrue(enrollments.deleteCalls().isEmpty());
        assertEquals(1, enrollments.findAll(ANA.id()).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-uuid", "1-2-3-4-5"})
    void unenrollReturns404WhenCourseIdIsNotACanonicalUuid(String rawCourseId) throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1")));

        HttpResponse<String> response = delete("/api/progress/enrollments/" + rawCourseId, bearer(ANA_TOKEN));

        assertEquals(404, response.statusCode());
        JsonNode errors = MAPPER.readTree(response.body()).get("errors");
        assertEquals(1, errors.size());
        assertEquals("courseId", errors.get(0).get("field").asText());
        assertEquals("COURSE_NOT_FOUND", errors.get(0).get("code").asText());
        assertFalse(errors.get(0).get("message").asText().isBlank());
        assertTrue(enrollments.deleteCalls().isEmpty());
        assertEquals(1, enrollments.findAll(ANA.id()).size());
    }

    @Test
    void unenrollReturns204WithEmptyBodyAndRemovesEnrollmentAndModules() throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1", "mod-2")));

        HttpResponse<String> response = delete("/api/progress/enrollments/" + COURSE_A, bearer(ANA_TOKEN));

        assertEquals(204, response.statusCode());
        assertEquals("", response.body());
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void unenrollAcceptsUppercaseUuid() throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1")));

        HttpResponse<String> response = delete(
                "/api/progress/enrollments/" + COURSE_A.toString().toUpperCase(), bearer(ANA_TOKEN));

        assertEquals(204, response.statusCode());
        assertEquals("", response.body());
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void unenrollIsIdempotentWhenRepeatedOrWhenCourseIsNotEnrolled() throws Exception {
        enrollments.mergeAll(ANA.id(), List.of(enrollment(COURSE_A, "mod-1")));

        HttpResponse<String> first = delete("/api/progress/enrollments/" + COURSE_A, bearer(ANA_TOKEN));
        HttpResponse<String> second = delete("/api/progress/enrollments/" + COURSE_A, bearer(ANA_TOKEN));
        HttpResponse<String> unknown = delete("/api/progress/enrollments/" + COURSE_UNKNOWN, bearer(ANA_TOKEN));

        assertEquals(204, first.statusCode());
        assertEquals("", first.body());
        assertEquals(204, second.statusCode());
        assertEquals("", second.body());
        assertEquals(204, unknown.statusCode());
        assertEquals("", unknown.body());
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void unenrollOnlyDeletesRequestedCourseForAuthenticatedUser() throws Exception {
        Enrollment anaCourseA = enrollment(COURSE_A, "mod-a1");
        Enrollment anaCourseB = enrollment(COURSE_B, "mod-b1");
        Enrollment luisCourseA = enrollment(COURSE_A, "mod-a1");
        enrollments.mergeAll(ANA.id(), List.of(anaCourseA, anaCourseB));
        enrollments.mergeAll(LUIS.id(), List.of(luisCourseA));

        HttpResponse<String> response = delete("/api/progress/enrollments/" + COURSE_A, bearer(ANA_TOKEN));

        assertEquals(204, response.statusCode());
        assertEquals(List.of(anaCourseB), enrollments.findAll(ANA.id()));
        assertEquals(List.of(luisCourseA), enrollments.findAll(LUIS.id()));
    }

    @Test
    void syncStillResponds200WithTheSameControllerInstance() throws Exception {
        String body = """
                {
                  "enrollments": [
                    {
                      "courseId": "%s",
                      "enrolledAt": "2026-11-28T09:00:00Z",
                      "mastered": [
                        { "moduleId": "mod-1", "masteredAt": "2026-11-28T09:30:00Z" }
                      ],
                      "pause": null,
                      "reminder": null
                    }
                  ],
                  "reminderSettings": null
                }
                """.formatted(COURSE_A);

        HttpResponse<String> response = post("/api/progress/sync", bearer(ANA_TOKEN), body);

        assertEquals(200, response.statusCode());
        JsonNode json = MAPPER.readTree(response.body());
        assertEquals(1, json.get("enrollments").size());
        assertEquals(COURSE_A.toString(), json.get("enrollments").get(0).get("courseId").asText());
        assertEquals(1, json.get("enrollments").get(0).get("mastered").size());
        assertEquals(0, json.get("skipped").size());
    }

    private static Enrollment enrollment(UUID courseId, String... moduleIds) {
        List<MasteredModule> modules = java.util.Arrays.stream(moduleIds)
                .map(id -> new MasteredModule(id, NOW))
                .toList();
        return new Enrollment(courseId, NOW, modules, Optional.empty(), Optional.empty());
    }
}
