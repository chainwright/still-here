package live.automateai.stillhere.core

/**
 * Which part of the handwriting has been rubbed. The word is a grid; a fingertip clears the cells it passes over, so
 * scrubbing one corner forever does not erase the rest.
 */
class Eraser(private val cols: Int = 12, private val rows: Int = 3) {
    private val cleared = BooleanArray(cols * rows)

    val share: Float
        get() = cleared.count { it } / cleared.size.toFloat()

    fun reset() = cleared.fill(false)

    /** A stroke from (x0,y0) to (x1,y1), in units of the word's own box (0..1), with a fingertip of radius rx, ry. */
    fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, rx: Float, ry: Float) {
        val steps = 1 + (maxOf(kotlin.math.abs(x1 - x0) * cols, kotlin.math.abs(y1 - y0) * rows) * 2).toInt()
        for (s in 0..steps) {
            val t = s / steps.toFloat()
            dab(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, rx, ry)
        }
    }

    private fun dab(x: Float, y: Float, rx: Float, ry: Float) {
        for (r in 0 until rows) for (c in 0 until cols) {
            val dx = ((c + 0.5f) / cols - x) / rx
            val dy = ((r + 0.5f) / rows - y) / ry
            if (dx * dx + dy * dy <= 1f) cleared[r * cols + c] = true
        }
    }
}
