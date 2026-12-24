package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonObject
import daio7771.everytunnel.common.util.JsonFields

/**
 * A place the level saves at ([Ch2L4Level.checkpoints]): walking into [zone] takes it, once, if it lies ahead of the last one taken; a
 * death, or the menu's CONTINUE, brings the player back to [anchor]. Taking it moves the player's state on to [state] (never back). No
 * [zone]: it is taken only when the level says so, never by walking.
 */
data class Ch2L4Checkpoint(val id: String, val anchor: String, val zone: String?, val state: Ch2L4State)

/**
 * How Chapter 2's Level 4 is played, as `level.json` says: the rules, what the player has on arriving, the lamps and where the level
 * saves. Plain Kotlin, parsed by [parse]; the anchors and zones it names are checked against `anchors.json` by [Ch2L4Data].
 */
data class Ch2L4Level(
    /** The flashlight works. */
    val flashlight: Boolean,
    /** The player's steps make noise the creatures hear. */
    val noise: Boolean,
    /** On arriving from Level 3, each resource as a share of its full amount (0 to 1); a death or CONTINUE gives them all full. */
    val startBattery: Double,
    val startThirst: Double,
    val startStamina: Double,
    /** The lamps of each zone ("on", "flicker" or "off"), set whenever the level is started; zones not named keep the map's (on). */
    val lights: Map<String, String>,
    /** The last shipment's containers and the exact weight the panel wants. */
    val cargo: Ch2L4Cargo,
    /** In the order of the way; the first is the one taken on arriving. */
    val checkpoints: List<Ch2L4Checkpoint>,
    /** How the director of the Loading Dock behaves (Phase 4; every number a placeholder to tune). */
    val director: Ch2L4DirectorRules = Ch2L4DirectorRules.DEFAULT,
    /** His return on Dock 2. */
    val rematch: Ch2L4RematchRules = Ch2L4RematchRules.DEFAULT,
    /** The traps of Rowan's house (Phase 5). */
    val house: Ch2L4HouseRules = Ch2L4HouseRules.DEFAULT,
    /** Pale Man 14 in the studio (Phase 8). */
    val boss: Ch2L4BossRules = Ch2L4BossRules.DEFAULT,
) {
    fun checkpoint(id: String?): Ch2L4Checkpoint? = checkpoints.firstOrNull { it.id == id }

    /** The checkpoint ahead of [current] (null: none taken) whose zone the player is in ([inZone]), the furthest one; null if none. */
    fun checkpointAhead(current: String?, inZone: (String) -> Boolean): Ch2L4Checkpoint? {
        val taken = checkpoints.indexOfFirst { it.id == current }
        return checkpoints.withIndex().lastOrNull { (i, c) -> i > taken && c.zone != null && inZone(c.zone) }?.value
    }

    /** Every anchor and zone the file names, to check against the anchors. */
    fun anchorNames(): List<String> = checkpoints.map { it.anchor }
    fun zoneNames(): List<String> = (lights.keys + checkpoints.mapNotNull { it.zone }).distinct()

    class Result(val level: Ch2L4Level, val problems: List<String>)

    companion object {
        val LIGHT_MODES = setOf("on", "flicker", "off")

        /** What the level does without a usable file: the first checkpoint only (the offices'). */
        val DEFAULT = Ch2L4Level(
            flashlight = true, noise = true, startBattery = 1.0, startThirst = 1.0, startStamina = 1.0, lights = emptyMap(), cargo = Ch2L4Cargo.DEFAULT,
            checkpoints = listOf(Ch2L4Checkpoint("start", "start", "zone_offices", Ch2L4State.OFFICES)),
        )

        fun parse(root: JsonObject): Result {
            val f = JsonFields(root, "")
            val d = DEFAULT
            val rules = f.child("rules")
            val flashlight = rules.boolean("flashlight", d.flashlight)
            val noise = rules.boolean("noise", d.noise)
            rules.reportUnknownKeys()
            val start = f.child("start")
            val battery = start.double("battery", d.startBattery, min = 0.0, max = 1.0)
            val thirst = start.double("thirst", d.startThirst, min = 0.05, max = 1.0)
            val stamina = start.double("stamina", d.startStamina, min = 0.0, max = 1.0)
            start.reportUnknownKeys()

            val lights = linkedMapOf<String, String>()
            if (f.has("lights")) {
                val l = f.child("lights")
                for (zone in root.get("lights").takeIf { it.isJsonObject }?.asJsonObject?.keySet().orEmpty()) {
                    val mode = l.string(zone, "on")
                    if (mode in LIGHT_MODES) lights[zone] = mode else f.problems += "lights.$zone: \"$mode\" is not one of ${LIGHT_MODES.joinToString()}"
                }
            }

            var cargo = d.cargo
            if (f.has("cargo")) {
                val c = f.child("cargo")
                val weights = c.array("weights")?.mapNotNull { e -> e.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt } ?: emptyList()
                val target = c.int("target", d.cargo.target, min = 1, max = 1000)
                c.reportUnknownKeys()
                if (weights.size != Ch2L4Tasks.CONTAINER_COUNT || weights.any { it < 1 }) {
                    f.problems += "cargo.weights: expected ${Ch2L4Tasks.CONTAINER_COUNT} whole numbers of at least 1, using the defaults"
                } else {
                    val read = Ch2L4Cargo(weights, target)
                    if (read.solvable()) cargo = read else f.problems += "cargo: no choice of the containers weighs exactly $target, using the defaults"
                }
            }

            val checkpoints = if (!f.has("checkpoints")) d.checkpoints else (f.array("checkpoints")?.toList() ?: emptyList()).mapIndexedNotNull { i, e ->
                if (!e.isJsonObject) {
                    f.problems += "checkpoints[$i]: expected an object"
                    return@mapIndexedNotNull null
                }
                val c = JsonFields(e.asJsonObject, "checkpoints[$i]", f.problems)
                val id = c.requiredString("id")
                val anchor = c.requiredString("anchor")
                val zone = if (c.has("zone")) c.string("zone", "") else null
                val stateName = c.string("state", Ch2L4State.OFFICES.name)
                val state = Ch2L4State.parse(stateName)
                if (state == null) f.problems += "checkpoints[$i]: \"$stateName\" is not a state (${Ch2L4State.entries.joinToString { it.name.lowercase() }})"
                c.reportUnknownKeys()
                if (id == null || anchor == null || state == null) null else Ch2L4Checkpoint(id, anchor, zone, state)
            }
            val director = Ch2L4DirectorRules.parse(f)
            val rematch = Ch2L4RematchRules.parse(f)
            val house = Ch2L4HouseRules.parse(f)
            val boss = Ch2L4BossRules.parse(f)
            f.reportUnknownKeys()

            val problems = f.problems.toMutableList()
            if (checkpoints.isEmpty()) problems += "checkpoints: none; at least the first (the offices') is needed"
            if (checkpoints.map { it.id }.toSet().size != checkpoints.size) problems += "checkpoints: two have the same id"
            val level = Ch2L4Level(flashlight, noise, battery, thirst, stamina, lights, cargo, checkpoints.ifEmpty { d.checkpoints }, director, rematch, house, boss)
            return Result(level, problems)
        }
    }
}
