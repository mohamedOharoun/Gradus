package es.ulpgc.pamn.dominio.course.opinion

import kotlin.math.floor

// La media de un curso tal como se ve: en décimas enteras (de 0 a 50), p. ej. 43 es «4,3».
//
// `sharedLogic` no formatea: la app escribe «4,3» o «4.3» según el idioma con `tenths / 10.0`.
// Valor inmutable y con factoría (`of`), igual que `StarRating`; no es `data class` para que
// `copy` no se salte los límites.
class VisibleAverage private constructor(val tenths: Int) {

    // Las estrellas se calculan desde la media visible, al 0,5 más cercano, para que el número y
    // las estrellas cuadren (4,2 → 4; 4,3 → 4,5; 4,7 → 4,5; 4,8 → 5). Con décimas no hay empates.
    // Es una propiedad derivada: no se guarda aparte.
    val halves: Int get() = (tenths + 2) / 5

    val starFill: List<StarFill> get() = StarFill.row(halves)

    override fun equals(other: Any?): Boolean = other is VisibleAverage && other.tenths == tenths

    override fun hashCode(): Int = tenths

    override fun toString(): String = "VisibleAverage(tenths=$tenths)"

    companion object {
        private const val MAX_TENTHS = 50

        // Tolerancia contra la precisión de Double: 4,35 se guarda como 4,3499… y debe dar 44.
        private const val TIE_TOLERANCE = 1e-9

        // null si no hay media (nadie ha valorado) o no es un número (NaN, infinitos).
        // Cualquier otro valor se limita a 0..5 estrellas. Redondeo «mitad hacia arriba».
        fun of(average: Double?): VisibleAverage? {
            if (average == null || !average.isFinite()) return null
            val tenths = floor(average * 10 + 0.5 + TIE_TOLERANCE).toInt()
            return VisibleAverage(tenths.coerceIn(0, MAX_TENTHS))
        }
    }
}
