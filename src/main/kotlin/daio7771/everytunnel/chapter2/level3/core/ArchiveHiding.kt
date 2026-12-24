package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.util.JsonFields
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The maze's hiding places (F5 revision, `level.json` `hiding`): each is named by an anchor of `anchors.json` (`hide_1..10`, the middle of a one-block
 * recess in a maze wall, between two stacks of archive boxes). A player who stands inside one ([radius] blocks of its middle) and stays still for [stillSeconds] is
 * hidden: the hunters do not see them, whatever the distance, unless one stands within [findDistance] blocks (it bumps into them). What the player
 * does in or just outside a hiding place makes no sound for the hunters ([quietRadius] blocks round its middle). Every number is a placeholder to tune
 * in the test.
 */
data class Ch2L3HidingRules(
    val spots: List<String>,
    val radius: Double,
    val stillSeconds: Double,
    val findDistance: Double,
    val quietRadius: Double,
) {
    companion object {
        val DEFAULT = Ch2L3HidingRules((1..10).map { "hide_$it" }, radius = 0.8, stillSeconds = 0.5, findDistance = 1.2, quietRadius = 1.6)

        /** Reads `hiding` of the level's top-level fields [top] (problems go to its list); a missing block is [DEFAULT]. */
        fun parse(top: JsonFields): Ch2L3HidingRules {
            val d = DEFAULT
            if (!top.has("hiding")) return d
            val f = top.child("hiding")
            var spots = d.spots
            if (f.has("spots")) {
                val ids = f.array("spots")?.toList()?.map { e -> if (e.isJsonPrimitive && e.asJsonPrimitive.isString) e.asString else null } ?: emptyList()
                if (ids.any { it == null }) {
                    top.problems += "hiding.spots: every spot is an anchor's name (a string)"
                } else if (ids.toSet().size != ids.size) {
                    top.problems += "hiding.spots: a spot is listed twice"
                } else {
                    spots = ids.filterNotNull()
                }
            }
            val rules = Ch2L3HidingRules(
                spots = spots,
                radius = f.double("radius", d.radius, min = 0.2, max = 3.0),
                stillSeconds = f.double("stillSeconds", d.stillSeconds, min = 0.0, max = 10.0),
                findDistance = f.double("findDistance", d.findDistance, min = 0.5, max = 6.0),
                quietRadius = f.double("quietRadius", d.quietRadius, min = 0.2, max = 6.0),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/**
 * Whether a player is hidden, from where the hiding places are and how long the player has not moved. Plain Kotlin, no Minecraft types. One [Stillness]
 * follows every player; asking again within the same tick changes nothing, so every hunter may ask.
 */
object ArchiveHiding {

    /** Moving less than this (blocks, since the last time they counted as moving) is standing still. */
    const val MOVE_TOLERANCE = 0.12

    /** Vertical band of a hiding place: a player on another floor is not in it. */
    const val HEIGHT_BAND = 1.5

    /** Whether ([px], [py], [pz]) is inside the hiding place whose middle is [spot]. */
    fun inside(rules: Ch2L3HidingRules, spot: Position, px: Double, py: Double, pz: Double): Boolean =
        hypot(px - spot.x, pz - spot.z) <= rules.radius && abs(py - spot.y) <= HEIGHT_BAND

    fun insideAny(rules: Ch2L3HidingRules, spots: List<Position>, px: Double, py: Double, pz: Double): Boolean =
        spots.any { inside(rules, it, px, py, pz) }

    /** Whether a noise made at ([x], [z]) is within [Ch2L3HidingRules.quietRadius] of a hiding place's middle: the hunters do not hear it. */
    fun muffled(rules: Ch2L3HidingRules, spots: List<Position>, x: Double, z: Double): Boolean =
        spots.any { hypot(x - it.x, z - it.z) <= rules.quietRadius }

    /** Hidden: inside a hiding place and not moved for [Ch2L3HidingRules.stillSeconds]. */
    fun hidden(rules: Ch2L3HidingRules, spots: List<Position>, stillness: Stillness, id: UUID, now: Long, at: Position): Boolean {
        // Always followed, inside or not, so that the time still counts from when they stopped, not from a visit long ago.
        val still = stillness.stillTicks(id, now, at)
        return insideAny(rules, spots, at.x, at.y, at.z) && still >= ArchiveHunterBrain.ticks(rules.stillSeconds)
    }

    /** How long each player has stood still (within [MOVE_TOLERANCE] of where they last counted as moving). */
    class Stillness {
        private class Mark(var at: Position, var since: Long)

        private val marks = HashMap<UUID, Mark>()

        /** Ticks the player [id] has not moved, as of [now] at [at] (a player seen for the first time has not been still yet). */
        fun stillTicks(id: UUID, now: Long, at: Position): Long {
            val mark = marks[id]
            if (mark == null) {
                marks[id] = Mark(at, now)
                return 0L
            }
            if (hypot(at.x - mark.at.x, at.z - mark.at.z) > MOVE_TOLERANCE || abs(at.y - mark.at.y) > MOVE_TOLERANCE) {
                mark.at = at
                mark.since = now
                return 0L
            }
            return (now - mark.since).coerceAtLeast(0L)
        }

        fun forget(id: UUID) {
            marks.remove(id)
        }

        fun clear() = marks.clear()
    }
}
