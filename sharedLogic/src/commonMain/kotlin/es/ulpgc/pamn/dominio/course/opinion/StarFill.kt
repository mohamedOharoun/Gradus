package es.ulpgc.pamn.dominio.course.opinion

// Cómo se pinta cada una de las 5 estrellas: llena, media o vacía.
enum class StarFill {
    FULL,
    HALF,
    EMPTY;

    companion object {
        // Número de estrellas que se pintan (y de barras del histograma).
        const val STARS = 5

        // Las 5 estrellas para `halves` medias estrellas. Se limita a 0..10: fuera de ese rango se
        // pinta todo vacío o todo lleno en vez de fallar.
        fun row(halves: Int): List<StarFill> {
            val clamped = halves.coerceIn(0, STARS * 2)
            return List(STARS) { index ->
                when {
                    clamped >= (index + 1) * 2 -> FULL
                    clamped == index * 2 + 1 -> HALF
                    else -> EMPTY
                }
            }
        }

        fun row(rating: StarRating): List<StarFill> = row(rating.halves)
    }
}
