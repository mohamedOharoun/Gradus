package es.ulpgc.pamn.dominio.backend.web.progress;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPauseDraft;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** {@code pause} y {@code reminder}: obligatorios, {@code null} u objeto completo. Los rangos son del dominio. */
class ProgressRequestReaderReminderTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant PAUSED_AT = Instant.parse("2026-11-24T10:30:00Z");
    private static final Instant REVIEWED_AT = Instant.parse("2026-11-24T10:20:00Z");
    private static final Instant DUE = Instant.parse("2027-01-10T09:00:00Z");

    private static final String PAUSE = "{\"paused\":true,\"updatedAt\":\"2026-11-24T10:30:00Z\"}";
    private static final String REMINDER = """
            {"enabled":true,"nextDueAt":"2027-01-10T09:00:00Z","lastReviewedAt":"2026-11-24T10:20:00Z",
             "repetitions":1,"lapses":2,"intervalDays":6,"easeFactor":2.5,"leitnerBox":3,
             "fsrsStability":4.2,"fsrsDifficulty":5.5,"updatedAt":"2026-11-24T10:20:00Z"}""";

    private final ProgressRequestReader reader = new ProgressRequestReader();

    private static ObjectNode tree(String json) throws JsonProcessingException {
        return (ObjectNode) JSON.readTree(json);
    }

    private static ObjectNode enrollment() throws JsonProcessingException {
        ObjectNode enrollment = tree(
                "{\"courseId\":\"c\",\"enrolledAt\":\"2026-11-24T10:00:00Z\",\"mastered\":[]}");
        enrollment.set("pause", tree(PAUSE));
        enrollment.set("reminder", tree(REMINDER));
        return enrollment;
    }

    private ParsedRequest read(ObjectNode enrollment) {
        return reader.read(("{\"enrollments\":[" + enrollment + "],\"reminderSettings\":null}")
                .getBytes(StandardCharsets.UTF_8));
    }

    private EnrollmentDraft draft(ObjectNode enrollment) {
        return assertInstanceOf(ParsedRequest.Parsed.class, read(enrollment)).enrollments().get(0);
    }

    private static void assertMalformed(ParsedRequest parsed) {
        assertEquals(new ParsedRequest.Malformed(), parsed);
    }

    @Test
    void aPauseAndACompleteReminderAreRead() throws JsonProcessingException {
        EnrollmentDraft draft = draft(enrollment());

        assertEquals(Optional.of(new EnrollmentPauseDraft(true, PAUSED_AT)), draft.pause());
        assertEquals(Optional.of(new CourseReminderDraft(true, DUE, Optional.of(REVIEWED_AT), 1, 2, 6, 2.5, 3,
                Optional.of(4.2), Optional.of(5.5), REVIEWED_AT)), draft.reminder());
    }

    @Test
    void nullPauseAndNullReminderAreRead() throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        enrollment.putNull("pause");
        enrollment.putNull("reminder");

        assertEquals(Optional.empty(), draft(enrollment).pause());
        assertEquals(Optional.empty(), draft(enrollment).reminder());
    }

    @Test
    void theNullableFieldsOfTheReminderCanBeNull() throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ObjectNode reminder = (ObjectNode) enrollment.get("reminder");
        reminder.putNull("lastReviewedAt");
        reminder.putNull("fsrsStability");
        reminder.putNull("fsrsDifficulty");

        assertEquals(Optional.of(new CourseReminderDraft(true, DUE, Optional.empty(), 1, 2, 6, 2.5, 3,
                Optional.empty(), Optional.empty(), REVIEWED_AT)), draft(enrollment).reminder());
    }

    @Test
    void wholeNumbersAreValidDecimals() throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("reminder")).put("easeFactor", 2).put("fsrsStability", 4);

        CourseReminderDraft reminder = draft(enrollment).reminder().orElseThrow();

        assertEquals(2.0, reminder.easeFactor());
        assertEquals(Optional.of(4.0), reminder.fsrsStability());
    }

    @Test
    void unknownFieldsInsidePauseAndReminderAreIgnored() throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("pause")).put("extra", 1);
        ((ObjectNode) enrollment.get("reminder")).put("extra", "x");

        assertEquals(draft(enrollment()), draft(enrollment));
    }

    @Test
    void valuesOutOfRangeAndHalfAnFsrsAreLeftToTheDomain() throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("reminder")).put("easeFactor", 1.2).put("intervalDays", 0)
                .putNull("fsrsDifficulty");

        assertInstanceOf(ParsedRequest.Parsed.class, read(enrollment));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pause", "reminder"})
    void anEnrollmentWithoutTheKeyIsMalformed(String key) throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        enrollment.remove(key);

        assertMalformed(read(enrollment));
    }

    @ParameterizedTest
    @ValueSource(strings = {"paused", "updatedAt"})
    void aPauseWithoutAKeyIsMalformed(String key) throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("pause")).remove(key);

        assertMalformed(read(enrollment));
    }

    @ParameterizedTest
    @ValueSource(strings = {"enabled", "nextDueAt", "lastReviewedAt", "repetitions", "lapses", "intervalDays",
            "easeFactor", "leitnerBox", "fsrsStability", "fsrsDifficulty", "updatedAt"})
    void aReminderWithoutAKeyIsMalformed(String key) throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("reminder")).remove(key);

        assertMalformed(read(enrollment));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "pause    | true", "pause    | 1", "pause    | \"x\"", "pause    | []", "pause    | {}",
            "reminder | false", "reminder | 1", "reminder | \"x\"", "reminder | []", "reminder | {}"})
    void aPauseOrReminderThatIsNotACompleteObjectIsMalformed(String key, String value)
            throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        enrollment.set(key, JSON.readTree(value));

        assertMalformed(read(enrollment));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "paused | \"true\"", "paused | 1", "paused | null",
            "updatedAt | 5", "updatedAt | \"ayer\"", "updatedAt | null"})
    void aPauseFieldOfTheWrongTypeIsMalformed(String key, String value) throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("pause")).set(key, JSON.readTree(value));

        assertMalformed(read(enrollment));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "enabled | 1", "enabled | null",
            "nextDueAt | null", "nextDueAt | \"ayer\"", "nextDueAt | \"+10000-01-01T00:00:00Z\"",
            "lastReviewedAt | 5", "lastReviewedAt | \"ayer\"",
            "repetitions | 1.5", "repetitions | \"1\"", "repetitions | 3000000000", "repetitions | null",
            "lapses | 1.0", "intervalDays | \"6\"", "leitnerBox | true",
            "easeFactor | \"2.5\"", "easeFactor | null",
            "fsrsStability | \"4.2\"", "fsrsDifficulty | true",
            "updatedAt | null"})
    void aReminderFieldOfTheWrongTypeIsMalformed(String key, String value) throws JsonProcessingException {
        ObjectNode enrollment = enrollment();
        ((ObjectNode) enrollment.get("reminder")).set(key, JSON.readTree(value));

        assertMalformed(read(enrollment));
    }
}
