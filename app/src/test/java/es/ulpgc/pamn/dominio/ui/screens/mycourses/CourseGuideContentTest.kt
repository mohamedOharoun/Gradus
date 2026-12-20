package es.ulpgc.pamn.dominio.ui.screens.mycourses

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

// Tests JVM de las factory functions puras de la guía para crear cursos con IA.
class CourseGuideContentTest {

    @Test
    fun steps_return_four_unique_items_in_expected_order() {
        val steps = courseGuideSteps()

        assertEquals(4, steps.size)
        assertEquals(steps.size, steps.distinct().size)
        assertEquals(
            listOf(
                UiText.of(R.string.course_guide_step_1),
                UiText.of(R.string.course_guide_step_2),
                UiText.of(R.string.course_guide_step_3),
                UiText.of(R.string.course_guide_step_4),
            ),
            steps,
        )
    }

    @Test
    fun rules_return_seven_unique_items_in_expected_order() {
        val rules = courseGuideRules()

        assertEquals(7, rules.size)
        assertEquals(rules.size, rules.distinct().size)
        assertEquals(
            listOf(
                UiText.of(R.string.course_guide_rule_1),
                UiText.of(R.string.course_guide_rule_2),
                UiText.of(R.string.course_guide_rule_3),
                UiText.of(R.string.course_guide_rule_4),
                UiText.of(R.string.course_guide_rule_5),
                UiText.of(R.string.course_guide_rule_6),
                UiText.of(R.string.course_guide_rule_7),
            ),
            rules,
        )
    }
}
