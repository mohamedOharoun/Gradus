package es.ulpgc.pamn.dominio.course.opinion

import kotlin.time.Instant

// Antigüedad de una opinión para pintar «hoy», «hace 3 días»… Es un tipo suma que lleva el número;
// la app elige el texto y el plural (`pluralStringResource`) con un `when` exhaustivo.
sealed interface RelativeAge {

    data object Today : RelativeAge
    data class Days(val count: Int) : RelativeAge
    data class Weeks(val count: Int) : RelativeAge
    data class Months(val count: Int) : RelativeAge
    data class Years(val count: Int) : RelativeAge

    companion object {
        private const val DAYS_PER_WEEK = 7
        private const val DAYS_PER_MONTH = 30
        private const val DAYS_PER_YEAR = 365

        // Por tiempo transcurrido en bloques de 24 h, sin zona horaria:
        //   < 1 día o en el futuro (reloj desajustado) → Today;  1–6 días → Days;
        //   7–29 → Weeks;  30–364 → Months (1 a 12);  365 o más → Years.
        fun between(from: Instant, to: Instant): RelativeAge {
            val days = (to - from).inWholeDays
            return when {
                days < 1 -> Today
                days < DAYS_PER_WEEK -> Days(days.toInt())
                days < DAYS_PER_MONTH -> Weeks((days / DAYS_PER_WEEK).toInt())
                days < DAYS_PER_YEAR -> Months((days / DAYS_PER_MONTH).toInt())
                else -> Years((days / DAYS_PER_YEAR).toInt())
            }
        }
    }
}
