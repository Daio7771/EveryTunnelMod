package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * One hop of the white area's chain (F7, `level.json` `whiteArea.hops`): stepping on the anchor [from] takes the player to the anchor [to].
 *
 * The three times are the hop's own, or the area's when null ([Ch2L3WhiteArea.fadeOutSeconds], [Ch2L3WhiteArea.fadeInSeconds]): [fadeOutSeconds] the screen takes
 * to turn white, [holdSeconds] the player is kept still and blind in the white once they have arrived (0 for none: the white goes away at once), and [fadeInSeconds]
 * the white takes to go away (F7.5: the fall down the garages' hole holds six seconds).
 *
 * [radius] is how near [from] the player must be to start it, or the area's [Ch2L3WhiteArea.hopRadius] when null (F9a: the duct's pit is seven blocks long, so the
 * fall into it starts within four of its middle). [title] is a lang key shown in large letters once the white has gone away (F9a: "The Tesseract" on arriving in
 * the first garage), or null for none.
 */
data class Ch2L3Hop(
    val from: String,
    val to: String,
    val fadeOutSeconds: Double? = null,
    val holdSeconds: Double = 0.0,
    val fadeInSeconds: Double? = null,
    val radius: Double? = null,
    val title: String? = null,
)

/**
 * How the white area's teleports and doors behave (F7 and F7.5, `level.json` `whiteArea`): [hopRadius] (blocks, on the floor plane) says how near an anchor the
 * player must be to start a hop, [fadeOutSeconds] and [fadeInSeconds] are the white fade either side of the jump, [cooldownSeconds] how long a teleport cannot start
 * again after one arrived, and [doors] the plan's gates the player opens with a click (the White Room's door and the last room's). Every number is a placeholder
 * to tune in the test.
 */
data class Ch2L3WhiteArea(
    val hopRadius: Double,
    val fadeOutSeconds: Double,
    val fadeInSeconds: Double,
    val cooldownSeconds: Double,
    val hops: List<Ch2L3Hop>,
    val doors: List<String>,
) {
    /** Every anchor the block names, to check against the anchors. */
    fun anchorNames(): List<String> = hops.flatMap { listOf(it.from, it.to) }

    /** The seconds [hop]'s screen takes to turn white. */
    fun fadeOut(hop: Ch2L3Hop): Double = hop.fadeOutSeconds ?: fadeOutSeconds

    /** The seconds [hop]'s white takes to go away. */
    fun fadeIn(hop: Ch2L3Hop): Double = hop.fadeInSeconds ?: fadeInSeconds

    /** How near its `from` anchor the player must be to start [hop] (blocks, on the floor plane). */
    fun radius(hop: Ch2L3Hop): Double = hop.radius ?: hopRadius

    companion object {
        /** No teleports and no doors: what the level does without a usable file. */
        val DEFAULT = Ch2L3WhiteArea(hopRadius = 1.2, fadeOutSeconds = 0.5, fadeInSeconds = 0.5, cooldownSeconds = 1.5, hops = emptyList(), doors = emptyList())

        /** Reads `whiteArea` of the level's top-level fields [top] (problems go to its list); a missing block is [DEFAULT]. A bad entry is reported and left out. */
        fun parse(top: JsonFields): Ch2L3WhiteArea {
            val d = DEFAULT
            if (!top.has("whiteArea")) return d
            val f = top.child("whiteArea")
            val hops = ArrayList<Ch2L3Hop>()
            f.array("hops")?.forEachIndexed { i, e ->
                if (!e.isJsonObject) {
                    top.problems += "whiteArea.hops[$i]: expected an object"
                    return@forEachIndexed
                }
                val h = JsonFields(e.asJsonObject, "whiteArea.hops[$i]", top.problems)
                val from = h.requiredString("from")
                val to = h.requiredString("to")
                val out = if (h.has("fadeOutSeconds")) h.double("fadeOutSeconds", d.fadeOutSeconds, min = 0.0, max = 10.0) else null
                val hold = h.double("holdSeconds", 0.0, min = 0.0, max = 30.0)
                val back = if (h.has("fadeInSeconds")) h.double("fadeInSeconds", d.fadeInSeconds, min = 0.0, max = 10.0) else null
                val radius = if (h.has("radius")) h.double("radius", d.hopRadius, min = 0.3, max = 6.0) else null
                val title = if (h.has("title")) h.requiredString("title") else null
                h.reportUnknownKeys()
                if (from == null || to == null) return@forEachIndexed
                if (hops.any { it.from == from }) top.problems += "whiteArea.hops[$i]: \"$from\" already takes the player somewhere" else hops += Ch2L3Hop(from, to, out, hold, back, radius, title)
            }
            val doors = f.stringList("doors")
            doors.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { top.problems += "whiteArea.doors: \"$it\" is listed twice" }
            val rules = Ch2L3WhiteArea(
                hopRadius = f.double("hopRadius", d.hopRadius, min = 0.3, max = 4.0),
                fadeOutSeconds = f.double("fadeOutSeconds", d.fadeOutSeconds, min = 0.0, max = 5.0),
                fadeInSeconds = f.double("fadeInSeconds", d.fadeInSeconds, min = 0.0, max = 5.0),
                cooldownSeconds = f.double("cooldownSeconds", d.cooldownSeconds, min = 0.0, max = 10.0),
                hops = hops,
                doors = doors.distinct(),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/**
 * The white area's rules as plain code (F7, F7.5): which hop a player's place starts. The world (the fade, the jump, the screen, the doors) is
 * `platform.Ch2L3Teleports` and `platform.Ch2L3WhiteDoors`.
 */
object ArchiveTeleports {

    /** An anchor's name and where it is. */
    data class Spot(val id: String, val x: Double, val y: Double, val z: Double)

    /** How far above or below an anchor still counts as being at it (blocks). */
    const val VERTICAL = 2.0

    /** The ticks of a [seconds] long wait, at least one when [seconds] is more than nothing. */
    fun ticks(seconds: Double): Int = if (seconds <= 0.0) 0 else maxOf(1, Math.round(seconds * 20.0).toInt())

    /** Whether ([x], [y], [z]) is within [radius] of [spot] on the floor plane and no more than [VERTICAL] above or below it. */
    fun near(spot: Spot, x: Double, y: Double, z: Double, radius: Double): Boolean {
        if (abs(y - spot.y) > VERTICAL) return false
        val dx = x - spot.x
        val dz = z - spot.z
        return sqrt(dx * dx + dz * dz) <= radius
    }

    /** The hop whose `from` anchor ([spots] finds it by name) the player at ([x], [y], [z]) stands on, the nearest if two overlap; null if none. */
    fun hopAt(rules: Ch2L3WhiteArea, spots: (String) -> Spot?, x: Double, y: Double, z: Double): Ch2L3Hop? =
        rules.hops.mapNotNull { hop -> spots(hop.from)?.takeIf { near(it, x, y, z, rules.radius(hop)) }?.let { hop to distance(it, x, z) } }
            .minByOrNull { (_, d) -> d }?.first

    private fun distance(s: Spot, x: Double, z: Double): Double = sqrt((s.x - x) * (s.x - x) + (s.z - z) * (s.z - z))
}
