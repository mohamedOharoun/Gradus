package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.StarFill

// Los votos de cada nota, de la barra de 5 estrellas a la de 1 (el orden del histograma). `RatingSummary`
// garantiza las claves 1 a 5, como en `RatingBars.fractions`.
internal fun RatingSummary.votesFiveToOne(): List<Int> = (StarFill.STARS downTo 1).map { distribution.getValue(it) }
