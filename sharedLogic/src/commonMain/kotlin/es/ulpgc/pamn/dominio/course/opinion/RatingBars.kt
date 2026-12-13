package es.ulpgc.pamn.dominio.course.opinion

// Fracción de cada barra del histograma, de la de 5 estrellas a la de 1.
object RatingBars {

    // Cada fracción es votos de la barra / suma de las cinco barras. Se usa la suma y no `count`
    // porque `count` puede ir un instante desfasado respecto a la distribución. Suma 0 → todo 0.
    // El resultado siempre está entre 0 y 1.
    fun fractions(summary: RatingSummary): List<Float> {
        val votes = (StarFill.STARS downTo 1).map { summary.distribution.getValue(it) }
        val total = votes.sum()
        if (total == 0) return votes.map { 0f }
        return votes.map { it.toFloat() / total }
    }
}
