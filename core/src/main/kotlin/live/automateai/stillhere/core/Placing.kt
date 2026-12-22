package live.automateai.stillhere.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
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

    /** Something already in view: its middle and half its size, as seen from where the person stands (tangents). */
    data class Taken(val x: Float, val y: Float, val halfW: Float, val halfH: Float)

    fun taken(s: Spot, halfW: Float, halfH: Float): Taken {
        val d = hypot(s.x, s.z)
        // across the view, not along the wall: a note hung far to the side is as wide to the eye as one ahead
        return Taken(s.x / -s.z, (s.y - EYE) / d, halfW / d, halfH / d)
    }

    /**
     * The free place nearest to the one that was clicked, on the same plane, so that no note covers another. If the
     * whole wall is full, the clicked place.
     */
    fun free(wanted: Spot, halfW: Float, halfH: Float, others: List<Taken>): Spot {
        fun clear(s: Spot): Boolean {
            val a = taken(s, halfW, halfH)
            return others.none { abs(it.x - a.x) < it.halfW + a.halfW && abs(it.y - a.y) < it.halfH + a.halfH }
        }
        if (clear(wanted)) return wanted
        for (ring in 1..40) {
            val r = ring * 0.04f
            for (step in 0 until 24) {
                val a = step * Math.PI / 12
                val s = wanted.copy(x = wanted.x + (r * cos(a)).toFloat(), y = wanted.y + (r * sin(a)).toFloat())
                if (abs(s.x) <= 1.7f && s.y in 0.7f..2.75f && clear(s)) return s
            }
        }
        return wanted
    }
}
