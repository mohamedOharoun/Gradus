package es.ulpgc.pamn.dominio.course.progress.http

import es.ulpgc.pamn.dominio.course.progress.Enrollment
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.MasteredModule
import es.ulpgc.pamn.dominio.course.progress.SkippedProgress
import es.ulpgc.pamn.dominio.course.progress.SyncResponse
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.FsrsMemory
import es.ulpgc.pamn.dominio.course.reminder.MemoryState
import es.ulpgc.pamn.dominio.course.reminder.ReminderState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

// Del cuerpo 200 de POST /api/progress/sync al modelo de la app. Estricto con lo obligatorio,
// tolerante con lo desconocido; un cuerpo que no se puede leer da null, nunca una excepción.
class SyncResponseDecodingTest {

    // ── Lo que llega bien ──

    @Test
    fun `the remote progress keeps its enrollments and their modules`() {
        val response = decode(
            """{"enrollments": [{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z",
                 "mastered": [{"moduleId": "bfs", "masteredAt": "2026-11-24T10:20:00Z"}],
                 "pause": null, "reminder": null}],
                "reminderSettings": null,
                "skipped": []}""",
        )
        assertEquals(
            listOf(
                EnrollmentSnapshot(
                    Enrollment("c1", Instant.parse("2026-11-24T10:00:00Z")),
                    listOf(MasteredModule("bfs", Instant.parse("2026-11-24T10:20:00Z"))),
                    null,
                    null,
                ),
            ),
            response.remote.enrollments,
        )
    }

    @Test
    fun `an enrollment with a pause is read`() {
        val response = decode(
            enrollmentsBody(
                enrollmentJson(courseId = "c1", pause = """{"paused": true, "updatedAt": "2026-11-24T11:00:00Z"}"""),
                enrollmentJson(courseId = "c2", pause = """{"paused": false, "updatedAt": "2026-11-24T11:05:00.123456Z"}"""),
            ),
        )
        assertEquals(
            EnrollmentPause(true, Instant.parse("2026-11-24T11:00:00Z")),
            response.remote.enrollments[0].pause,
        )
        assertEquals(
            EnrollmentPause(false, Instant.parse("2026-11-24T11:05:00.123456Z")),
            response.remote.enrollments[1].pause,
        )
    }

    @Test
    fun `an enrollment with a reminder without FSRS and without lastReviewedAt is read`() {
        val response = decode(enrollmentsBody(enrollmentJson(reminder = reminderJson())))
        val expected = CourseReminder(
            courseId = "c1",
            enabled = true,
            state = ReminderState(
                nextDueAt = Instant.parse("2026-11-26T19:00:00Z"),
                lastReviewedAt = null,
                memory = MemoryState(),
            ),
            updatedAt = Instant.parse("2026-11-24T12:00:00Z"),
        )
        assertEquals(expected, response.remote.enrollments.single().reminder)
    }

    @Test
    fun `an enrollment with a reminder with FSRS and lastReviewedAt is read`() {
        val reminder = reminderJson(
            enabled = "false",
            lastReviewedAt = "\"2026-11-24T11:30:00Z\"",
            repetitions = "3",
            lapses = "1",
            intervalDays = "6",
            easeFactor = "2.6",
            leitnerBox = "2",
            fsrsStability = "4.5",
            fsrsDifficulty = "5.2",
        )
        val response = decode(enrollmentsBody(enrollmentJson(reminder = reminder)))
        val expected = CourseReminder(
            courseId = "c1",
            enabled = false,
            state = ReminderState(
                nextDueAt = Instant.parse("2026-11-26T19:00:00Z"),
                lastReviewedAt = Instant.parse("2026-11-24T11:30:00Z"),
                memory = MemoryState(
                    repetitions = 3,
                    lapses = 1,
                    intervalDays = 6,
                    easeFactor = 2.6,
                    leitnerBox = 2,
                    fsrs = FsrsMemory(stability = 4.5, difficulty = 5.2),
                ),
            ),
            updatedAt = Instant.parse("2026-11-24T12:00:00Z"),
        )
        assertEquals(expected, response.remote.enrollments.single().reminder)
    }

    @Test
    fun `a future nextDueAt is read untouched`() {
        val farFuture = "2099-12-31T23:59:59Z"
        val response = decode(enrollmentsBody(enrollmentJson(reminder = reminderJson(nextDueAt = "\"$farFuture\""))))
        assertEquals(Instant.parse(farFuture), response.remote.enrollments.single().reminder?.state?.nextDueAt)
    }

    @Test
    fun `a response with nothing in it is readable`() {
        val response = decode("""{"enrollments": [], "reminderSettings": null, "skipped": []}""")
        assertEquals(emptyList(), response.remote.enrollments)
        assertEquals(emptyList(), response.skipped)
    }

