package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RelativeAgeTest {

    private val updatedAt = Instant.fromEpochSeconds(1_700_000_000)

    private fun ageAfter(elapsed: kotlin.time.Duration) = RelativeAge.between(updatedAt, updatedAt + elapsed)

    @Test
    fun zeroDaysIsToday() = assertEquals(RelativeAge.Today, ageAfter(0.days))

    @Test
    fun twentyThreeHoursFiftyNineMinutesIsToday() =
        assertEquals(RelativeAge.Today, ageAfter(23.hours + 59.minutes))

    @Test
    fun futureInstantIsToday() = assertEquals(RelativeAge.Today, RelativeAge.between(updatedAt, updatedAt - 3.days))

    @Test
    fun oneDayIsDays1() = assertEquals(RelativeAge.Days(1), ageAfter(1.days))

    @Test
    fun almostTwoDaysIsDays1() = assertEquals(RelativeAge.Days(1), ageAfter(47.hours))

    @Test
    fun sixDaysIsDays6() = assertEquals(RelativeAge.Days(6), ageAfter(6.days))

    @Test
    fun sevenDaysIsWeeks1() = assertEquals(RelativeAge.Weeks(1), ageAfter(7.days))

    @Test
    fun fourteenDaysIsWeeks2() = assertEquals(RelativeAge.Weeks(2), ageAfter(14.days))

    @Test
    fun twentyNineDaysIsWeeks4() = assertEquals(RelativeAge.Weeks(4), ageAfter(29.days))

    @Test
    fun thirtyDaysIsMonths1() = assertEquals(RelativeAge.Months(1), ageAfter(30.days))

    @Test
    fun threeHundredFiftyNineDaysIsMonths11() = assertEquals(RelativeAge.Months(11), ageAfter(359.days))

    @Test
    fun threeHundredSixtyDaysIsMonths12() = assertEquals(RelativeAge.Months(12), ageAfter(360.days))

    @Test
    fun threeHundredSixtyFourDaysIsMonths12() = assertEquals(RelativeAge.Months(12), ageAfter(364.days))

    @Test
    fun sixtyDaysIsMonths2() = assertEquals(RelativeAge.Months(2), ageAfter(60.days))

    @Test
    fun sevenHundredTwentyNineDaysIsYears1() = assertEquals(RelativeAge.Years(1), ageAfter(729.days))

    @Test
    fun threeHundredSixtyFiveDaysIsYears1() = assertEquals(RelativeAge.Years(1), ageAfter(365.days))

    @Test
    fun sevenHundredThirtyDaysIsYears2() = assertEquals(RelativeAge.Years(2), ageAfter(730.days))

    @Test
    fun sameAgeAtDifferentMomentsGivesTheSameResult() {
        val other = Instant.fromEpochSeconds(0)
        assertEquals(RelativeAge.Weeks(1), RelativeAge.between(other, other + 7.days))
    }
}
