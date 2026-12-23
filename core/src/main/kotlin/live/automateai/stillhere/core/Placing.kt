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

    /** How far from the person a note of their own hangs, whichever way they face. */
    const val REACH = 2.4f

    /**
     * A click at pixel (px, py) of a flat wall of [w] by [h] pixels standing [away] metres from the room's origin, its
     * centre at eye height and [facing] degrees to the right of straight ahead, one pixel being [metresPerPx].
     */
    fun onWall(px: Float, py: Float, w: Int, h: Int, metresPerPx: Float, away: Float, facing: Float): Spot {
        val u = (px - w / 2f) * metresPerPx
        val a = Math.toRadians(facing.toDouble())
        return Spot((away * sin(a) + u * cos(a)).toFloat(), EYE - (py - h / 2f) * metresPerPx, (-away * cos(a) + u * sin(a)).toFloat())
    }

    /** The point on the same line of sight, within arm's step of the person. */
    fun within(s: Spot): Spot = (REACH / hypot(s.x, s.z)).let { Spot(s.x * it, EYE + (s.y - EYE) * it, s.z * it) }

    /** Turn, in degrees, that makes a note at [s] face a person standing at the origin. */
    fun yaw(s: Spot): Float = Math.toDegrees(atan2(-s.x.toDouble(), -s.z.toDouble())).toFloat()

    fun pitch(s: Spot): Float = Math.toDegrees(atan2((s.y - EYE).toDouble(), hypot(s.x, s.z).toDouble())).toFloat()

    /** [yaw] degrees to the right of straight ahead, [pitch] degrees up, [away] metres from the person. */
    fun sight(yaw: Float, pitch: Float, away: Float): Spot {
        val a = Math.toRadians(yaw.toDouble())
        return Spot((away * sin(a)).toFloat(), (EYE + away * kotlin.math.tan(Math.toRadians(pitch.toDouble()))).toFloat(), (-away * cos(a)).toFloat())
    }

    fun distance(s: Spot): Float = sqrt(s.x * s.x + (s.y - EYE) * (s.y - EYE) + s.z * s.z)

    /** Something already in view: its middle and half its size, as seen from where the person stands (across in radians, up as a tangent). */
    data class Taken(val x: Float, val y: Float, val halfW: Float, val halfH: Float)

    fun taken(s: Spot, halfW: Float, halfH: Float): Taken {
        val d = hypot(s.x, s.z)
        return Taken(atan2(s.x, -s.z), (s.y - EYE) / d, halfW / d, halfH / d)
    }

    /**
     * The free place nearest to the one that was clicked, as far from the person, so that no note covers another. If there
     * is none, the clicked place.
     */
    fun free(wanted: Spot, halfW: Float, halfH: Float, others: List<Taken>): Spot {
        fun clear(s: Spot): Boolean {
            val a = taken(s, halfW, halfH)
            return others.none { abs(it.x - a.x) < it.halfW + a.halfW && abs(it.y - a.y) < it.halfH + a.halfH }
        }
        if (clear(wanted)) return wanted
        val d = hypot(wanted.x, wanted.z)
        val yaw = atan2(wanted.x, -wanted.z)
        for (ring in 1..40) {
            val r = ring * 0.04f
            for (step in 0 until 24) {
                val a = step * Math.PI / 12
                val side = yaw + (r * cos(a)).toFloat() / d
                val s = Spot(d * sin(side), wanted.y + (r * sin(a)).toFloat(), -d * cos(side))
                if (abs(side) <= 2.3f && s.y in 0.7f..2.75f && clear(s)) return s
            }
        }
        return wanted
    }
}
