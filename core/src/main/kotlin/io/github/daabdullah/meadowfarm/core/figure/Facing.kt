package io.github.daabdullah.meadowfarm.core.figure

import kotlin.math.abs

/** Which way a figure looks. It gets narrow for a moment while it turns, so it never flips in one frame. */
class Facing(left: Boolean = true, front: Boolean = true) {
    var left = left
        private set
    var front = front
        private set
    private var wantLeft = left
    private var wantFront = front
    private var open = 1f

    /** How wide to draw the figure, from [NARROW] to 1. */
    val width get() = NARROW + (1f - NARROW) * open

    /** Call when walking, with the step on the screen (y goes up). Nearly straight steps keep the old side. */
    fun towards(dx: Float, dy: Float) {
        val length = maxOf(abs(dx), abs(dy))
        if (length == 0f) return
        if (abs(dx) > length * 0.15f) wantLeft = dx < 0f
        if (abs(dy) > length * 0.15f) wantFront = dy < 0f
    }

    fun update(delta: Float) {
        if (left != wantLeft || front != wantFront) {
            open -= delta / TURN_SECONDS
            if (open <= 0f) {
                open = 0f
                left = wantLeft
                front = wantFront
            }
        } else if (open < 1f) {
            open = minOf(1f, open + delta / TURN_SECONDS)
        }
    }

    companion object {
        const val NARROW = 0.4f

        /** For each half of the turn. */
        const val TURN_SECONDS = 0.09f
    }
}
