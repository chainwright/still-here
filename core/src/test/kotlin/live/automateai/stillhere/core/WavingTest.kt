package live.automateai.stillhere.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WavingTest {
    private val eyes = Placing.EYE

    /** A hand with its wrist at [y], its middle finger [reach] above it, and thumb and forefinger [gap] apart. */
    private fun up(y: Float, reach: Float = 0.17f, gap: Float = 0.12f) =
        Waving.up(Spot(0f, y, -0.5f), Spot(0f, y + reach, -0.5f), Spot(0f, y + 0.08f, -0.5f), Spot(gap, y + 0.08f, -0.5f), eyes)

    @Test
    fun `an open hand beside the face is a wave`() {
        assertTrue(up(eyes - 0.2f))
        assertTrue(up(eyes + 0.1f))
    }

    @Test
    fun `a hand in the lap, a fist, a flat hand and a pinch are not`() {
        assertFalse(up(eyes - 0.7f))
        assertFalse(up(eyes - 0.2f, reach = 0.07f))
        assertFalse(up(eyes - 0.2f, reach = 0.02f))
        assertFalse(up(eyes - 0.2f, gap = 0.015f))
    }
}
