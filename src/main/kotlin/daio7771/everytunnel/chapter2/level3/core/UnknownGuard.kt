package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields

/**
 * The Unknown Guard's rules (F5.5, `level.json` `unknownGuard`): the easter egg that may stand far off in the maze, all black with white dead eyes and a
 * grin, watching. [chance] is the odds, per game, that it is there at all; it stands at the anchor named [anchor] and goes away without a trace when the
 * player comes within [vanishDistance] blocks of it, or has stared at it (looking within [stareDegrees] of it, with a clear line) for [stareSeconds].
 */
data class Ch2L3UnknownGuardRules(
    val anchor: String,
    val chance: Double,
    val vanishDistance: Double,
    val stareSeconds: Double,
    val stareDegrees: Double,
) {
    companion object {
        /** One game in six. */
        val DEFAULT = Ch2L3UnknownGuardRules(anchor = "unknown_guard", chance = 1.0 / 6.0, vanishDistance = 6.0, stareSeconds = 4.0, stareDegrees = 14.0)

        /** Reads `unknownGuard` of the level's top-level fields [top] (problems go to its list); a missing block is [DEFAULT]. */
        fun parse(top: JsonFields): Ch2L3UnknownGuardRules {
            val d = DEFAULT
            if (!top.has("unknownGuard")) return d
            val f = top.child("unknownGuard")
            val rules = Ch2L3UnknownGuardRules(
                anchor = f.string("anchor", d.anchor),
                chance = f.double("chance", d.chance, min = 0.0, max = 1.0),
                vanishDistance = f.double("vanishDistance", d.vanishDistance, min = 1.0, max = 48.0),
                stareSeconds = f.double("stareSeconds", d.stareSeconds, min = 0.5, max = 60.0),
                stareDegrees = f.double("stareDegrees", d.stareDegrees, min = 1.0, max = 90.0),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/**
 * What the Unknown Guard decides, tick by tick: it only waits to be looked at. Plain Kotlin; `platform.UnknownGuardEntity` works out how far the nearest
 * player is, how far off its gaze is and whether they see it, and acts on the answer (it goes away).
 */
class UnknownGuardWatch {

    private var stare = 0

    /** True when it goes away this tick: the player is [distance] blocks off, their gaze [angleOff] degrees from it, and [seen] says they have a clear line to it. */
    fun tick(rules: Ch2L3UnknownGuardRules, distance: Double, angleOff: Double, seen: Boolean): Boolean {
        if (distance <= rules.vanishDistance) return true
        stare = if (seen && angleOff <= rules.stareDegrees) stare + 1 else (stare - 1).coerceAtLeast(0)
        return stare >= stareTicks(rules)
    }

    fun reset() {
        stare = 0
    }

    companion object {
        fun stareTicks(rules: Ch2L3UnknownGuardRules): Int = Math.round(rules.stareSeconds * 20.0).toInt()

        /** Whether it is there this game, for a [roll] drawn between 0 and 1. */
        fun appears(roll: Double, rules: Ch2L3UnknownGuardRules): Boolean = roll < rules.chance
    }
}
