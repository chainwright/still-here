package live.automateai.stillhere.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandTest {
    @Test
    fun `back and forth over the word clears it, one swipe does not`() {
        val e = Eraser()
        e.stroke(0f, 0.5f, 1f, 0.5f, 0.08f)
        assertTrue("${e.share}", e.share < Rules.RUBBED_ENOUGH)
        e.stroke(1f, 0.6f, 0f, 0.5f, 0.08f)
        e.stroke(0f, 0.4f, 1f, 0.5f, 0.08f)
        assertTrue("${e.share}", e.share >= Rules.RUBBED_ENOUGH)
        e.reset()
        assertEquals(0f, e.share)
    }

    @Test
    fun `many small moves are the same as one long one`() {
        val e = Eraser()
        repeat(3) { for (i in 0 until 100) e.stroke(i / 100f, 0.5f, (i + 1) / 100f, 0.5f, 0.08f) }
        assertEquals(3 / Eraser.PASSES, e.share, 0.01f)
    }

    @Test
    fun `scrubbing one letter forever does not clear the word`() {
        val e = Eraser()
        repeat(200) { e.stroke(0f, 0.5f, 0.2f, 0.5f, 0.08f) }
        assertTrue("${e.share}", e.share < 0.4f)
    }

    @Test
    fun `strokes beside the word do nothing`() {
        val e = Eraser()
        repeat(20) { e.stroke(0f, 2f, 1f, 2f, 0.08f) }
        repeat(20) { e.stroke(1.2f, 0.5f, 3f, 0.5f, 0.08f) }
        assertEquals(0f, e.share)
    }

    @Test
    fun `a click in the middle of the panel is straight ahead`() {
        val s = Placing.onPanel(800f, 500f, 1600, 1000, 0.003f, Placing.EYE, -2.4f)
        assertEquals(Spot(0f, Placing.EYE, -2.4f), s)
        assertEquals(0f, Placing.yaw(s), 0.01f)
        assertEquals(0f, Placing.pitch(s), 0.01f)
    }

    @Test
    fun `right and up on the panel is right and up in the room, and the note turns to face you`() {
        val s = Placing.onPanel(1200f, 300f, 1600, 1000, 0.003f, Placing.EYE, -2.4f)
        assertEquals(1.2f, s.x, 1e-4f)
        assertEquals(Placing.EYE + 0.6f, s.y, 1e-4f)
        assertEquals(-26.6f, Placing.yaw(s), 0.1f)
        assertTrue(Placing.pitch(s) > 0f)
    }
}
