package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The maze's red walls (F6, `level.json` `redWalls`): each wall is named by an anchor of `anchors.json` (the middle of the opening it closes; its yaw
 * is the direction the way to the ventilation crosses it) and by the plan's gate of the same name (open as built, iron bars when shut). A wall
 * closes once the player has crossed its opening: when they stand more than [closeDistance] blocks beyond it along that direction, no further than
 * [reach] and within [sideReach] blocks of its axis (the cell on the far side). The numbers are placeholders to tune in the test.
 */
data class Ch2L3RedWallRules(
    val walls: List<String>,
    val closeDistance: Double,
    val reach: Double,
    val sideReach: Double,
) {
    companion object {
        val DEFAULT = Ch2L3RedWallRules(listOf("redwall_1", "redwall_2", "redwall_3"), closeDistance = 2.5, reach = 7.0, sideReach = 2.5)

        /** Reads `redWalls` of the level's top-level fields [top] (problems go to its list); a missing block is [DEFAULT]. */
        fun parse(top: JsonFields): Ch2L3RedWallRules {
            val d = DEFAULT
            if (!top.has("redWalls")) return d
            val f = top.child("redWalls")
            var walls = d.walls
            if (f.has("walls")) {
                val ids = f.array("walls")?.toList()?.map { e -> if (e.isJsonPrimitive && e.asJsonPrimitive.isString) e.asString else null } ?: emptyList()
                if (ids.any { it == null }) {
                    top.problems += "redWalls.walls: every wall is an anchor's name (a string)"
                } else if (ids.toSet().size != ids.size) {
                    top.problems += "redWalls.walls: a wall is listed twice"
                } else {
                    walls = ids.filterNotNull()
                }
            }
            val rules = Ch2L3RedWallRules(
                walls = walls,
                closeDistance = f.double("closeDistance", d.closeDistance, min = 0.5, max = 10.0),
                reach = f.double("reach", d.reach, min = 1.0, max = 20.0),
                sideReach = f.double("sideReach", d.sideReach, min = 0.5, max = 10.0),
            )
            f.reportUnknownKeys()
            if (rules.reach <= rules.closeDistance) top.problems += "redWalls: reach must be more than closeDistance"
            return rules
        }
    }
}

/**
 * The maze's red walls worked out from Level 3's counters alone, as [ArchivePillars] does for the pillars: a closed wall is the counter
 * `<wall>_closed` = 1, a counter that is inside the checkpoint's snapshot, so a death takes back the walls closed since, and the world follows
 * the counters ([Ch2L3RedWalls] keeps the gates as they say). Plain Kotlin, no Minecraft types.
 */
object ArchiveRedWalls {

    /** The counter that says wall [wall] is closed. */
    fun counter(wall: String): String = "${wall}_closed"

    fun isClosed(counters: Map<String, Int>, wall: String): Boolean = (counters[counter(wall)] ?: 0) > 0

    /** How many of [rules]' walls are closed. */
    fun closedCount(counters: Map<String, Int>, rules: Ch2L3RedWallRules): Int = rules.walls.count { isClosed(counters, it) }

    /**
     * The player at ([px], [pz]) has crossed the wall whose opening is at ([wx], [wz]) and whose way through runs along [yawDegrees] (Minecraft's yaw:
     * 0 south, 90 west, 180 north, 270 east): they are beyond it by more than `closeDistance` and no more than `reach`, near its axis.
     */
    fun crossed(rules: Ch2L3RedWallRules, wx: Double, wz: Double, yawDegrees: Float, px: Double, pz: Double): Boolean {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val fx = -sin(yaw)
        val fz = cos(yaw)
        val dx = px - wx
        val dz = pz - wz
        val along = dx * fx + dz * fz
        val side = abs(dx * fz - dz * fx)
        return along > rules.closeDistance && along <= rules.reach && side <= rules.sideReach
    }
}
