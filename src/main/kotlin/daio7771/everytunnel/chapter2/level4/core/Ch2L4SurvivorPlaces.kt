package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import kotlin.math.abs
import kotlin.random.Random

/**
 * Where the survivors stand (the level's Phase 6): the old workers, black with purple eyes, who only watch. [PER_NOOK] in each of the corridor's side
 * nooks and [PER_SIDE] loose against each of its two walls, clear of the nooks' mouths; the one in the middle of the last nook holds the sign. Among
 * them, to fill the place, smaller ones: [SMALL_PER_NOOK] in each nook and [SMALL_LOOSE] in front of the walls. Laid out from the level's anchors with a
 * fixed seed, so they stand the same every time. Plain Kotlin, unit tested; the scene is `platform.Ch2L4Survivors`.
 */
object Ch2L4SurvivorPlaces {

    const val NOOKS = 5
    const val PER_NOOK = 5
    const val PER_SIDE = 10
    const val SMALL_PER_NOOK = 2
    const val SMALL_LOOSE = 25

    /** A small one's size, of a whole one's. */
    const val SMALL_MIN = 0.5f
    const val SMALL_MAX = 0.66f

    /** How many sets of rags there are (the model's textures). */
    const val VARIANTS = 3

    /** One survivor: where its feet are, the way its body faces (Minecraft's yaw), its rags, whether it holds the sign and its size. */
    data class Spot(val at: Position, val yaw: Float, val variant: Int, val sign: Boolean = false, val scale: Float = 1f)

    /** A nook's middle and the yaw from it out into the corridor (0 south, 180 north). */
    data class Nook(val at: Position, val yaw: Float)

    /** From the corridor's middle to a survivor against a wall (the corridor is 7 wide). */
    private const val WALL = 3.05

    /** Half a nook's mouth, and a little more: nobody stands against the wall this near a nook's middle. */
    private const val MOUTH = 2.4

    private const val END_MARGIN = 1.2

    /** (sideways, towards the corridor) from a nook's middle. */
    private val IN_NOOK = listOf(-1.3 to -0.8, 0.0 to -0.8, 1.3 to -0.8, -0.75 to 0.55, 0.75 to 0.55)
    private val IN_LAST_NOOK = listOf(-1.3 to -0.8, 0.0 to -0.8, 1.3 to -0.8, -1.35 to 0.55, 0.0 to 0.8)
    private val SMALL_IN_NOOK = listOf(-1.45 to 0.55, 1.45 to 0.55)
    private val SMALL_IN_LAST_NOOK = listOf(1.35 to 0.55, -0.65 to -0.1)

    /** From the corridor's middle to a small one in front of a wall. */
    private const val SMALL_WALL = 2.35

    /** [nooks] in the order the player passes them (the last one gets the sign); [start] and [end] the corridor's two ends, on its middle line. */
    fun all(nooks: List<Nook>, start: Position, end: Position): List<Spot> {
        val random = Random(SEED)
        val spots = ArrayList<Spot>()
        for ((n, nook) in nooks.withIndex()) {
            val last = n == nooks.lastIndex
            val forward = if (nook.yaw == 0f) 1.0 else -1.0
            for ((i, place) in (if (last) IN_LAST_NOOK else IN_NOOK).withIndex()) {
                val sign = last && i == PER_NOOK - 1
                val turn = if (sign) 0f else random.nextInt(-14, 15).toFloat()
                spots += Spot(
                    Position(nook.at.x + place.first, nook.at.y, nook.at.z + place.second * forward),
                    nook.yaw + turn, random.nextInt(VARIANTS), sign,
                )
            }
        }
        for (side in listOf(-1.0, 1.0)) {
            val mouths = nooks.filter { (it.at.z - start.z) * side > 0 }.map { it.at.x }
            val free = generateSequence(start.x + END_MARGIN) { it + STEP }.takeWhile { it <= end.x - END_MARGIN }
                .filter { x -> mouths.none { abs(x - it) < MOUTH } }.toList()
            if (free.isEmpty()) continue
            for (i in 0 until PER_SIDE) {
                // One to each tenth of the free wall, a little to either side of its middle.
                val slot = (i + 0.5 + random.nextDouble(-0.2, 0.2)) * free.size / PER_SIDE
                val x = free[slot.toInt().coerceIn(0, free.lastIndex)]
                val inward = if (side < 0) 0f else 180f
                spots += Spot(Position(x, start.y, start.z + side * WALL), inward + random.nextInt(-30, 31), random.nextInt(VARIANTS))
            }
        }
        addSmall(spots, nooks, start, end)
        return spots
    }

    private fun addSmall(spots: MutableList<Spot>, nooks: List<Nook>, start: Position, end: Position) {
        // Its own generator: the whole ones stand where they always have.
        val random = Random(SEED + 1)
        fun size() = SMALL_MIN + random.nextFloat() * (SMALL_MAX - SMALL_MIN)
        for ((n, nook) in nooks.withIndex()) {
            val forward = if (nook.yaw == 0f) 1.0 else -1.0
            for (place in if (n == nooks.lastIndex) SMALL_IN_LAST_NOOK else SMALL_IN_NOOK) {
                val at = Position(nook.at.x + place.first, nook.at.y, nook.at.z + place.second * forward)
                spots += Spot(at, nook.yaw + random.nextInt(-25, 26), random.nextInt(VARIANTS), scale = size())
            }
        }
        val length = end.x - start.x - 2 * END_MARGIN
        for ((index, side) in listOf(-1.0, 1.0).withIndex()) {
            val count = (SMALL_LOOSE + index) / 2
            for (i in 0 until count) {
                val x = start.x + END_MARGIN + (i + 0.5 + random.nextDouble(-0.2, 0.2)) * length / count
                val inward = if (side < 0) 0f else 180f
                spots += Spot(Position(x, start.y, start.z + side * SMALL_WALL), inward + random.nextInt(-35, 36), random.nextInt(VARIANTS), scale = size())
            }
        }
    }

    private const val STEP = 0.25
    private const val SEED = 6145
}
