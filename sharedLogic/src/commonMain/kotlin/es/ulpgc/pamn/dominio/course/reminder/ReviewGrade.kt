package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.mastery.MasteryResult
import es.ulpgc.pamn.dominio.course.mastery.masteryFor
import es.ulpgc.pamn.dominio.course.study.ModuleStudy
import es.ulpgc.pamn.dominio.course.study.StudyStage

// Qué tal ha ido una práctica, en la escala que entienden los algoritmos de repetición espaciada.
enum class ReviewGrade { AGAIN, HARD, GOOD, EASY }

// Traduce el final de una prueba a una nota. El orden de las reglas importa:
// suspender manda; si hacía falta acertarlo todo no se puede distinguir «justo» de «perfecto»
// (1/1, 3/3), así que es GOOD; si no, acertar todo es EASY y quedarse en el mínimo es HARD.
fun StudyStage.Finished.reviewGrade(minCorrect: Int): ReviewGrade = when {
    result is MasteryResult.Failed -> ReviewGrade.AGAIN
    minCorrect >= total -> ReviewGrade.GOOD
    correctCount == total -> ReviewGrade.EASY
    correctCount == minCorrect -> ReviewGrade.HARD
    else -> ReviewGrade.GOOD
}

// La nota de un estudio terminado; null si aún no ha acabado (no hay nada que puntuar).
// Si el mínimo del módulo supera el total de preguntas (reserva pequeña), `Finished.reviewGrade` ya lo trata como GOOD.
// Un módulo sin prueba que acaba en Done cuenta como GOOD.
fun ModuleStudy.reviewGrade(): ReviewGrade? = when (stage) {
    is StudyStage.Finished -> stage.reviewGrade(course.masteryFor(module).minCorrect)
    is StudyStage.Done -> ReviewGrade.GOOD
    else -> null
}