    @Test
    fun `dates without decimals are read`() = assertDateRead("2026-11-24T10:00:00Z", 0)

    @Test
    fun `dates with three decimals are read`() = assertDateRead("2026-11-24T10:00:00.500Z", 500_000_000)

    @Test
    fun `dates with six decimals are read`() = assertDateRead("2026-11-24T10:00:00.123457Z", 123_457_000)

    @Test
    fun `a course id is kept exactly as it arrives`() {
        val response = decode(enrollmentsBody(enrollmentJson(courseId = "0B8F-ABC")))
        assertEquals("0B8F-ABC", response.remote.enrollments.single().enrollment.courseId)
    }

    // ── Lo omitido (skipped) ──

    @Test
    fun `a skipped entry without module id is the whole enrollment`() {
        val response = decode(skippedBody("""{"courseId": "9a1c", "code": "COURSE_NOT_FOUND"}"""))
        assertEquals(listOf<SkippedProgress>(SkippedProgress.WholeEnrollment("9a1c", "COURSE_NOT_FOUND")), response.skipped)
    }

    // Decisión B-9: skipped es solo informativo (B-8), así que un null no debe romper la sincronización.
    @Test
    fun `a null moduleId in skipped is the whole enrollment`() {
        val response = decode(skippedBody("""{"courseId": "9a1c", "moduleId": null, "code": "COURSE_NOT_FOUND"}"""))
        assertEquals(listOf<SkippedProgress>(SkippedProgress.WholeEnrollment("9a1c", "COURSE_NOT_FOUND")), response.skipped)
    }

    @Test
    fun `a skipped entry with module id is only that module`() {
        val response = decode(skippedBody("""{"courseId": "c1", "moduleId": "bfs", "code": "REQUIRED"}"""))
        assertEquals(listOf<SkippedProgress>(SkippedProgress.SingleModule("c1", "bfs", "REQUIRED")), response.skipped)
    }

    @Test
    fun `a blank module id in skipped is kept as it arrives`() {
        val response = decode(skippedBody("""{"courseId": "c1", "moduleId": " ", "code": "REQUIRED"}"""))
        assertEquals(listOf<SkippedProgress>(SkippedProgress.SingleModule("c1", " ", "REQUIRED")), response.skipped)
    }

    @Test
    fun `an empty module id in skipped is kept as it arrives`() {
        val response = decode(skippedBody("""{"courseId": "c1", "moduleId": "", "code": "REQUIRED"}"""))
        assertEquals(listOf<SkippedProgress>(SkippedProgress.SingleModule("c1", "", "REQUIRED")), response.skipped)
    }

    @Test
    fun `a code the app does not know is kept as text`() {
        val response = decode(skippedBody("""{"courseId": "c1", "code": "SOMETHING_NEW"}"""))
        assertEquals("SOMETHING_NEW", response.skipped.single().code)
    }

    @Test
    fun `skipped entries of both kinds are all kept`() {
        val response = decode(
            skippedBody(
                """{"courseId": "a", "code": "REQUIRED", "moduleId": " "},
                   {"courseId": "b", "code": "COURSE_NOT_FOUND"}""",
            ),
        )
        assertEquals(
            setOf<SkippedProgress>(
                SkippedProgress.SingleModule("a", " ", "REQUIRED"),
                SkippedProgress.WholeEnrollment("b", "COURSE_NOT_FOUND"),
            ),
            response.skipped.toSet(),
        )
    }

    // ── Campos desconocidos ──

    @Test
    fun `unknown fields are ignored at every level`() {
        val response = decode(
            """{"extra": 1, "enrollments": [{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z", "x": [],
                 "mastered": [{"moduleId": "m", "masteredAt": "2026-11-24T10:20:00Z", "y": null}],
                 "pause": {"paused": true, "updatedAt": "2026-11-24T11:00:00Z", "p": 1},
                 "reminder": {"enabled": true, "nextDueAt": "2026-11-26T19:00:00Z", "lastReviewedAt": null,
                              "repetitions": 0, "lapses": 0, "intervalDays": 1, "easeFactor": 2.5, "leitnerBox": 0,
                              "fsrsStability": null, "fsrsDifficulty": null, "updatedAt": "2026-11-24T12:00:00Z", "r": true}}],
                "reminderSettings": null,
                "skipped": [{"courseId": "c2", "code": "REQUIRED", "z": {"a": 1}}]}""",
        )
        assertEquals(1, response.remote.enrollments.size)
        assertEquals(1, response.remote.enrollments.single().mastered.size)
        assertNotNull(response.remote.enrollments.single().pause)
        assertNotNull(response.remote.enrollments.single().reminder)
        assertEquals(listOf<SkippedProgress>(SkippedProgress.WholeEnrollment("c2", "REQUIRED")), response.skipped)
    }

