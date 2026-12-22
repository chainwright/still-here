package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClockTest {
    private val zone = ZoneId.of("America/Los_Angeles")
    private val mum = Rhythm(setOf(DayOfWeek.SUNDAY), LocalTime.of(19, 50))
    private val chapter = Rhythm(emptySet(), LocalTime.of(20, 0))

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) = ZonedDateTime.of(y, m, d, h, min, s, 0, zone)

    @Test
    fun `mum on a wednesday`() = assertEquals(NextTime("this Sunday, 7:50 pm", "in 4 days"), Clock.say(mum, at(2027, 2, 3, 11, 0)))

    @Test
    fun `mum on a sunday, twenty minutes before`() {
        assertEquals(NextTime("tonight, 7:50 pm", "in 20 minutes"), Clock.say(mum, at(2027, 2, 7, 19, 30)))
        assertEquals("in 20 minutes", Clock.say(mum, at(2027, 2, 7, 19, 30, 10)).left)
        assertEquals("in 1 minute", Clock.say(mum, at(2027, 2, 7, 19, 49)).left)
    }

    @Test
    fun `while it happens it says now, and later it is next week`() {
        assertEquals(NextTime("tonight, 7:50 pm", "now"), Clock.say(mum, at(2027, 2, 7, 19, 50)))
        assertEquals("now", Clock.say(mum, at(2027, 2, 7, 20, 19)).left)
        assertEquals(NextTime("next Sunday, 7:50 pm", "in 7 days"), Clock.say(mum, at(2027, 2, 7, 20, 20)))
    }

    @Test
    fun `saturday evening before`() = assertEquals(NextTime("tomorrow night, 7:50 pm", "in 23 hours"), Clock.say(mum, at(2027, 2, 6, 20, 50)))

    @Test
    fun `a chapter every night`() {
        assertEquals(NextTime("tonight, 8:00 pm", "in 11 hours"), Clock.say(chapter, at(2027, 2, 3, 9, 0)))
        assertEquals(NextTime("tomorrow night, 8:00 pm", "in 23 hours"), Clock.say(chapter, at(2027, 2, 3, 21, 0)))
    }

    @Test
    fun `new year does not confuse it`() = assertEquals(NextTime("this Sunday, 7:50 pm", "in 3 days"), Clock.say(mum, at(2026, 12, 31, 12, 0)))

    @Test
    fun `the night the clocks change`() {
        // US clocks jump forward on 14 Mar 2027 at 02:00; the 19:50 call is one real hour nearer.
        val n = Clock.next(mum, at(2027, 3, 13, 20, 50))!!
        assertEquals(LocalDate.of(2027, 3, 14), n.toLocalDate())
        assertEquals("in 22 hours", Clock.say(mum, at(2027, 3, 13, 20, 50)).left)
    }

    @Test
    fun `a day without an hour`() {
        val pancakes = Rhythm(setOf(DayOfWeek.SATURDAY))
        assertEquals(NextTime("this Saturday", "in 3 days"), Clock.say(pancakes, at(2027, 2, 3, 11, 0)))
        assertEquals(NextTime("tomorrow", "in 1 day"), Clock.say(pancakes, at(2027, 2, 5, 23, 0)))
        assertEquals(NextTime("today", ""), Clock.say(pancakes, at(2027, 2, 6, 23, 0)))
    }

    @Test
    fun `several days take the nearest`() =
        assertEquals("this Friday", Clock.say(Rhythm(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)), at(2027, 2, 3, 9, 0)).day)

    @Test
    fun `no rhythm, no promise`() {
        assertNull(Clock.next(Rhythm.UNSAID, at(2027, 2, 3, 9, 0)))
        assertEquals(NextTime("still happens", ""), Clock.say(Rhythm.UNSAID, at(2027, 2, 3, 9, 0)))
    }
}
