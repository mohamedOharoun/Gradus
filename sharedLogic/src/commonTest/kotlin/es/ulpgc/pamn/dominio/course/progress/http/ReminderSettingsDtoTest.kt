package es.ulpgc.pamn.dominio.course.progress.http

import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.progress.SyncOutcome
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

// Tests del contrato JSON y HTTP para reminderSettings en POST /api/progress/sync (D1 y D2).
class ReminderSettingsDtoTest {

    private val updatedAt = Instant.parse("2026-04-01T10:15:30.123456Z")

    @Test
    fun `serializes null reminderSettings key`() {
        val text = encodeSyncRequest(ProgressSnapshot(emptyList(), reminderSettings = null))
        val root = Json.parseToJsonElement(text).jsonObject

        assertTrue("reminderSettings" in root)
        assertEquals(JsonNull, root["reminderSettings"])
        assertEquals("""{"enrollments":[],"reminderSettings":null}""", text)
    }

    @Test
    fun `round trips reminderSettings object`() {
        val settings = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(8, 45), updatedAt)
        val encoded = encodeSyncRequest(ProgressSnapshot(emptyList(), reminderSettings = settings))
        val root = Json.parseToJsonElement(encoded).jsonObject
        val rsJson = root.getValue("reminderSettings").jsonObject

        assertEquals("LEITNER", rsJson.getValue("algorithm").jsonPrimitive.content)
        assertEquals(8, rsJson.getValue("hour").jsonPrimitive.int)
        assertEquals(45, rsJson.getValue("minute").jsonPrimitive.int)
        assertEquals("2026-04-01T10:15:30.123456Z", rsJson.getValue("updatedAt").jsonPrimitive.content)

        val responseBody = """{"enrollments":[],"reminderSettings":$rsJson,"skipped":[]}"""
        val decoded = assertNotNull(decodeSyncResponse(responseBody))
        assertEquals(settings, decoded.remote.reminderSettings)
    }

    @Test
    fun `fails decoding when reminderSettings key is missing`() {
        assertNull(decodeSyncResponse("""{"enrollments":[],"skipped":[]}"""))
    }

    @Test
    fun `rejects unknown algorithm on decode`() {
        val body = """{"enrollments":[],"reminderSettings":{"algorithm":"UNKNOWN","hour":9,"minute":0,"updatedAt":"2026-04-01T10:00:00Z"},"skipped":[]}"""
        assertNull(decodeSyncResponse(body))
    }

    @Test
    fun `rejects out of range hour on decode`() {
        val negative = """{"enrollments":[],"reminderSettings":{"algorithm":"SM2","hour":-1,"minute":0,"updatedAt":"2026-04-01T10:00:00Z"},"skipped":[]}"""
        val tooHigh = """{"enrollments":[],"reminderSettings":{"algorithm":"SM2","hour":24,"minute":0,"updatedAt":"2026-04-01T10:00:00Z"},"skipped":[]}"""

        assertNull(decodeSyncResponse(negative))
        assertNull(decodeSyncResponse(tooHigh))
    }

    @Test
    fun `rejects out of range minute on decode`() {
        val negative = """{"enrollments":[],"reminderSettings":{"algorithm":"FSRS","hour":9,"minute":-1,"updatedAt":"2026-04-01T10:00:00Z"},"skipped":[]}"""
        val tooHigh = """{"enrollments":[],"reminderSettings":{"algorithm":"FSRS","hour":9,"minute":60,"updatedAt":"2026-04-01T10:00:00Z"},"skipped":[]}"""

        assertNull(decodeSyncResponse(negative))
        assertNull(decodeSyncResponse(tooHigh))
    }

    @Test
    fun `rejects invalid updatedAt on decode`() {
        val badDate = """{"enrollments":[],"reminderSettings":{"algorithm":"SM2","hour":9,"minute":30,"updatedAt":"not-a-date"},"skipped":[]}"""
        val missingZone = """{"enrollments":[],"reminderSettings":{"algorithm":"SM2","hour":9,"minute":30,"updatedAt":"2026-04-01T10:00:00"},"skipped":[]}"""

        assertNull(decodeSyncResponse(badDate))
        assertNull(decodeSyncResponse(missingZone))
    }

    @Test
    fun `rejects encoding reminderSettings without updatedAt`() {
        val withoutUpdatedAt = ProgressSnapshot(
            enrollments = emptyList(),
            reminderSettings = ReminderSettings(ReminderAlgorithm.SM2, ReminderTime(19, 0), updatedAt = null),
        )

        assertFailsWith<IllegalArgumentException> {
            encodeSyncRequest(withoutUpdatedAt)
        }
    }

    @Test
    fun `formats updatedAt as iso8601 utc`() {
        val withNanos = Instant.parse("2026-04-01T10:15:30.123456789Z")
        val settings = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(21, 5), withNanos)
        val encoded = encodeSyncRequest(ProgressSnapshot(emptyList(), reminderSettings = settings))
        val rsJson = Json.parseToJsonElement(encoded).jsonObject.getValue("reminderSettings").jsonObject

        assertEquals("2026-04-01T10:15:30.123456Z", rsJson.getValue("updatedAt").jsonPrimitive.content)
    }

    @Test
    fun `http gateway sends and decodes reminderSettings with mock engine`() = runTest {
        val local = ReminderSettings(ReminderAlgorithm.FSRS, ReminderTime(7, 30), updatedAt)
        val remote = ReminderSettings(ReminderAlgorithm.LEITNER, ReminderTime(20, 0), Instant.parse("2026-04-02T08:00:00Z"))
        var capturedBody: String? = null
        val gateway = progressGatewayAnswering { request ->
            capturedBody = (request.body as TextContent).text
            respond(
                content = """{"enrollments":[],"reminderSettings":{"algorithm":"LEITNER","hour":20,"minute":0,"updatedAt":"2026-04-02T08:00:00Z"},"skipped":[]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val outcome = gateway.sync(testSession, ProgressSnapshot(emptyList(), reminderSettings = local))

        val sentRoot = Json.parseToJsonElement(assertNotNull(capturedBody)).jsonObject
        val sentSettings = sentRoot.getValue("reminderSettings").jsonObject
        assertEquals("FSRS", sentSettings.getValue("algorithm").jsonPrimitive.content)
        assertEquals(7, sentSettings.getValue("hour").jsonPrimitive.int)
        assertEquals(30, sentSettings.getValue("minute").jsonPrimitive.int)
        assertEquals("2026-04-01T10:15:30.123456Z", sentSettings.getValue("updatedAt").jsonPrimitive.content)

        val synced = assertIs<SyncOutcome.Synced>(outcome)
        assertEquals(remote, synced.response.remote.reminderSettings)
    }

    @Test
    fun `http gateway returns server failure when reminderSettings is invalid`() = runTest {
        val gateway = progressGatewayAnswering {
            respond(
                content = """{"enrollments":[],"reminderSettings":{"algorithm":"INVALID","hour":9,"minute":0,"updatedAt":"2026-04-02T08:00:00Z"},"skipped":[]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        assertEquals(SyncOutcome.ServerFailure, gateway.sync(testSession, noPending))
    }
}
