package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.DayOfWeek.*
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class HearingTest {
    private fun check(s: String, days: Set<DayOfWeek>, time: LocalTime? = null) = assertEquals(s, Rhythm(days, time), Hearing.rhythm(s))

    @Test
    fun `days in plain sentences`() {
        check("Saturday pancakes with Dad", setOf(SATURDAY))
        check("Leo's cold feet, Sunday mornings", setOf(SUNDAY))
        check("Sunday mornings, Leo climbs in.", setOf(SUNDAY))
        check("Mondays, Leo drags the bin out himself", setOf(MONDAY))
        check("swimming on Tuesdays and Thursdays", setOf(TUESDAY, THURSDAY))
        check("pizza every fri", setOf(FRIDAY))
        check("Swimming every Mon and Wed", setOf(MONDAY, WEDNESDAY))
        check("swimming every mon, wed and fri", setOf(MONDAY, WEDNESDAY, FRIDAY))
        check("chess on Sat & Sun", setOf(SATURDAY, SUNDAY))
        check("every Sunday, and the sun is out", setOf(SUNDAY))
        check("weekend walks", setOf(SATURDAY, SUNDAY))
        check("school mornings at the gate", setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY))
    }

    @Test
    fun `hours`() {
        check("Mum calls Sunday 7:50 pm", setOf(SUNDAY), LocalTime.of(19, 50))
        check("Mum calls Sunday 19:50", setOf(SUNDAY), LocalTime.of(19, 50))
        check("tea at 4pm", emptySet(), LocalTime.of(16, 0))
        check("12 am snack", emptySet(), LocalTime.MIDNIGHT)
        check("Friday movie night 7:30", setOf(FRIDAY), LocalTime.of(19, 30))
        check("bedtime story 8:15", emptySet(), LocalTime.of(20, 15))
        check("Friday breakfast 7:30", setOf(FRIDAY), LocalTime.of(7, 30))
        check("the night train on Friday 07:30", setOf(FRIDAY), LocalTime.of(7, 30))
        check("12:15 pm lunch call", emptySet(), LocalTime.of(12, 15))
    }

    @Test
    fun `every day`() {
        check("a story every night", emptySet())
        check("coffee together each morning", emptySet())
    }

    @Test
    fun `words that only look like days`() {
        for (s in listOf("he sat on my lap", "we watch the sun go down", "month of jam", "she wed me", "Leo hugs me", "13 pm", "room 7"))
            assertEquals(s, Rhythm.UNSAID, Hearing.rhythm(s))
    }
}
