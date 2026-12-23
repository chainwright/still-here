package live.automateai.stillhere.core

import kotlin.math.sqrt

/** Whether a tracked hand is held up open, the way one answers a wave. Heights and distances in metres. */
object Waving {
    /** A hand below this is in the lap or on its way up. */
    const val BELOW_EYES = 0.42f

    /** From the wrist to the tip of an open middle finger, straight up. Curled fingers and a hand lying flat are lower. */
    const val FINGERS_UP = 0.11f

    /** Thumb and forefinger closer than this are a pinch: that hand is touching something, not waving. */
    const val PINCH = 0.04f

    fun up(wrist: Spot, middleTip: Spot, thumbTip: Spot, indexTip: Spot, eyes: Float): Boolean =
        wrist.y > eyes - BELOW_EYES && middleTip.y - wrist.y > FINGERS_UP && apart(thumbTip, indexTip) > PINCH

    private fun apart(a: Spot, b: Spot) = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z))
}