    // ── Lo obligatorio que falta o viene mal: no se puede leer ──

    @Test
    fun `a response without enrollments cannot be read`() = assertUnreadable("""{"reminderSettings": null, "skipped": []}""")

    @Test
    fun `a response without skipped cannot be read`() = assertUnreadable("""{"enrollments": [], "reminderSettings": null}""")

    @Test
    fun `an enrollment without courseId cannot be read`() =
        assertUnreadable(enrollmentsBody("""{"enrolledAt": "2026-11-24T10:00:00Z", "mastered": [], "pause": null, "reminder": null}"""))

    @Test
    fun `an enrollment without enrolledAt cannot be read`() =
        assertUnreadable(enrollmentsBody("""{"courseId": "c1", "mastered": [], "pause": null, "reminder": null}"""))

    @Test
    fun `an enrollment without mastered cannot be read`() =
        assertUnreadable(enrollmentsBody("""{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z", "pause": null, "reminder": null}"""))

    @Test
    fun `an enrollment without pause cannot be read`() =
        assertUnreadable(enrollmentsBody("""{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z", "mastered": [], "reminder": null}"""))

    @Test
    fun `an enrollment without reminder cannot be read`() =
        assertUnreadable(enrollmentsBody("""{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z", "mastered": [], "pause": null}"""))

    @Test
    fun `a mastered module without moduleId cannot be read`() =
        assertUnreadable(masteredBody("""{"masteredAt": "2026-11-24T10:20:00Z"}"""))

    @Test
    fun `a mastered module without masteredAt cannot be read`() =
        assertUnreadable(masteredBody("""{"moduleId": "m"}"""))

    @Test
    fun `a pause with missing fields or invalid date cannot be read`() {
        assertUnreadable(enrollmentsBody(enrollmentJson(pause = """{"updatedAt": "2026-11-24T11:00:00Z"}""")))
        assertUnreadable(enrollmentsBody(enrollmentJson(pause = """{"paused": true}""")))
        assertUnreadable(enrollmentsBody(enrollmentJson(pause = """{"paused": null, "updatedAt": "2026-11-24T11:00:00Z"}""")))
        assertUnreadable(enrollmentsBody(enrollmentJson(pause = """{"paused": true, "updatedAt": null}""")))
        for (date in INVALID_DATES) {
            assertUnreadable(enrollmentsBody(enrollmentJson(pause = """{"paused": true, "updatedAt": "$date"}""")), date)
        }
    }

    @Test
    fun `a reminder with any missing field cannot be read`() {
        val fields = listOf(
            "enabled" to "true",
            "nextDueAt" to "\"2026-11-26T19:00:00Z\"",
            "lastReviewedAt" to "null",
            "repetitions" to "0",
            "lapses" to "0",
            "intervalDays" to "1",
            "easeFactor" to "2.5",
            "leitnerBox" to "0",
            "fsrsStability" to "null",
            "fsrsDifficulty" to "null",
            "updatedAt" to "\"2026-11-24T12:00:00Z\"",
        )
        for ((missing, _) in fields) {
            val body = fields.filterNot { it.first == missing }.joinToString(", ", "{", "}") { (k, v) -> "\"$k\": $v" }
            assertUnreadable(enrollmentsBody(enrollmentJson(reminder = body)), "missing $missing")
        }
    }

    @Test
    fun `a reminder with a decimal integer cannot be read`() {
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(repetitions = "1.0"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(lapses = "1.0"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(intervalDays = "1.0"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(leitnerBox = "1.0"))))
    }

