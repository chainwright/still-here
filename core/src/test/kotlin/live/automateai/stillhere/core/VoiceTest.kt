package live.automateai.stillhere.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTest {
    private val today = LocalDate.of(2027, 2, 3)
    private val now = ZonedDateTime.of(2027, 2, 3, 12, 0, 0, 0, ZoneId.of("America/Chicago"))
    private val day = Sample.home(today)

    private fun say(h: Home, id: String, lamp: Boolean = true) = Voice.note(h[id]!!, h.evening, lamp, now)

    @Test
    fun `the front says what is on the paper`() =
        assertEquals("One more chapter. Every night, in this bed.", say(day, Sample.BED))

    @Test
    fun `pencil, ink and an empty line sound different`() {
        val pencil = Rules.turn(day, Sample.WINDOW)
        assertTrue(say(pencil, Sample.WINDOW).endsWith("maybe. It is only pencil."))
        val ink = Rules.hold(pencil, Sample.WINDOW, 2000, today)
        assertTrue(say(ink, Sample.WINDOW).endsWith(", in ink. He's seven now."))
        assertEquals("The last time Mom called: nothing is written.", say(Rules.turn(day, Sample.SHELF), Sample.SHELF))
    }

    @Test
    fun `in the evening the lamps can be heard`() {
        val evening = day.copy(evening = true)
        assertEquals("One more chapter. Tonight, 8:00 pm. Its lamp is on.", say(evening, Sample.BED))
        assertTrue(say(evening, Sample.WINDOW, lamp = false).endsWith("It is dark."))
    }

    @Test
    fun `the small print on a back is heard too`() {
        val bed = Rules.rub(Rules.turn(day, Sample.BED), Sample.BED, 1f)
        assertTrue(say(bed, Sample.BED).endsWith("nothing is written. Nothing to write here yet."))
        val ink = Rules.hold(Rules.turn(day, Sample.WINDOW), Sample.WINDOW, 2000, today)
        val dark = ink.copy(evening = true)
        assertTrue("not before it has come", say(dark, Sample.WINDOW, lamp = false).endsWith("He's seven now. It is dark."))
        assertTrue(Voice.note(dark[Sample.WINDOW]!!, true, false, now, truckCame = true).endsWith("He's seven now. The truck still comes. It is dark."))
    }

    @Test
    fun `a note of one's own`() {
        val read = day.copy(evening = true, notes = day.notes.map { it.copy(read = true) })
        val home = Rules.hang(read, "coffee with Dad", Rhythm.UNSAID, Spot(0f, 0f, 0f))
        val id = home.own.single().id
        assertTrue(say(home, id).startsWith("Coffee with Dad. Still happens."))
        assertTrue(say(Rules.turn(home, id), id).startsWith("The last time: Coffee with Dad. Nothing is written."))
    }
}
