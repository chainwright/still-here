package live.automateai.stillhere.core

import kotlin.math.abs

/**
 * How much of a word has been rubbed out. Two things have to happen: the finger has been over most of the word, and it
 * has gone back and forth. One swipe is not enough, and scrubbing one letter forever is not enough either.
 */
class Eraser(private val columns: Int = 12) {
    private val touched = BooleanArray(columns)
    private var travelled = 0f

    /** 0 is untouched, 1 is gone. */
    val share: Float
        get() = minOf(touched.count { it } / columns.toFloat(), travelled / PASSES)

    fun reset() {
        touched.fill(false)
        travelled = 0f
    }

    /**
     * A stroke from (x0,y0) to (x1,y1), in units of the word's own box: 0..1 from left to right and from top to bottom.
     * [rx] is half the width of the fingertip in the same units.
     */
    fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, rx: Float) {
        val y = (y0 + y1) / 2
        if (y < -MISS || y > 1 + MISS) return
        val from = minOf(x0, x1) - rx
        val to = maxOf(x0, x1) + rx
        for (c in 0 until columns) {
            val x = (c + 0.5f) / columns
            if (x in from..to) touched[c] = true
        }
        // only the part of the stroke that is over the word counts
        travelled += abs(x1.coerceIn(0f, 1f) - x0.coerceIn(0f, 1f))
    }

    companion object {
        /** Passes over the whole word that take everything off. */
        const val PASSES = 3.5f

        /** A hand is not a ruler: this far above or below the word still counts. */
        const val MISS = 0.25f
    }
}
