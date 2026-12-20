package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Preferencias globales de recordatorios por HTTP: ida y vuelta, LWW, validación 400 y aislamiento. */
class ProgressControllerReminderSettingsTest extends ProgressHttpFixture {

    private static final String SETTINGS_T1 = """
            {"algorithm":"SM2","hour":9,"minute":0,"updatedAt":"2026-11-24T10:00:00Z"}""";
    private static final String SETTINGS_T2 = """
            {"algorithm":"FSRS","hour":20,"minute":30,"updatedAt":"2026-11-25T10:00:00Z"}""";

    @Test
    void returnsReminderSettingsAsNullWhenNeverSaved() throws Exception {
        HttpResponse<String> response = sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":null}");

        assertEquals(200, response.statusCode());
        JsonNode json = MAPPER.readTree(response.body());
        assertTrue(json.has("reminderSettings") && json.get("reminderSettings").isNull());
    }

    @Test
    void roundTripsReminderSettingsWithEmptyEnrollments() throws Exception {
        HttpResponse<String> upload = sync(ANA_TOKEN,
                "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T1 + "}");
        HttpResponse<String> download = sync(ANA_TOKEN,
                "{\"enrollments\":[],\"reminderSettings\":null}");

        assertEquals(200, upload.statusCode());
        assertEquals(200, download.statusCode());
        assertEquals(MAPPER.readTree(SETTINGS_T1), MAPPER.readTree(upload.body()).get("reminderSettings"));
        assertEquals(MAPPER.readTree(SETTINGS_T1), MAPPER.readTree(download.body()).get("reminderSettings"));
    }

    @Test
    void serverWinsAgainstOlderIncomingValue() throws Exception {
        sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T2 + "}");

        HttpResponse<String> staleUpload = sync(ANA_TOKEN,
                "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T1 + "}");

        assertEquals(200, staleUpload.statusCode());
        assertEquals(MAPPER.readTree(SETTINGS_T2), MAPPER.readTree(staleUpload.body()).get("reminderSettings"));
    }

    @Test
    void resendingSameReminderSettingsTwiceIsIdempotent() throws Exception {
        String body = "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T1 + "}";

        HttpResponse<String> first = sync(ANA_TOKEN, body);
        HttpResponse<String> second = sync(ANA_TOKEN, body);

        assertEquals(200, first.statusCode());
        assertEquals(200, second.statusCode());
        assertEquals(first.body(), second.body());
        assertEquals(MAPPER.readTree(SETTINGS_T1), MAPPER.readTree(second.body()).get("reminderSettings"));
    }

    @Test
    void futureUpdatedAtIsClampedToServerNow() throws Exception {
        String futureBody = """
                {"enrollments":[],"reminderSettings":{"algorithm":"LEITNER","hour":18,"minute":45,\
                "updatedAt":"2029-05-01T12:00:00Z"}}""";

        HttpResponse<String> response = sync(ANA_TOKEN, futureBody);

        assertEquals(200, response.statusCode());
        JsonNode returned = MAPPER.readTree(response.body()).get("reminderSettings");
        assertEquals("LEITNER", returned.get("algorithm").asText());
        assertEquals(18, returned.get("hour").asInt());
        assertEquals(45, returned.get("minute").asInt());
        assertEquals("2026-11-28T10:00:00Z", returned.get("updatedAt").asText());
    }

    @Test
    void hourOutOfRangeReturns400AndPersistsNothingIncludingEnrollments() throws Exception {
        String body = bodyWithEnrollment("""
                {"algorithm":"SM2","hour":24,"minute":0,"updatedAt":"2026-11-24T10:00:00Z"}""");

        HttpResponse<String> response = sync(ANA_TOKEN, body);

        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body()).get("errors").get(0);
        assertEquals("body", error.get("field").asText());
        assertEquals("MALFORMED_BODY", error.get("code").asText());
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
        assertTrue(enrollments.findProgress(ANA.id()).reminderSettings().isEmpty());
    }

    @Test
    void unknownAlgorithmReturns400AndPersistsNothingIncludingEnrollments() throws Exception {
        String body = bodyWithEnrollment("""
                {"algorithm":"XYZ","hour":9,"minute":0,"updatedAt":"2026-11-24T10:00:00Z"}""");

        HttpResponse<String> response = sync(ANA_TOKEN, body);

        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body()).get("errors").get(0);
        assertEquals("body", error.get("field").asText());
        assertEquals("MALFORMED_BODY", error.get("code").asText());
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
        assertTrue(enrollments.findProgress(ANA.id()).reminderSettings().isEmpty());
    }

    @Test
    void missingReminderSettingsKeyReturns400AndPersistsNothing() throws Exception {
        String body = """
                {"enrollments":[{"courseId":"%s","enrolledAt":"2026-11-24T09:00:00Z","mastered":[],\
                "pause":null,"reminder":null}]}""".formatted(COURSE_A);

        HttpResponse<String> response = sync(ANA_TOKEN, body);

        assertEquals(400, response.statusCode());
        JsonNode error = MAPPER.readTree(response.body()).get("errors").get(0);
        assertEquals("MALFORMED_BODY", error.get("code").asText());
        assertTrue(error.get("message").asText().contains("\"reminderSettings\""));
        assertTrue(enrollments.findAll(ANA.id()).isEmpty());
    }

    @Test
    void sendingNullReminderSettingsKeepsStoredValueUntouched() throws Exception {
        sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T1 + "}");

        HttpResponse<String> response = sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":null}");

        assertEquals(200, response.statusCode());
        assertEquals(MAPPER.readTree(SETTINGS_T1), MAPPER.readTree(response.body()).get("reminderSettings"));
    }

    @Test
    void userADoesNotSeeUserBReminderSettings() throws Exception {
        sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T1 + "}");

        HttpResponse<String> luisRead = sync(LUIS_TOKEN, "{\"enrollments\":[],\"reminderSettings\":null}");
        assertEquals(200, luisRead.statusCode());
        assertTrue(MAPPER.readTree(luisRead.body()).get("reminderSettings").isNull());

        sync(LUIS_TOKEN, "{\"enrollments\":[],\"reminderSettings\":" + SETTINGS_T2 + "}");
        HttpResponse<String> anaRead = sync(ANA_TOKEN, "{\"enrollments\":[],\"reminderSettings\":null}");
        assertEquals(200, anaRead.statusCode());
        assertEquals(MAPPER.readTree(SETTINGS_T1), MAPPER.readTree(anaRead.body()).get("reminderSettings"));
    }

    private HttpResponse<String> sync(es.ulpgc.pamn.dominio.backend.domain.session.SessionToken token, String body)
            throws Exception {
        return post("/api/progress/sync", bearer(token), body);
    }

    private static String bodyWithEnrollment(String reminderSettingsJson) {
        return """
                {"enrollments":[{"courseId":"%s","enrolledAt":"2026-11-24T09:00:00Z","mastered":[],\
                "pause":null,"reminder":null}],"reminderSettings":%s}"""
                .formatted(COURSE_A, reminderSettingsJson);
    }
}
