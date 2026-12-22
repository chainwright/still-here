package live.automateai.stillhere.core

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/** Where a clicked point is in the room, and how a note hung there should face. */
object Placing {
    /** Eye height the sample home was laid out for. */
    const val EYE = 1.65f

    /**
     * A click at pixel (px, py) of a flat panel of [w] by [h] pixels standing at depth [z] in front of the room's
     * origin, its centre at height [cy], one pixel being [metresPerPx].
     */
    fun onPanel(px: Float, py: Float, w: Int, h: Int, metresPerPx: Float, cy: Float, z: Float): Spot =
        Spot((px - w / 2f) * metresPerPx, cy - (py - h / 2f) * metresPerPx, z)

    /** Turn, in degrees, that makes a note at [s] face a person standing at the origin. */
    fun yaw(s: Spot): Float = Math.toDegrees(atan2(-s.x.toDouble(), -s.z.toDouble())).toFloat()

    fun pitch(s: Spot): Float = Math.toDegrees(atan2((s.y - EYE).toDouble(), hypot(s.x, s.z).toDouble())).toFloat()

    fun distance(s: Spot): Float = sqrt(s.x * s.x + (s.y - EYE) * (s.y - EYE) + s.z * s.z)
}
