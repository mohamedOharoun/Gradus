package es.ulpgc.pamn.dominio.course.reminder

// Patrón Factory Method: quien usa los recordatorios pide la estrategia por su algoritmo y solo
// conoce la interfaz. El when no tiene else para que un algoritmo nuevo no compile sin su estrategia.
object ReminderSchedulers {
    fun forAlgorithm(algorithm: ReminderAlgorithm): ReminderScheduler = when (algorithm) {
        ReminderAlgorithm.SM2 -> Sm2Scheduler
        ReminderAlgorithm.LEITNER -> LeitnerScheduler
        ReminderAlgorithm.FSRS -> FsrsScheduler
    }
}
