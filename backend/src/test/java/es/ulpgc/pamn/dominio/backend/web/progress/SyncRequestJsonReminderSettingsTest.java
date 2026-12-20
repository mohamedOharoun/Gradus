package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettingsDraft;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** {@code reminderSettings} en la raíz: clave obligatoria, {@code null} u objeto estricto. */
class SyncRequestJsonReminderSettingsTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant UPDATED_AT = Instant.parse("2026-11-24T10:30:00Z");
    private static final String SETTINGS = """
            {"algorithm":"SM2","hour":9,"minute":30,"updatedAt":"2026-11-24T10:30:00Z"}""";

    private final ProgressRequestReader reader = new ProgressRequestReader();

    private ParsedRequest read(String body) {
        return reader.read(body.getBytes(StandardCharsets.UTF_8));
    }

    private ParsedRequest readSettings(String rawSettingsJson) {
        return read("{\"enrollments\":[],\"reminderSettings\":" + rawSettingsJson + "}");
    }

    private static ObjectNode settingsObject() throws JsonProcessingException {
        return (ObjectNode) JSON.readTree(SETTINGS);
    }

    @Test
    void missingReminderSettingsKeyIsMalformed() {
        assertEquals(new ParsedRequest.Malformed(), read("{\"enrollments\":[]}"));
    }

    @Test
    void nullReminderSettingsIsAccepted() {
        ParsedRequest.Parsed parsed = assertInstanceOf(ParsedRequest.Parsed.class, readSettings("null"));

        assertEquals(Optional.empty(), parsed.reminderSettings());
    }

    @Test
    void validReminderSettingsObjectIsAccepted() {
        ParsedRequest.Parsed parsed = assertInstanceOf(ParsedRequest.Parsed.class, readSettings(SETTINGS));

        assertEquals(Optional.of(new ReminderSettingsDraft("SM2", 9, 30, UPDATED_AT)), parsed.reminderSettings());
    }

    @Test
    void updatedAtWithOffsetIsConvertedToUtc() {
        String body = """
                {"algorithm":"FSRS","hour":20,"minute":0,"updatedAt":"2026-11-24T11:30:00+01:00"}""";

        ParsedRequest.Parsed parsed = assertInstanceOf(ParsedRequest.Parsed.class, readSettings(body));

        assertEquals(Optional.of(new ReminderSettingsDraft("FSRS", 20, 0, UPDATED_AT)), parsed.reminderSettings());
    }

    @Test
    void unknownFieldsInsideReminderSettingsAreIgnored() throws JsonProcessingException {
        ObjectNode node = settingsObject();
        node.put("extra", "ignored");
        node.put("version", 2);

        ParsedRequest.Parsed parsed = assertInstanceOf(ParsedRequest.Parsed.class, readSettings(node.toString()));

        assertEquals(Optional.of(new ReminderSettingsDraft("SM2", 9, 30, UPDATED_AT)), parsed.reminderSettings());
    }

    @Test
    void outOfRangeValuesWithValidTypesAreLeftToDomainValidation() throws JsonProcessingException {
        ObjectNode node = settingsObject();
        node.put("algorithm", "XYZ").put("hour", 24).put("minute", 60);

        ParsedRequest.Parsed parsed = assertInstanceOf(ParsedRequest.Parsed.class, readSettings(node.toString()));

        assertEquals(Optional.of(new ReminderSettingsDraft("XYZ", 24, 60, UPDATED_AT)), parsed.reminderSettings());
    }

    @ParameterizedTest
    @ValueSource(strings = {"true", "1", "\"SM2\"", "[]", "{}"})
    void nonObjectOrEmptyReminderSettingsIsMalformed(String value) {
        assertEquals(new ParsedRequest.Malformed(), readSettings(value));
    }

    @ParameterizedTest
    @ValueSource(strings = {"algorithm", "hour", "minute", "updatedAt"})
    void incompleteReminderSettingsObjectIsMalformed(String missingKey) throws JsonProcessingException {
        ObjectNode node = settingsObject();
        node.remove(missingKey);

        assertEquals(new ParsedRequest.Malformed(), readSettings(node.toString()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "algorithm | 123",
            "algorithm | true",
            "algorithm | null",
            "hour      | \"9\"",
            "hour      | 9.5",
            "hour      | 9.0",
            "hour      | true",
            "hour      | null",
            "hour      | 3000000000",
            "minute    | \"30\"",
            "minute    | 30.5",
            "minute    | 30.0",
            "minute    | false",
            "minute    | null",
            "updatedAt | null",
            "updatedAt | 123",
            "updatedAt | \"ayer\"",
            "updatedAt | \"2026-11-24T10:30:00\"",
            "updatedAt | \"+10000-01-01T00:00:00Z\""
    })
    void wrongFieldTypeInsideReminderSettingsIsMalformed(String key, String value) throws JsonProcessingException {
        ObjectNode node = settingsObject();
        node.set(key, JSON.readTree(value));

        assertEquals(new ParsedRequest.Malformed(), readSettings(node.toString()));
    }
}
