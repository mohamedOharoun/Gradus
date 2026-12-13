package es.ulpgc.pamn.dominio.course.opinion

// Una página de la lista de opiniones. `page` empieza en 0; `total` es el número de opiniones con
// texto de todo el curso (no solo las de esta página).
//
// Valor inmutable. Un `page`, `size` o `total` fuera de rango lanza `IllegalArgumentException`: no
// puede venir de un servidor correcto y el conversor del paso 3 lo tratará como respuesta ilegible.
data class OpinionPage(
    val items: List<CourseOpinion>,
    val page: Int,
    val size: Int,
    val total: Int,
) {
    init {
        require(page >= 0) { "page no puede ser negativa: $page" }
        require(size in 1..MAX_SIZE) { "size debe estar entre 1 y $MAX_SIZE: $size" }
        require(total >= 0) { "total no puede ser negativo: $total" }
    }

    // Quedan opiniones después de esta página. Se calcula con Long para que no desborde.
    val hasMore: Boolean get() = (page.toLong() + 1) * size < total

    companion object {
        const val DEFAULT_SIZE = 20
        const val MAX_SIZE = 100
    }
}
