package live.automateai.stillhere.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacingTest {
    private val w = 0.37f
    private val h = 0.27f
    private val there = Spot(0f, 1.9f, -2.4f)

    @Test
    fun `an empty wall takes the note where it was clicked`() = assertEquals(there, Placing.free(there, w, h, emptyList()))

    @Test
    fun `six notes clicked at one point do not cover each other`() {
        val hung = mutableListOf<Spot>()
        repeat(6) { hung += Placing.free(there, w, h, hung.map { s -> Placing.taken(s, w, h) }) }
        for (i in hung.indices) for (j in 0 until i) {
            val a = Placing.taken(hung[i], w, h)
            val b = Placing.taken(hung[j], w, h)
            assertTrue("$i over $j", Math.abs(a.x - b.x) >= a.halfW + b.halfW - 1e-4 || Math.abs(a.y - b.y) >= a.halfH + b.halfH - 1e-4)
        }
        assertEquals("the first stays where it was clicked", there, hung[0])
    }

    @Test
    fun `a full wall still takes the note`() =
        assertEquals(there, Placing.free(there, w, h, listOf(Placing.Taken(0f, 0f, 9f, 9f))))

    @Test
    fun `a click on the wall to the left hangs a note to the left, facing the person`() {
        val middle = Placing.within(Placing.onWall(665f, 500f, 1330, 1000, 0.0045f, 3f, -90f))
        assertEquals(-Placing.REACH, middle.x, 1e-3f)
        assertEquals(0f, middle.z, 1e-3f)
        assertEquals(90f, Placing.yaw(middle), 0.1f)
        val towardsAhead = Placing.within(Placing.onWall(1330f, 500f, 1330, 1000, 0.0045f, 3f, -90f))
        assertTrue("the right edge of the left wall is the corner ahead", towardsAhead.z < -1f && towardsAhead.x < -1f)
        val ahead = Placing.within(Placing.onWall(665f, 200f, 1330, 1000, 0.0045f, 3f, 0f))
        assertTrue(ahead.y > Placing.EYE && ahead.z < 0 && Math.abs(ahead.x) < 1e-3)
    }

    @Test
    fun `notes hung at one point beside the person do not cover each other either`() {
        val beside = Spot(-Placing.REACH, 1.7f, 0f)
        val hung = mutableListOf<Spot>()
        repeat(6) { hung += Placing.free(beside, w, h, hung.map { s -> Placing.taken(s, w, h) }) }
        assertEquals(6, hung.toSet().size)
        for (s in hung) assertEquals("no nearer and no farther", Placing.REACH, Math.hypot(s.x.toDouble(), s.z.toDouble()).toFloat(), 1e-3f)
    }
}
