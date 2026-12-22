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
}
