package es.ulpgc.pamn.dominio.course.opinion

// Nota de un curso: de 0,5 a 5 estrellas en pasos de 0,5 (la escala del contrato del servidor).
//
// Es un valor inmutable y la única forma de obtenerlo es una factoría (`of`, `fromWhole`), así que
// una `StarRating` en mano siempre es válida. Se guarda en medias estrellas (`halves`, de 1 a 10)
// para comparar y pintar con enteros y no con `Double`.
// No es una `data class` a propósito: su `copy` se saltaría la validación del constructor privado.
class StarRating private constructor(val halves: Int) {

    // La nota tal como viaja por la API: 0,5, 1,0, … 5,0.
    val value: Double get() = halves / 2.0

    override fun equals(other: Any?): Boolean = other is StarRating && other.halves == halves

    override fun hashCode(): Int = halves

    override fun toString(): String = "StarRating($value)"

    companion object {
        const val MIN_HALVES = 1
        const val MAX_HALVES = 10

        // Devuelve null si no es un múltiplo de 0,5 entre 0,5 y 5 (NaN e infinitos incluidos).
        fun of(value: Double): StarRating? {
            if (!value.isFinite()) return null
            val halves = value * 2
            val whole = halves.toInt()
            return if (halves == whole.toDouble() && whole in MIN_HALVES..MAX_HALVES) StarRating(whole) else null
        }

        // La nota de la hoja «Valora el curso» (D2): estrellas enteras de 1 a 5.
        fun fromWhole(stars: Int): StarRating? =
            if (stars in 1..5) StarRating(stars * 2) else null
    }
}
