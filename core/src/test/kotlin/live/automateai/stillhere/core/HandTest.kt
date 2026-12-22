package live.automateai.stillhere.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandTest {
    @Test
    fun `scrubbing across the word clears it`() {
        val e = Eraser()
        for (i in 0..5) e.stroke(0f, 0.1f + i * 0.16f, 1f, 0.1f + i * 0.16f, 0.08f, 0.3f)
        assertTrue("${e.share}", e.share >= Rules.RUBBED_ENOUGH)
        e.reset()
        assertEquals(0f, e.share)
    }

    @Test
    fun `scrubbing one corner forever does not`() {
        val e = Eraser()
        repeat(200) { e.stroke(0f, 0.2f, 0.2f, 0.4f, 0.08f, 0.3f) }
        assertTrue("${e.share}", e.share < 0.5f)
    }

    @Test
    fun `strokes beside the word do nothing`() {
        val e = Eraser()
        repeat(20) { e.stroke(0f, 2f, 1f, 2f, 0.08f, 0.3f) }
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
