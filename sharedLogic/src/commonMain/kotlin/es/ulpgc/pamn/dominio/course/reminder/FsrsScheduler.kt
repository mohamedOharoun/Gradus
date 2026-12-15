package es.ulpgc.pamn.dominio.course.reminder

import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// Estrategia FSRS-4.5 (patrón Strategy). Modelo DSR: dificultad, estabilidad (días hasta que la
// probabilidad de recordar baja al 90 %) y recuperabilidad (esa probabilidad hoy). Con retención
// objetivo 0.9 el intervalo es la propia estabilidad.
// Pesos por defecto de py-fsrs v2.5.0 (FSRS-4.5), w0..w16.
object FsrsScheduler : ReminderScheduler {
    private val INITIAL_STABILITY = listOf(0.4872, 1.4003, 3.7145, 13.8206) // w0..w3, uno por nota
    private const val INITIAL_DIFFICULTY = 5.1618 // w4
    private const val DIFFICULTY_PER_GRADE = 1.2298 // w5
    private const val DIFFICULTY_STEP = 0.8975 // w6
    private const val MEAN_REVERSION = 0.031 // w7
    private const val RECALL_GROWTH = 1.6474 // w8
    private const val RECALL_STABILITY_DAMPING = 0.1367 // w9
    private const val RECALL_RETRIEVABILITY_GAIN = 1.0461 // w10
    private const val FORGET_SCALE = 2.1072 // w11
    private const val FORGET_DIFFICULTY_EXPONENT = 0.0793 // w12
    private const val FORGET_STABILITY_EXPONENT = 0.3246 // w13
    private const val FORGET_RETRIEVABILITY_GAIN = 1.587 // w14
    private const val HARD_PENALTY = 0.2272 // w15
    private const val EASY_BONUS = 2.8755 // w16

    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    private const val NEUTRAL_GRADE = 3 // GOOD: ni sube ni baja la dificultad

    override fun review(memory: MemoryState, grade: ReviewGrade, elapsedDays: Double): MemoryState {
        val next = memory.fsrs?.let { nextMemory(it, grade, elapsedDays) } ?: firstMemory(grade)
        val intervalDays = intervalFor(next.stability)
        val reviewed = if (grade == ReviewGrade.AGAIN) memory.forgotten(intervalDays) else memory.remembered(intervalDays)
        return reviewed.copy(fsrs = next)
    }

    // Sin práctica no hay nada que recordar. Si la estabilidad ya da el intervalo actual, la memoria
    // es de FSRS y se deja igual; si no, se toma el intervalo como estabilidad.
    override fun adopt(memory: MemoryState): MemoryState {
        val fsrs = memory.fsrs
        return when {
            memory.neverPracticed -> memory.copy(fsrs = null)
            fsrs != null && intervalFor(fsrs.stability) == memory.intervalDays -> memory
            else -> memory.copy(
                fsrs = FsrsMemory(memory.intervalDays.toDouble(), fsrs?.difficulty ?: INITIAL_DIFFICULTY),
            )
        }
    }

    private fun firstMemory(grade: ReviewGrade): FsrsMemory =
        bounded(INITIAL_STABILITY[numeric(grade) - 1], INITIAL_DIFFICULTY - DIFFICULTY_PER_GRADE * gradeOffset(grade))

    // Se calcula con la estabilidad y la dificultad de antes de esta práctica.
    private fun nextMemory(fsrs: FsrsMemory, grade: ReviewGrade, elapsedDays: Double): FsrsMemory {
        val retrievability = retrievability(elapsedDays, fsrs.stability)
        val stability = if (grade == ReviewGrade.AGAIN) {
            stabilityAfterForgetting(fsrs, retrievability)
        } else {
            stabilityAfterRecall(fsrs, retrievability, grade)
        }
        return bounded(stability, nextDifficulty(fsrs.difficulty, grade))
    }

    private fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    // Recordar cuando ya costaba (recuperabilidad baja) hace crecer más la estabilidad.
    // 11 = dificultad máxima + 1, para que incluso lo más difícil crezca un poco.
    private fun stabilityAfterRecall(fsrs: FsrsMemory, retrievability: Double, grade: ReviewGrade): Double {
        val hardPenalty = if (grade == ReviewGrade.HARD) HARD_PENALTY else 1.0
        val easyBonus = if (grade == ReviewGrade.EASY) EASY_BONUS else 1.0
        val growth = exp(RECALL_GROWTH) * (11 - fsrs.difficulty) *
            fsrs.stability.pow(-RECALL_STABILITY_DAMPING) *
            (exp((1 - retrievability) * RECALL_RETRIEVABILITY_GAIN) - 1) * hardPenalty * easyBonus
        return fsrs.stability * (1 + growth)
    }

    // El min garantiza que olvidar nunca aumente la estabilidad.
    private fun stabilityAfterForgetting(fsrs: FsrsMemory, retrievability: Double): Double = min(
        fsrs.stability,
        FORGET_SCALE * fsrs.difficulty.pow(-FORGET_DIFFICULTY_EXPONENT) *
            ((fsrs.stability + 1).pow(FORGET_STABILITY_EXPONENT) - 1) *
            exp((1 - retrievability) * FORGET_RETRIEVABILITY_GAIN),
    )

    // Cada nota mueve la dificultad y después tira un poco de ella hacia la inicial de GOOD.
    private fun nextDifficulty(difficulty: Double, grade: ReviewGrade): Double =
        MEAN_REVERSION * INITIAL_DIFFICULTY +
            (1 - MEAN_REVERSION) * (difficulty - DIFFICULTY_STEP * gradeOffset(grade))

    private fun bounded(stability: Double, difficulty: Double) = FsrsMemory(
        stability = stability.coerceIn(FsrsMemory.MIN_STABILITY, FsrsMemory.MAX_STABILITY),
        difficulty = difficulty.coerceIn(FsrsMemory.MIN_DIFFICULTY, FsrsMemory.MAX_DIFFICULTY),
    )

    private fun intervalFor(stability: Double): Int = stability.roundToInt().coerceAtLeast(1)

    private fun gradeOffset(grade: ReviewGrade): Int = numeric(grade) - NEUTRAL_GRADE

    // La nota en la escala 1..4 de FSRS.
    private fun numeric(grade: ReviewGrade): Int = when (grade) {
        ReviewGrade.AGAIN -> 1
        ReviewGrade.HARD -> 2
        ReviewGrade.GOOD -> 3
        ReviewGrade.EASY -> 4
    }
}
