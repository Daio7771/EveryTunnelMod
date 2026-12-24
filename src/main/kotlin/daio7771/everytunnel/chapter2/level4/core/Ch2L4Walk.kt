package daio7771.everytunnel.chapter2.level4.core

import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A walk along a broken line on the floor, for scripted scenes: the director's walk into the manager's office (`Ch2L4MeetingScript`, `platform.DockDirectorEntity.walkIn`).
 * The points are pairs of numbers in any flat frame (the world's x and z, or a player's forward and right): [at] gives the place a [fraction] (0 to 1) of the way along it, by
 * distance, and [heading] the way it points there. Plain Kotlin, unit tested.
 */
class Ch2L4Walk(private val a: List<Double>, private val b: List<Double>) {

    init {
        require(a.size == b.size && a.size >= 2) { "A walk needs at least two points" }
    }

    private val legs: List<Double> = (1 until a.size).map { hypot(a[it] - a[it - 1], b[it] - b[it - 1]) }

    /** The whole length of the line. */
    val length: Double = legs.sum()

    /** The place [fraction] of the way along the line (clamped to the ends). */
    fun at(fraction: Double): Pair<Double, Double> {
        val (leg, t) = locate(fraction)
        return Pair(a[leg] + (a[leg + 1] - a[leg]) * t, b[leg] + (b[leg + 1] - b[leg]) * t)
    }

    /** The direction of the leg [fraction] of the way along the line (not normalised). Zero-length legs point where the next one does. */
    fun heading(fraction: Double): Pair<Double, Double> {
        var (leg, _) = locate(fraction)
        while (leg < legs.size - 1 && legs[leg] < 1.0e-9) leg++
        return Pair(a[leg + 1] - a[leg], b[leg + 1] - b[leg])
    }

    private fun locate(fraction: Double): Pair<Int, Double> {
        if (length < 1.0e-9) return Pair(0, 0.0)
        var left = fraction.coerceIn(0.0, 1.0) * length
        for (i in legs.indices) {
            if (left <= legs[i] || i == legs.size - 1) return Pair(i, if (legs[i] < 1.0e-9) 0.0 else (left / legs[i]).coerceIn(0.0, 1.0))
            left -= legs[i]
        }
        return Pair(legs.size - 1, 1.0)
    }

    companion object {
        /** The yaw (degrees) of a body walking along the world's direction ([dx], [dz]): Minecraft's, 0 facing south (+z), 90 facing west. */
        fun yawOf(dx: Double, dz: Double): Float = (Math.toDegrees(atan2(dz, dx)) - 90.0).toFloat()
    }
}
