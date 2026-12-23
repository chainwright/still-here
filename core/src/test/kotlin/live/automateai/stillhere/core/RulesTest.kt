package live.automateai.stillhere.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val day = Sample.home(LocalDate.of(2027, 2, 3))
    private val W = Sample.WINDOW
    private val B = Sample.BED
    private val S = Sample.SHELF
    private val spot = Spot(0.4f, 1.9f, -2.4f)
    private val today = LocalDate.of(2027, 2, 3)

    private fun inked(h: Home) = Rules.hold(h, W, 2000, today)

    private fun walked(): Home {
        var h = day
        for (id in listOf(W, B, S)) h = Rules.turn(h, id)
        return Rules.rub(h, B, 1f)
    }

    private fun evening() = Rules.evening(walked(), today)

    @Test
    fun `ink never comes off`() {
        var h = inked(Rules.turn(day, W))
        val before = h[W]!!
        repeat(50) { h = Rules.rub(h, W, 1f) }
        assertEquals(Mark.INK, h[W]!!.mark)
        assertEquals(before.markDate, h[W]!!.markDate)
        assertTrue(h[W]!!.rubbedInVain)
    }

    @Test
    fun `a light brush over ink is not an attempt`() = assertFalse(Rules.rub(inked(Rules.turn(day, W)), W, 0.3f)[W]!!.rubbedInVain)

    @Test
    fun `pencil comes off only when most of it is rubbed`() {
        val h = Rules.turn(day, B)
        assertEquals(Mark.PENCIL, Rules.rub(h, B, 0.5f)[B]!!.mark)
        val clean = Rules.rub(h, B, 0.75f)[B]!!
        assertEquals(Mark.BLANK, clean.mark)
        assertNull(clean.markDate)
        assertTrue(clean.alive)
    }

    @Test
    fun `nothing can be rubbed or inked through the front`() {
        assertEquals(day, Rules.rub(day, B, 1f))
        assertEquals(day, Rules.hold(day, B, 9000, today))
    }

    @Test
    fun `two seconds turn pencil to ink and then it stays`() {
        var h = Rules.turn(day, B)
        assertEquals(Mark.PENCIL, Rules.hold(h, B, 1999, today)[B]!!.mark)
        h = Rules.hold(h, B, 2000, today)
        assertEquals(Mark.INK, h[B]!!.mark)
        assertEquals(LocalDate.of(2027, 1, 23), h[B]!!.markDate)
        assertEquals(Mark.INK, Rules.rub(h, B, 1f)[B]!!.mark)
    }

    @Test
    fun `holding a blank back writes nothing`() = assertEquals(Mark.BLANK, Rules.hold(Rules.turn(day, S), S, 9000, today)[S]!!.mark)

    @Test
    fun `evening waits for the living notes and for the pencil`() {
        var h = day
        assertFalse(Rules.dayIsOver(h))
        for (id in listOf(S, W)) h = Rules.turn(h, id)
        assertFalse(Rules.dayIsOver(h))
        h = Rules.turn(h, B)
        assertFalse("the pencil is still there", Rules.dayIsOver(h))
        assertSame(h, Rules.evening(h, today))
        assertTrue(Rules.dayIsOver(Rules.rub(h, B, 1f)))
        assertTrue("inking settles the doubt too", Rules.dayIsOver(Rules.hold(h, B, 2000, today)))
    }

    @Test
    fun `the note that is over can be left for the dark, and is found there`() {
        var h = Rules.rub(Rules.turn(Rules.turn(day, B), S), B, 1f)
        assertTrue(Rules.dayIsOver(h))
        h = Rules.evening(h, today)
        assertTrue(h.evening)
        assertFalse("it still shows its face", h[W]!!.turned)
        assertEquals(Hint.WHICH_ONE, Rules.hint(h))
        assertEquals(W, Rules.inviting(h))
        assertFalse("first the note, then their own", Rules.canHang(h))
        h = Rules.turn(h, W)
        assertEquals(Hint.WHAT_STILL_HAPPENS, Rules.hint(h))
        assertNull(Rules.inviting(h))
        assertTrue(Rules.canHang(h))
        assertEquals("only the person makes it ink", Mark.PENCIL, h[W]!!.mark)
        assertFalse(h[W]!!.alive)
        assertEquals(Mark.INK, inked(h)[W]!!.mark)
        assertTrue(Rules.rub(inked(h), W, 1f)[W]!!.rubbedInVain)
        assertTrue("rubbed out, it is alive again", Rules.rub(h, W, 1f)[W]!!.alive)
    }

    @Test
    fun `a last time on an own note is written by a held hand, first in pencil`() {
        var h = Rules.hang(evening(), "Pancakes", Rhythm.UNSAID, spot)
        assertEquals("not through the front", h, Rules.hold(h, "own0", 9000, today))
        h = Rules.turn(h, "own0")
        assertEquals(h, Rules.hold(h, "own0", 1999, today))
        h = Rules.hold(h, "own0", 2000, today)
        assertEquals(Mark.PENCIL, h["own0"]!!.mark)
        assertEquals(today, h["own0"]!!.markDate)
        assertTrue("pencil still comes off", Rules.rub(h, "own0", 1f)["own0"]!!.alive)
        assertEquals(Mark.INK, Rules.hold(h, "own0", 2000, today)["own0"]!!.mark)
    }

    @Test
    fun `the dark room counts what is over`() {
        val rubbed = Rules.rub(walked(), W, 1f)
        assertTrue(Rules.evening(rubbed, today).evening)
        assertTrue("nothing over", Rules.darkLine(rubbed).startsWith("All three"))
        assertTrue("the window", Rules.darkLine(walked()).startsWith("One of the three"))
        var h = Rules.turn(Rules.turn(Rules.turn(day, W), B), S)
        h = Rules.hold(h, B, 2000, today)
        assertTrue("the window and the bed", Rules.darkLine(h).startsWith("Two of the three"))
        assertSame("a blank sample cannot be dated", h[S]!!.mark, Rules.hold(h, S, 2000, today)[S]!!.mark)
    }

    @Test
    fun `any order of the three notes leads to evening`() {
        for (order in listOf(listOf(W, B, S), listOf(W, S, B), listOf(B, W, S), listOf(B, S, W), listOf(S, W, B), listOf(S, B, W))) {
            var h = day
            for (id in order) {
                h = Rules.turn(h, id)
                if (id == B) h = Rules.rub(h, B, 1f)
            }
            assertTrue("$order", Rules.evening(h, today).evening)
        }
    }

    @Test
    fun `in the evening every note faces the room, also the one that was read by day`() {
        val h = evening()
        assertFalse(h[B]!!.turned)
        assertFalse(h[S]!!.turned)
        assertFalse(h[W]!!.turned)
        assertFalse("the first evening comes once", Rules.dayIsOver(h))
    }

    @Test
    fun `an own note hangs only in the evening, where it was put`() {
        assertSame(day, Rules.hang(day, "Pancakes", Rhythm.UNSAID, spot))
        val n = Rules.hang(evening(), "  Pancakes \n with Dad ", Rhythm.UNSAID, spot).own.single()
        assertEquals("Pancakes with Dad", n.title)
        assertEquals(spot, n.spot)
        assertEquals("The last time: Pancakes with Dad", n.prompt)
        assertTrue(n.alive)
    }

    @Test
    fun `a note begins with a capital`() = assertEquals("Sunday bath", Rules.hang(evening(), "sunday bath", Rhythm.UNSAID, spot).own.single().title)

    @Test
    fun `an empty note does not hang`() = assertTrue(Rules.hang(evening(), "   ", Rhythm.UNSAID, spot).own.isEmpty())

    @Test
    fun `there is room for six, and a taken down place is used again`() {
        var h = evening()
        repeat(9) { h = Rules.hang(h, "note $it", Rhythm.UNSAID, spot) }
        assertEquals(6, h.own.size)
        assertFalse(Rules.canHang(h))
        h = Rules.takeDown(h, "own2")
        assertNull(h["own2"])
        h = Rules.hang(h, "again", Rhythm.UNSAID, spot)
        assertEquals("Again", h["own2"]!!.title)
        assertEquals(6, h.own.map { it.id }.toSet().size)
    }

    @Test
    fun `sample notes cannot be taken down`() = assertNotNull(Rules.takeDown(evening(), W)[W])

    @Test
    fun `help follows the person and then goes quiet`() {
        assertEquals(Hint.TURN_ONE, Rules.hint(day))
        assertEquals("a living note stirs first", B, Rules.inviting(day))
        var h = Rules.turn(day, W)
        assertEquals(Hint.TURN_OTHERS, Rules.hint(h))
        assertEquals(B, Rules.inviting(h))
        h = Rules.turn(h, B)
        assertEquals(Hint.TURN_LAST, Rules.hint(h))
        assertEquals(S, Rules.inviting(h))
        assertEquals("with only the pencil read there are still two", Hint.TURN_OTHERS, Rules.hint(Rules.turn(day, B)))
        assertEquals("the note that is over is not asked for by day", Hint.PENCIL_LEFT, Rules.hint(Rules.turn(Rules.turn(day, B), S)))
        h = Rules.turn(h, S)
        assertEquals(Hint.PENCIL_LEFT, Rules.hint(h))
        h = Rules.rub(h, B, 1f)
        assertNull(Rules.hint(h))
        h = Rules.evening(h, today)
        assertEquals(Hint.WHAT_STILL_HAPPENS, Rules.hint(h))
        assertNull(Rules.inviting(h))
        assertNull(Rules.hint(Rules.hang(h, "Pancakes", Rhythm.UNSAID, spot)))
    }

    @Test
    fun `the first evening comes at any hour, every later one at six`() {
        fun at(day: Int, hour: Int) = ZonedDateTime.of(2027, 2, day, hour, 0, 0, 0, ZoneId.of("America/Chicago"))
        assertFalse(Rules.dark(day, at(3, 23)))
        val h = evening()
        assertTrue("read at ten in the morning", Rules.dark(h, at(3, 10)))
        assertTrue("past midnight it is still that night", Rules.dark(h, at(4, 1)))
        assertFalse("then it is morning", Rules.dark(h, at(4, 8)))
        assertFalse(Rules.dark(h, at(4, 17)))
        assertTrue(Rules.dark(h, at(4, 18)))
        assertTrue("a home written down by an older build stays in its evening", Rules.dark(h.copy(eveningOn = null), at(9, 10)))
    }

    @Test
    fun `the truck comes back on every dark Monday after the first evening`() {
        fun at(day: Int, hour: Int) = ZonedDateTime.of(2027, 2, day, hour, 0, 0, 0, ZoneId.of("America/Chicago"))
        val h = evening()
        assertTrue(Rules.truckIsDue(h, at(8, 18)))
        assertTrue(Rules.truckIsDue(h, at(15, 21)))
        assertFalse("still light", Rules.truckIsDue(h, at(8, 12)))
        assertFalse("a Tuesday", Rules.truckIsDue(h, at(9, 20)))
        assertFalse("on the first evening it comes when the note is settled", Rules.truckIsDue(h.copy(eveningOn = at(8, 20).toLocalDate()), at(8, 20)))
    }
}