    @Test
    fun `a reminder with a partial FSRS memory cannot be read`() {
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(fsrsStability = "4.5", fsrsDifficulty = "null"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(fsrsStability = "null", fsrsDifficulty = "5.2"))))
    }

    @Test
    fun `a reminder breaking domain invariants cannot be read`() {
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(repetitions = "-1"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(lapses = "-1"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(intervalDays = "0"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(intervalDays = "36501"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(easeFactor = "1.29"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(leitnerBox = "-1"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(leitnerBox = "5"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(fsrsStability = "0.009", fsrsDifficulty = "5.0"))))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(fsrsStability = "3.0", fsrsDifficulty = "10.01"))))
    }

    @Test
    fun `a reminder with an invalid date cannot be read`() {
        for (date in INVALID_DATES) {
            assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(nextDueAt = "\"$date\""))), "nextDueAt=$date")
            assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(lastReviewedAt = "\"$date\""))), "lastReviewedAt=$date")
            assertUnreadable(enrollmentsBody(enrollmentJson(reminder = reminderJson(updatedAt = "\"$date\""))), "updatedAt=$date")
        }
    }

    @Test
    fun `a skipped entry without courseId cannot be read`() =
        assertUnreadable(skippedBody("""{"code": "REQUIRED"}"""))

    @Test
    fun `a skipped entry without code cannot be read`() =
        assertUnreadable(skippedBody("""{"courseId": "c1"}"""))

    @Test
    fun `a required field with null cannot be read`() {
        assertUnreadable("""{"enrollments": null, "skipped": []}""")
        assertUnreadable(enrollmentsBody("""{"courseId": null, "enrolledAt": "2026-11-24T10:00:00Z", "mastered": [], "pause": null, "reminder": null}"""))
        assertUnreadable(skippedBody("""{"courseId": "c1", "code": null}"""))
    }

    @Test
    fun `a field with the wrong type cannot be read`() {
        assertUnreadable("""{"enrollments": {}, "skipped": []}""")
        assertUnreadable(enrollmentsBody("""{"courseId": 7, "enrolledAt": "2026-11-24T10:00:00Z", "mastered": [], "pause": null, "reminder": null}"""))
        assertUnreadable(enrollmentsBody("""{"courseId": "c1", "enrolledAt": "2026-11-24T10:00:00Z", "mastered": "no", "pause": null, "reminder": null}"""))
        assertUnreadable(enrollmentsBody(enrollmentJson(pause = "true")))
        assertUnreadable(enrollmentsBody(enrollmentJson(reminder = "[]")))
        assertUnreadable(skippedBody("""{"courseId": "c1", "moduleId": 3, "code": "REQUIRED"}"""))
    }

    @Test
    fun `an invalid date in an enrollment cannot be read`() {
        for (date in INVALID_DATES) {
            assertUnreadable(enrollmentsBody(enrollmentJson(enrolledAt = date)), date)
        }
    }

    @Test
    fun `an invalid date in a mastered module cannot be read`() {
        for (date in INVALID_DATES) {
            assertUnreadable(masteredBody("""{"moduleId": "m", "masteredAt": "$date"}"""), date)
        }
    }

    @Test
    fun `a body that is not JSON cannot be read`() {
        assertUnreadable("""{"enrollments": [""")
        assertUnreadable("")
        assertUnreadable("<html>Error</html>")
        assertUnreadable("Content Too Large")
    }

    // ── Ayudas ──

    private fun decode(body: String): SyncResponse {
        val response = decodeSyncResponse(body)
        assertNotNull(response, body)
        return response
    }

    private fun assertUnreadable(body: String, message: String? = null) =
        assertNull(decodeSyncResponse(body), message ?: body)

    private fun assertDateRead(text: String, nanos: Int) {
        val response = decode(enrollmentsBody(enrollmentJson(enrolledAt = text)))
        val expected = Instant.fromEpochSeconds(Instant.parse("2026-11-24T10:00:00Z").epochSeconds, nanos)
        assertEquals(expected, response.remote.enrollments.single().enrollment.enrolledAt)
    }

    private fun enrollmentsBody(vararg enrollments: String) =
        """{"enrollments": [${enrollments.joinToString(",")}], "reminderSettings": null, "skipped": []}"""

    private fun enrollmentJson(
        courseId: String = "c1",
        enrolledAt: String = "2026-11-24T10:00:00Z",
        mastered: String = "[]",
        pause: String = "null",
        reminder: String = "null",
    ) = """{"courseId": "$courseId", "enrolledAt": "$enrolledAt", "mastered": $mastered, "pause": $pause, "reminder": $reminder}"""

    private fun reminderJson(
        enabled: String = "true",
        nextDueAt: String = "\"2026-11-26T19:00:00Z\"",
        lastReviewedAt: String = "null",
        repetitions: String = "0",
        lapses: String = "0",
        intervalDays: String = "1",
        easeFactor: String = "2.5",
        leitnerBox: String = "0",
        fsrsStability: String = "null",
        fsrsDifficulty: String = "null",
        updatedAt: String = "\"2026-11-24T12:00:00Z\"",
    ) = """{"enabled": $enabled, "nextDueAt": $nextDueAt, "lastReviewedAt": $lastReviewedAt,
            "repetitions": $repetitions, "lapses": $lapses, "intervalDays": $intervalDays,
            "easeFactor": $easeFactor, "leitnerBox": $leitnerBox,
            "fsrsStability": $fsrsStability, "fsrsDifficulty": $fsrsDifficulty, "updatedAt": $updatedAt}"""

    private fun masteredBody(module: String) = enrollmentsBody(enrollmentJson(mastered = "[$module]"))

    private fun skippedBody(vararg entries: String) =
        """{"enrollments": [], "reminderSettings": null, "skipped": [${entries.joinToString(",")}]}"""

    private companion object {
        val INVALID_DATES = listOf("ayer", "", "2026-13-01T10:00:00Z", "2026-11-24", "2026-11-24 10:00:00Z", "2026-11-24T10:00:00")
    }
}
