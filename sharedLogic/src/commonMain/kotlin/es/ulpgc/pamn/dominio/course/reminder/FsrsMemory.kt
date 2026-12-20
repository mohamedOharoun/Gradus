package es.ulpgc.pamn.dominio.course.reminder

// Lo que FSRS recuerda además del intervalo. Estabilidad y dificultad van juntas para que no pueda
// existir una sin la otra. Los rangos también rechazan NaN, que nunca está dentro de un rango.
data class FsrsMemory(val stability: Double, val difficulty: Double) {
    init {
        require(stability in MIN_STABILITY..MAX_STABILITY) {
            "La estabilidad debe estar entre $MIN_STABILITY y $MAX_STABILITY días."
        }
        require(difficulty in MIN_DIFFICULTY..MAX_DIFFICULTY) {
            "La dificultad debe estar entre $MIN_DIFFICULTY y $MAX_DIFFICULTY."
        }
    }

    companion object {
        const val MIN_STABILITY = 0.01

        // Más estabilidad no cambiaría nada: el intervalo ya no puede crecer.
        const val MAX_STABILITY = MemoryState.MAX_INTERVAL_DAYS.toDouble()
        const val MIN_DIFFICULTY = 1.0
        const val MAX_DIFFICULTY = 10.0

        // Factory method: estabilidad y dificultad van siempre juntas (ambas nulas o ambas presentes).
        fun ofNullable(stability: Double?, difficulty: Double?): FsrsMemory? = when {
            stability == null && difficulty == null -> null
            stability != null && difficulty != null -> FsrsMemory(stability, difficulty)
            else -> throw IllegalArgumentException("La estabilidad y la dificultad de FSRS deben venir juntas.")
        }
    }
}
