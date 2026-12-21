package es.ulpgc.pamn.dominio.course.progress.http

import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

// Del progreso de la app al cuerpo de POST /api/progress/sync (backend/docs/api-progreso.md).
// Todos los campos son obligatorios en el contrato, también `mastered` vacío y `pause`/`reminder` nulos.
class SyncRequestEncodingTest {

    private val enrolledAt = Instant.parse("2026-11-24T10:00:00Z")
    private val masteredAt = Instant.parse("2026-11-24T10:20:00Z")
    private val pauseUpdatedAt = Instant.parse("2026-11-24T11:00:00Z")
    private val reminderUpdatedAt = Instant.parse("2026-11-24T12:00:00Z")
    private val nextDueAt = Instant.parse("2026-11-26T19:00:00Z")
    private val lastReviewedAt = Instant.parse("2026-11-24T11:30:00Z")

    @Test
    fun `an enrollment without mastered modules writes an empty mastered list`() {
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt)))
        assertTrue(""""mastered":[]""" in text, text)
    }

    @Test
    fun `an empty snapshot writes an empty list of enrollments`() {
        assertEquals("""{"enrollments":[],"reminderSettings":null}""", encodeSyncRequest(ProgressSnapshot(emptyList())))
    }

    @Test
    fun `every field of an enrollment and of its modules is written`() {
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, MasteredModule("bfs", masteredAt))))
        val written = enrollmentsOf(text).single()
        assertEquals(setOf("courseId", "enrolledAt", "mastered", "pause", "reminder"), written.keys)
        assertEquals("c1", written.getValue("courseId").jsonPrimitive.content)
        assertEquals("2026-11-24T10:00:00Z", written.getValue("enrolledAt").jsonPrimitive.content)
        assertEquals(JsonNull, written.getValue("pause"))
        assertEquals(JsonNull, written.getValue("reminder"))
        val module = written.getValue("mastered").jsonArray.single().jsonObject
        assertEquals(setOf("moduleId", "masteredAt"), module.keys)
        assertEquals("bfs", module.getValue("moduleId").jsonPrimitive.content)
        assertEquals("2026-11-24T10:20:00Z", module.getValue("masteredAt").jsonPrimitive.content)
    }

    @Test
    fun `pause and reminder are written as explicit null when absent`() {
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt)))
        assertTrue(""""pause":null""" in text, text)
        assertTrue(""""reminder":null""" in text, text)
    }

    @Test
    fun `an enrollment with a pause writes paused and updatedAt`() {
        val paused = enrollment("c1", enrolledAt, pause = EnrollmentPause(true, pauseUpdatedAt))
        val resumed = enrollment("c2", enrolledAt, pause = EnrollmentPause(false, pauseUpdatedAt))
        val written = enrollmentsOf(encodeSyncRequest(snapshot(paused, resumed)))

        val firstPause = written[0].getValue("pause").jsonObject
        assertEquals(setOf("paused", "updatedAt"), firstPause.keys)
        assertEquals(true, firstPause.getValue("paused").jsonPrimitive.boolean)
        assertEquals("2026-11-24T11:00:00Z", firstPause.getValue("updatedAt").jsonPrimitive.content)

        val secondPause = written[1].getValue("pause").jsonObject
        assertEquals(false, secondPause.getValue("paused").jsonPrimitive.boolean)
    }

    @Test
    fun `a reminder without FSRS writes explicit null for optional fields`() {
        val reminder = CourseReminder(
            courseId = "c1",
            enabled = true,
            state = ReminderState(nextDueAt = nextDueAt, lastReviewedAt = null, memory = MemoryState()),
            updatedAt = reminderUpdatedAt,
        )
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, reminder = reminder)))

        assertTrue(""""lastReviewedAt":null""" in text, text)
        assertTrue(""""fsrsStability":null""" in text, text)
        assertTrue(""""fsrsDifficulty":null""" in text, text)
        val written = enrollmentsOf(text).single().getValue("reminder").jsonObject
        assertEquals(
            setOf(
                "enabled", "nextDueAt", "lastReviewedAt", "repetitions", "lapses",
                "intervalDays", "easeFactor", "leitnerBox", "fsrsStability", "fsrsDifficulty", "updatedAt",
            ),
            written.keys,
        )
        assertEquals(true, written.getValue("enabled").jsonPrimitive.boolean)
        assertEquals("2026-11-26T19:00:00Z", written.getValue("nextDueAt").jsonPrimitive.content)
        assertEquals(JsonNull, written.getValue("lastReviewedAt"))
        assertEquals(0, written.getValue("repetitions").jsonPrimitive.int)
        assertEquals(0, written.getValue("lapses").jsonPrimitive.int)
        assertEquals(1, written.getValue("intervalDays").jsonPrimitive.int)
        assertEquals(2.5, written.getValue("easeFactor").jsonPrimitive.double)
        assertEquals(0, written.getValue("leitnerBox").jsonPrimitive.int)
        assertEquals(JsonNull, written.getValue("fsrsStability"))
        assertEquals(JsonNull, written.getValue("fsrsDifficulty"))
        assertEquals("2026-11-24T12:00:00Z", written.getValue("updatedAt").jsonPrimitive.content)
    }

    @Test
    fun `a reminder with FSRS and lastReviewedAt writes every field`() {
        val reminder = CourseReminder(
            courseId = "c1",
            enabled = false,
            state = ReminderState(
                nextDueAt = nextDueAt,
                lastReviewedAt = lastReviewedAt,
                memory = MemoryState(
                    repetitions = 3,
                    lapses = 1,
                    intervalDays = 6,
                    easeFactor = 2.6,
                    leitnerBox = 2,
                    fsrs = FsrsMemory(stability = 4.5, difficulty = 5.2),
                ),
            ),
            updatedAt = reminderUpdatedAt,
        )
        val written = enrollmentsOf(encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, reminder = reminder))))
            .single().getValue("reminder").jsonObject

        assertEquals(false, written.getValue("enabled").jsonPrimitive.boolean)
        assertEquals("2026-11-24T11:30:00Z", written.getValue("lastReviewedAt").jsonPrimitive.content)
        assertEquals(3, written.getValue("repetitions").jsonPrimitive.int)
        assertEquals(1, written.getValue("lapses").jsonPrimitive.int)
        assertEquals(6, written.getValue("intervalDays").jsonPrimitive.int)
        assertEquals(2.6, written.getValue("easeFactor").jsonPrimitive.double)
        assertEquals(2, written.getValue("leitnerBox").jsonPrimitive.int)
        assertEquals(4.5, written.getValue("fsrsStability").jsonPrimitive.double)
        assertEquals(5.2, written.getValue("fsrsDifficulty").jsonPrimitive.double)
    }

    @Test
    fun `reminder integers are written without decimals`() {
        val reminder = CourseReminder(
            courseId = "c1",
            enabled = true,
            state = ReminderState(
                nextDueAt = nextDueAt,
                memory = MemoryState(repetitions = 3, lapses = 1, intervalDays = 6, leitnerBox = 2),
            ),
            updatedAt = reminderUpdatedAt,
        )
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, reminder = reminder)))

        assertTrue(""""repetitions":3,""" in text || """"repetitions":3}""" in text, text)
        assertTrue(""""lapses":1,""" in text || """"lapses":1}""" in text, text)
        assertTrue(""""intervalDays":6,""" in text || """"intervalDays":6}""" in text, text)
        assertTrue(""""leitnerBox":2,""" in text || """"leitnerBox":2}""" in text, text)
    }

    @Test
    fun `a future nextDueAt is written untouched`() {
        val farFuture = Instant.parse("2099-12-31T23:59:59Z")
        val reminder = CourseReminder("c1", true, ReminderState(nextDueAt = farFuture), reminderUpdatedAt)
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, reminder = reminder)))

        assertTrue(""""nextDueAt":"2099-12-31T23:59:59Z"""" in text, text)
    }

    @Test
    fun `every module is written inside its own enrollment`() {
        val text = encodeSyncRequest(
            snapshot(
                enrollment("c1", enrolledAt, MasteredModule("a", masteredAt), MasteredModule("b", masteredAt)),
                enrollment("c2", enrolledAt, MasteredModule("z", masteredAt)),
            ),
        )
        val modulesByCourse = enrollmentsOf(text).associate { written ->
            written.getValue("courseId").jsonPrimitive.content to
                written.getValue("mastered").jsonArray.map { it.jsonObject.getValue("moduleId").jsonPrimitive.content }.toSet()
        }
        assertEquals(mapOf("c1" to setOf("a", "b"), "c2" to setOf("z")), modulesByCourse)
    }

    @Test
    fun `dates are written in UTC with a Z`() {
        val moment = Instant.fromEpochSeconds(1_700_000_000)
        val text = encodeSyncRequest(snapshot(enrollment("c1", moment, MasteredModule("m", moment))))
        assertTrue(""""enrolledAt":"2023-11-14T22:13:20Z"""" in text, text)
        assertTrue(""""masteredAt":"2023-11-14T22:13:20Z"""" in text, text)
    }

    @Test
    fun `a date with nanoseconds is written whole and the server rounds it`() {
        val moment = Instant.fromEpochSeconds(1_700_000_000, 123_456_789)
        val text = encodeSyncRequest(snapshot(enrollment("c1", moment)))
        assertTrue(""""enrolledAt":"2023-11-14T22:13:20.123456789Z"""" in text, text)
    }

    @Test
    fun `a module id with quotes and accents survives the round trip`() {
        val tricky = "ñandú \"2\" \\ ✓"
        val text = encodeSyncRequest(snapshot(enrollment("c1", enrolledAt, MasteredModule(tricky, masteredAt))))
        val module = enrollmentsOf(text).single().getValue("mastered").jsonArray.single().jsonObject
        assertEquals(tricky, module.getValue("moduleId").jsonPrimitive.content)
    }

    // ── Ayudas ──

    private fun enrollment(
        courseId: String,
        at: Instant,
        vararg modules: MasteredModule,
        pause: EnrollmentPause? = null,
        reminder: CourseReminder? = null,
    ) = EnrollmentSnapshot(Enrollment(courseId, at), modules.toList(), pause, reminder)

    private fun snapshot(vararg enrollments: EnrollmentSnapshot) = ProgressSnapshot(enrollments.toList())

    // Se lee el texto como JSON para no depender del orden de las claves ni de los espacios.
    private fun enrollmentsOf(text: String): List<JsonObject> =
        (Json.parseToJsonElement(text).jsonObject.getValue("enrollments") as JsonArray).map { it.jsonObject }
}
