package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.Mastery
import es.ulpgc.pamn.dominio.course.Module
import es.ulpgc.pamn.dominio.course.Step
import es.ulpgc.pamn.dominio.course.exercise.SingleChoice
import es.ulpgc.pamn.dominio.course.mastery.MasteryResult
import es.ulpgc.pamn.dominio.course.study.ModuleStudy
import es.ulpgc.pamn.dominio.course.study.StudyStage
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReviewGradeTest {

    private val passed = MasteryResult.Passed
    private val failed = MasteryResult.Failed(missing = 1)

    // ── Sobre StudyStage.Finished ──

    @Test
    fun `a failed test is again`() {
        assertEquals(ReviewGrade.AGAIN, StudyStage.Finished(1, 4, failed).reviewGrade(minCorrect = 3))
    }

    @Test
    fun `a failed test is again even when everything was required`() {
        assertEquals(ReviewGrade.AGAIN, StudyStage.Finished(0, 1, failed).reviewGrade(minCorrect = 1))
    }

    @Test
    fun `passing by the minimum is hard`() {
        assertEquals(ReviewGrade.HARD, StudyStage.Finished(2, 4, passed).reviewGrade(minCorrect = 2))
    }

    @Test
    fun `passing between the minimum and all right is good`() {
        assertEquals(ReviewGrade.GOOD, StudyStage.Finished(3, 4, passed).reviewGrade(minCorrect = 2))
    }

    @Test
    fun `everything right with room to fail is easy`() {
        assertEquals(ReviewGrade.EASY, StudyStage.Finished(4, 4, passed).reviewGrade(minCorrect = 2))
    }

    @Test
    fun `one out of one is good when it was all that was needed`() {
        assertEquals(ReviewGrade.GOOD, StudyStage.Finished(1, 1, passed).reviewGrade(minCorrect = 1))
    }

    @Test
    fun `three out of three is good when it was all that was needed`() {
        assertEquals(ReviewGrade.GOOD, StudyStage.Finished(3, 3, passed).reviewGrade(minCorrect = 3))
    }

    // ── Sobre ModuleStudy ──

    private fun question(id: String) = SingleChoice(id, "¿$id?", listOf("Bien", "Mal"), correct = 0)

    private val ownMastery = Module("own", "Propia", review = (1..3).map { question("o$it") }, mastery = Mastery(3, 2))
    private val inherited = Module("inherited", "Heredada", review = (1..3).map { question("i$it") })
    private val tinyReview = Module("tiny", "Pequeña", review = listOf(question("t1"), question("t2")), mastery = Mastery(4, 4))
    private val empty = Module("empty", "Sin nada")
    private val withLesson = Module("lesson", "Con lección", steps = listOf(Step.Lesson("l1", "Un **grafo**")), review = listOf(question("l")))

    // La prueba por defecto del curso (3 de 3) no coincide con la propia del módulo (2 de 3).
    private val strictCourse = Course("c", "Estricto", listOf(ownMastery, inherited, tinyReview, empty, withLesson), defaultMastery = Mastery(3, 3))
    private val laxCourse = Course("c", "Flexible", listOf(inherited), defaultMastery = Mastery(3, 2))

    private fun finished(course: Course, moduleId: String, correct: Int, total: Int, result: MasteryResult) =
        ModuleStudy(course, course.module(moduleId)!!, StudyStage.Finished(correct, total, result))

    @Test
    fun `a finished study grades with the minimum of its own module`() {
        assertEquals(ReviewGrade.HARD, finished(strictCourse, "own", 2, 3, passed).reviewGrade())
    }

    @Test
    fun `a module without its own test grades with the minimum of the course`() {
        assertEquals(ReviewGrade.HARD, finished(laxCourse, "inherited", 2, 3, passed).reviewGrade())
        assertEquals(ReviewGrade.GOOD, finished(strictCourse, "inherited", 3, 3, passed).reviewGrade())
    }

    @Test
    fun `a finished failed study is again`() {
        assertEquals(ReviewGrade.AGAIN, finished(strictCourse, "own", 1, 3, failed).reviewGrade())
    }

    @Test
    fun `a review pool smaller than the minimum is good`() {
        assertEquals(ReviewGrade.GOOD, finished(strictCourse, "tiny", 2, 2, passed).reviewGrade())
    }

    @Test
    fun `a module that just ends is good`() {
        val study = ModuleStudy(strictCourse, empty, StudyStage.Done)
        assertEquals(ReviewGrade.GOOD, study.reviewGrade())
    }

    @Test
    fun `learning the steps has no grade`() {
        val learning = ModuleStudy.start(strictCourse, "lesson", Random(1))!!
        assertEquals(StudyStage.Learning::class, learning.stage::class)
        assertNull(learning.reviewGrade())
    }

    @Test
    fun `being at the test intro or in the test has no grade`() {
        val random = Random(1)
        val intro = ModuleStudy.start(strictCourse, "own", random)!!
        assertEquals(StudyStage.TestIntro::class, intro.stage::class)
        assertNull(intro.reviewGrade())
        val testing = intro.startTest(random)
        assertEquals(StudyStage.Testing::class, testing.stage::class)
        assertNull(testing.reviewGrade())
    }
}
