package es.ulpgc.pamn.dominio.course.reminder

// Lo que el algoritmo recuerda de un curso. Inmutable y sin fechas: cuándo toca el siguiente
// repaso lo calcula otra pieza a partir de `intervalDays`. Tiene los campos de SM-2 (`easeFactor`),
// de Leitner (`leitnerBox`) y de FSRS (`fsrs`, null mientras FSRS no haya visto ninguna práctica);
// cada algoritmo cambia solo los suyos, para poder pasar de uno a otro sin perder el historial.
data class MemoryState(
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val intervalDays: Int = 1,
    val easeFactor: Double = INITIAL_EASE_FACTOR,
    val leitnerBox: Int = 0,
    val fsrs: FsrsMemory? = null,
) {
    // Cualquier práctica suma una repetición (aprobado) o un fallo (suspenso).
    val neverPracticed: Boolean
        get() = repetitions == 0 && lapses == 0

    init {
        require(repetitions >= 0) { "Las repeticiones no pueden ser negativas." }
        require(lapses >= 0) { "Los olvidos no pueden ser negativos." }
        require(intervalDays in 1..MAX_INTERVAL_DAYS) { "El intervalo debe estar entre 1 y $MAX_INTERVAL_DAYS días." }
        require(easeFactor.isFinite() && easeFactor >= MIN_EASE_FACTOR) {
            "El factor de facilidad debe ser finito y no bajar de $MIN_EASE_FACTOR."
        }
        require(leitnerBox in 0..MAX_LEITNER_BOX) { "La caja de Leitner debe estar entre 0 y $MAX_LEITNER_BOX." }
    }

    // Transiciones compartidas por todos los algoritmos. Acotan el intervalo para que cualquier
    // cálculo (por grande que sea) deje un estado válido.

    // Se recordó: una repetición más y el intervalo nuevo.
    fun remembered(newIntervalDays: Int): MemoryState =
        copy(repetitions = repetitions + 1, intervalDays = newIntervalDays.coerceIn(1, MAX_INTERVAL_DAYS))

    // Se olvidó: las repeticiones vuelven a 0 y se anota el fallo.
    fun forgotten(newIntervalDays: Int): MemoryState =
        copy(repetitions = 0, lapses = lapses + 1, intervalDays = newIntervalDays.coerceIn(1, MAX_INTERVAL_DAYS))

    companion object {
        const val INITIAL_EASE_FACTOR = 2.5
        const val MIN_EASE_FACTOR = 1.3
        const val MAX_LEITNER_BOX = 4

        // Cien años: tope técnico para que el intervalo no desborde Int al multiplicarlo.
        const val MAX_INTERVAL_DAYS = 36_500
    }
}
