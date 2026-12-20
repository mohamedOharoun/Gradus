package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La pausa y el recordatorio por HTTP: ida y vuelta, errores y baja. */
class ProgressControllerReminderTest extends ProgressHttpFixture {

    private static final String PAUSE = "{\"paused\":true,\"updatedAt\":\"2026-11-24T10:30:00Z\"}";
    private static final String REMINDER = """
            {"enabled":true,"nextDueAt":"2027-01-10T09:00:00Z","lastReviewedAt":"2026-11-24T10:20:00Z",\
            "repetitions":1,"lapses":0,"intervalDays":6,"easeFactor":2.5,"leitnerBox":1,\
            "fsrsStability":4.2,"fsrsDifficulty":5.5,"updatedAt":"2026-11-24T10:20:00Z"}""";

    @Test
    void syncWritesPauseAndReminderAsNullWhenThereAreNone() throws Exception {
        JsonNode saved = syncOk(body("null", "null"));

        assertTrue(saved.has("pause") && saved.get("pause").isNull());
        assertTrue(saved.has("reminder") && saved.get("reminder").isNull());
    }

    @Test
    void syncRoundTripsAPauseAndACompleteReminderKeepingTheFutureNextDueAt() throws Exception {
        syncOk(body(PAUSE, REMINDER));

        JsonNode saved = firstEnrollment(post("/api/progress/sync", bearer(ANA_TOKEN),
                "{\"enrollments\":[],\"reminderSettings\":null}"));

        assertEquals(MAPPER.readTree(PAUSE), saved.get("pause"));
        assertEquals(MAPPER.readTree(REMINDER), saved.get("reminder"));
    }

    @Test
    void aReminderWithoutFsrsNorReviewComesBackWithThoseKeysAsNull() throws Exception {
        String reminder = REMINDER.replace("\"2026-11-24T10:20:00Z\",\"repetitions\"", "null,\"repetitions\"")
                .replace("\"fsrsStability\":4.2,\"fsrsDifficulty\":5.5",
                        "\"fsrsStability\":null,\"fsrsDifficulty\":null");

        assertEquals(MAPPER.readTree(reminder), syncOk(body("null", reminder)).get("reminder"));
    }

    @Test
    void sendingNullPauseAndReminderKeepsTheStoredOnes() throws Exception {
        syncOk(body(PAUSE, REMINDER));

        JsonNode saved = syncOk(body("null", "null"));

        assertEquals(MAPPER.readTree(PAUSE), saved.get("pause"));
        assertEquals(MAPPER.readTree(REMINDER), saved.get("reminder"));
    }

    @Test
    void aMissingKeyIs400NamingBothKeysAndStoresNothing() throws Exception {
        String body = body("null", "null").replace(",\"reminder\":null", "");

        HttpResponse<String> response = post("/api/progress/sync", bearer(ANA_TOKEN), body);

        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body()).get("errors").get(0);
        assertEquals("MALFORMED_BODY", error.get("code").asText());
        assertTrue(error.get("message").asText().contains("\"pause\""));
        assertTrue(error.get("message").asText().contains("\"reminder\""));
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void aReminderThatBreaksAnInvariantIs400AndStoresNothing() throws Exception {
        String body = body(PAUSE, REMINDER.replace("\"easeFactor\":2.5", "\"easeFactor\":1.2"));

        HttpResponse<String> response = post("/api/progress/sync", bearer(ANA_TOKEN), body);

        assertEquals(400, response.statusCode());
        JsonNode errors = MAPPER.readTree(response.body()).get("errors");
        assertEquals(1, errors.size());
        assertEquals("body", errors.get(0).get("field").asText());
        assertEquals("MALFORMED_BODY", errors.get(0).get("code").asText());
        assertTrue(errors.get(0).get("message").asText().contains("reminder.easeFactor"));
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void unenrollRemovesTheReminderSoEnrollingAgainStartsWithoutIt() throws Exception {
        syncOk(body(PAUSE, REMINDER));

        HttpResponse<String> deleted = delete("/api/progress/enrollments/" + COURSE_A, bearer(ANA_TOKEN));
        JsonNode again = syncOk(body("null", "null"));

        assertEquals(204, deleted.statusCode());
        assertTrue(again.has("pause") && again.get("pause").isNull());
        assertTrue(again.has("reminder") && again.get("reminder").isNull());
    }

    private static String body(String pause, String reminder) {
        return """
                {"enrollments":[{"courseId":"%s","enrolledAt":"2026-11-24T09:00:00Z","mastered":[],\
                "pause":%s,"reminder":%s}],"reminderSettings":null}""".formatted(COURSE_A, pause, reminder);
    }

    /** Sincroniza, exige 200 y devuelve la única inscripción de la respuesta. */
    private JsonNode syncOk(String body) throws Exception {
        return firstEnrollment(post("/api/progress/sync", bearer(ANA_TOKEN), body));
    }

    private static JsonNode firstEnrollment(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode(), response.body());
        return MAPPER.readTree(response.body()).get("enrollments").get(0);
    }
}
