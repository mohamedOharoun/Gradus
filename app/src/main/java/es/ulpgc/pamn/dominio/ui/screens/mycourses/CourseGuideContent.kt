package es.ulpgc.pamn.dominio.ui.screens.mycourses

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.text.UiText

// Factory functions puras para el contenido estático de la guía de creación de cursos con IA.
// Devuelven `UiText` (y no `String` ya traducido) para mantener la lógica independiente de Android
// y poder probar el orden y la cantidad de elementos en JVM.
fun courseGuideSteps(): List<UiText> = listOf(
    UiText.of(R.string.course_guide_step_1),
    UiText.of(R.string.course_guide_step_2),
    UiText.of(R.string.course_guide_step_3),
    UiText.of(R.string.course_guide_step_4),
)

fun courseGuideRules(): List<UiText> = listOf(
    UiText.of(R.string.course_guide_rule_1),
    UiText.of(R.string.course_guide_rule_2),
    UiText.of(R.string.course_guide_rule_3),
    UiText.of(R.string.course_guide_rule_4),
    UiText.of(R.string.course_guide_rule_5),
    UiText.of(R.string.course_guide_rule_6),
    UiText.of(R.string.course_guide_rule_7),
)
