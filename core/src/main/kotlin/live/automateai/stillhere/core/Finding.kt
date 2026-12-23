package live.automateai.stillhere.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A flat thing the headset has recognised in the room: what it is, and its corners. */
data class Plane(val what: What, val corners: List<Spot>) {
    enum class What { CURTAIN, WINDOW, BED }

    val high = corners.maxOf { it.y } - corners.minOf { it.y }

    /** The two corners farthest apart, seen from above. */
    private val ends = corners.flatMap { a -> corners.map { a to it } }.maxBy { (a, b) -> hypot(a.x - b.x, a.z - b.z) }
    val wide = ends.let { (a, b) -> hypot(a.x - b.x, a.z - b.z) }
    val along = ends.let { (a, b) -> Spot((b.x - a.x) / wide.coerceAtLeast(0.01f), 0f, (b.z - a.z) / wide.coerceAtLeast(0.01f)) }
    val middle = Spot(corners.map { it.x }.average().toFloat(), corners.map { it.y }.average().toFloat(), corners.map { it.z }.average().toFloat())
}

/** The piece of cloth the truck's light falls on: its middle, the way it faces (degrees, 0 is towards +z), the width of the light. */
data class Cloth(val at: Spot, val yaw: Float, val wide: Float)

/** Where the three sample notes hang. No [bed] means that no bed was found: the note then hangs straight ahead and says nothing of a bed. */
data class Layout(val window: Spot, val bed: Spot?, val shelf: Spot, val cloth: Cloth)

/**
 * Finds the places of the sample home in the room the person is really in. The person stands at the origin at eye height
 * and looks along -z, as at the first launch.
 */
object Finding {
    /** The light is drawn a little larger than the cloth, because it fades towards its edges. */
    private const val SPILL = 1.05f
    const val ASPECT = 1350f / 1286f

    /** The dark is a box of six metres; everything has to be inside it. */
    private const val FARTHEST = 5.6f
    private const val NOTE_AT = 4.2f

    /** Null when there is neither a curtain nor a window: the home then keeps the places it was drawn with. */
    fun layout(planes: List<Plane>): Layout? {
        val cloth = cloth(planes) ?: return null
        val window = byTheWindow(cloth)
        val side = if (window.x <= 0f) 1f else -1f
        return Layout(window, onTheBed(planes), Placing.sight(25f * side, 1f, 2.5f), cloth)
    }

    private fun cloth(planes: List<Plane>): Cloth? {
        fun largest(what: Plane.What, wide: Float) = planes.filter { it.what == what && it.wide >= wide && it.high >= 0.8f }.maxByOrNull { it.wide * it.high }
        val p = largest(Plane.What.CURTAIN, 1.2f) ?: largest(Plane.What.WINDOW, 0.6f) ?: return null
        val wide = minOf(p.high * SPILL * ASPECT, p.wide * SPILL)
        // The middle of a long curtain is often behind the person's shoulder: the light keeps to the side they start from.
        val ahead = -p.along.z
        val aside = (p.wide - wide).coerceAtLeast(0f) / 2 * 0.35f * ahead
        val at = Spot(p.middle.x + p.along.x * aside, p.middle.y + 0.03f * p.high, p.middle.z + p.along.z * aside)
        // Of its two sides, the one that looks at the person.
        val out = Spot(p.along.z, 0f, -p.along.x).let { n -> if (n.x * at.x + n.z * at.z > 0) Spot(-n.x, 0f, -n.z) else n }
        val yaw = Math.toDegrees(atan2(out.x.toDouble(), out.z.toDouble())).toFloat()
        val k = (FARTHEST / hypot(at.x, at.z)).coerceAtMost(1f) // nearer, and as much smaller: from where the person stands it is the same
        return Cloth(Spot(at.x * k, Placing.EYE + (at.y - Placing.EYE) * k, at.z * k), yaw, wide * k)
    }

    /** Beside the light, on the side the person comes from, so that the paper hides as little of the truck as it can. */
    private fun byTheWindow(c: Cloth): Spot {
        val a = Math.toRadians(c.yaw.toDouble())
        val right = Spot(cos(a).toFloat(), 0f, -sin(a).toFloat())
        val s = if (-right.z >= -0.2f) 1f else -1f // the end of the cloth that is nearer to straight ahead
        val d = s * (c.wide / 2 + 0.59f)
        val x = c.at.x + right.x * d
        val z = c.at.z + right.z * d
        val far = hypot(x, z)
        val k = minOf(NOTE_AT, far * 0.93f) / far
        // Straight ahead there is the note on the bed already: this one hangs above it.
        val ahead = abs(degrees(Spot(x, 0f, z))) < 28f
        return Spot(x * k, Placing.EYE + (if (ahead) 0.55f else 0f), z * k)
    }

    private fun onTheBed(planes: List<Plane>): Spot? {
        // The mattress and the platform under it are both a bed. The note belongs over the upper one.
        val bed = planes.filter { it.what == Plane.What.BED && it.wide >= 1.2f }.maxByOrNull { it.middle.y }?.middle ?: return null
        val far = hypot(bed.x, bed.z)
        if (abs(degrees(bed)) > 40f || far < 1.2f) return null // out of the first view, or the person is on it
        val k = far.coerceIn(2.2f, 3.4f) / far
        return Spot(bed.x * k, bed.y + 0.17f, bed.z * k)
    }

    /** How far to the right of straight ahead, in degrees; left is negative. */
    fun degrees(s: Spot): Float = Math.toDegrees(atan2(s.x.toDouble(), -s.z.toDouble())).toFloat()

    /** What the room says to somebody who has not found the note by the window. */
    fun look(window: Spot): String {
        val a = degrees(window)
        return when {
            abs(a) > 120f -> "Look behind you,\nby the window."
            a < -20f -> "Look left,\nby the window."
            a > 20f -> "Look right,\nby the window."
            else -> "By the window."
        }
    }
}
