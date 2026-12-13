package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.course.CourseRating

// Resumen de las valoraciones de un curso: la media (null si nadie ha valorado), cuántas valoraciones
// hay y cuántas de cada nota entera. `distribution` siempre tiene las claves 1 a 5, así el histograma
// no necesita casos especiales: una barra sin votos vale 0.
//
// Valor inmutable. El `init` protege la forma; `of` es la factoría tolerante con lo que llega del
// servidor (rellena las claves que faltan y descarta las que no son de 1 a 5).
//
// Los negativos lanzan `IllegalArgumentException` a propósito: no pueden salir de un servidor correcto
// y el conversor del paso 3 lo traducirá a «respuesta ilegible».
data class RatingSummary(
    val average: Double?,
    val count: Int,
    val distribution: Map<Int, Int>,
) {
    init {
        require(count >= 0) { "count no puede ser negativo: $count" }
        require(distribution.keys == STARS) { "distribution debe tener las claves 1 a 5: ${distribution.keys}" }
        require(distribution.values.all { it >= 0 }) { "distribution no puede tener negativos: $distribution" }
    }

    // Lo que necesita la tarjeta de Buscar: la media y el número, sin la distribución.
    fun toCourseRating(): CourseRating = CourseRating(average, count)

    companion object {
        private val STARS = (1..5).toSet()

        // Lector tolerante: las claves ausentes valen 0 y las que no están entre 1 y 5 se ignoran.
        fun of(average: Double?, count: Int, distribution: Map<Int, Int>): RatingSummary =
            RatingSummary(
                average = average,
                count = count,
                distribution = STARS.sorted().associateWith { distribution[it] ?: 0 },
            )

        // Un curso sin valoraciones.
        val EMPTY: RatingSummary = of(average = null, count = 0, distribution = emptyMap())
    }
}
