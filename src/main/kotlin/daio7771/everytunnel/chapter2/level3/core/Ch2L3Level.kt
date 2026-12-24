package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonObject
import daio7771.everytunnel.common.util.JsonFields

/**
 * A place the level saves at ([Ch2L3Level.checkpoints]): walking into [zone] takes it, once, if it lies ahead of the last one taken; a
 * death, or the menu's CONTINUE, brings the player back to [anchor]. No [zone]: it is taken only when the level says so, never by walking.
 */
data class Ch2L3Checkpoint(val id: String, val anchor: String, val zone: String?)

/**
 * How the objects of the offices behave (F2, `level.json` `objects`): how far a prop can be picked up from, and the Loot's throw: the radius
 * of the noise it makes where it lands (blocks), the wait between two throws (ticks), the speed it leaves the hand at and its gravity (the
 * arc: vanilla's thrown items fall at 0.03). F3 adds [wrongPlaceNoiseRadius]: the noise of an object put on the wrong pillar (blocks). F5.5 adds
 * [wrenchUses]: the Archivists the wrench kills before it breaks ([ArchiveWrench]).
 */
data class Ch2L3ObjectRules(
    val pickupReach: Double,
    val lootNoiseRadius: Double,
    val lootCooldownTicks: Int,
    val lootThrowSpeed: Double,
    val lootGravity: Double,
    val wrongPlaceNoiseRadius: Double = 14.0,
    val wrenchUses: Int = 3,
) {
    companion object {
        val DEFAULT = Ch2L3ObjectRules(
            pickupReach = 4.5, lootNoiseRadius = 12.0, lootCooldownTicks = 20, lootThrowSpeed = 0.9, lootGravity = 0.05, wrongPlaceNoiseRadius = 14.0, wrenchUses = 3,
        )
    }
}

/**
 * How Chapter 2's Level 3 is played, as `level.json` says: the rules, what the player has on arriving, the lamps and where the level
 * saves. Plain Kotlin, parsed by [parse]; the anchors and zones it names are checked against `anchors.json` by [Ch2L3Data].
 */
data class Ch2L3Level(
    /** The flashlight works. */
    val flashlight: Boolean,
    /** The player's steps make noise the creatures hear. */
    val noise: Boolean,
    /** On arriving from Level 2, each resource as a share of its full amount (0 to 1); a death or CONTINUE gives them all full. */
    val startBattery: Double,
    val startThirst: Double,
    val startStamina: Double,
    /** The lamps of each zone ("on", "flicker" or "off"), set whenever the level is started; zones not named keep the map's (on). */
    val lights: Map<String, String>,
    /** In the order of the way; the first is the one taken on arriving. */
    val checkpoints: List<Ch2L3Checkpoint>,
    /** The offices' objects (F2). */
    val objects: Ch2L3ObjectRules = Ch2L3ObjectRules.DEFAULT,
    /** The object each pillar takes, pillar 1 first (F3, `pillars`): six distinct puzzle objects. */
    val pillars: List<ArchiveObject> = ArchivePillars.DEFAULT_ORDER,
    /** The CRT screens (F4, `crts`): which save and which only give their hint. */
    val crts: List<Ch2L3Crt> = emptyList(),
    /** The hunters (F5, `hunters`): where they stand and how they behave. */
    val hunters: Ch2L3HunterRules = Ch2L3HunterRules.DEFAULT,
    /** The maze's red walls (F6, `redWalls`): which close behind the player, and how far past them they must be. */
    val redWalls: Ch2L3RedWallRules = Ch2L3RedWallRules.DEFAULT,
    /** The maze's hiding places (F5 revision, `hiding`): where a still player is hidden from the hunters. */
    val hiding: Ch2L3HidingRules = Ch2L3HidingRules.DEFAULT,
    /** The Unknown Guard easter egg (F5.5, `unknownGuard`): the odds, where it stands and when it goes away. */
    val unknownGuard: Ch2L3UnknownGuardRules = Ch2L3UnknownGuardRules.DEFAULT,
    /** The anchors of the maze's Distortion Clouds (F5.5, `clouds`): each lies across a long corridor while the Big Door is open. */
    val clouds: List<String> = DEFAULT_CLOUDS,
    /** The white area (F7, `whiteArea`): the teleports that chain the White Room and the six rooms, and the objects' visions. */
    val whiteArea: Ch2L3WhiteArea = Ch2L3WhiteArea.DEFAULT,
    /** What happens in the later garages (F7.5c, F7.5d, `garages`): the hunters of hall 5, the scientist of hall 6 and the window's Guard in hall 7. */
    val garages: Ch2L3GarageRules = Ch2L3GarageRules.DEFAULT,
    /** The chase (F8, `chase`): the void's wall in the last corridor. */
    val chase: Ch2L3ChaseRules? = null,
    /** The breaking floor at the Ventilation's EXIT door (F9a, `exit`): the way into the white area. */
    val exit: Ch2L3ExitRules? = null,
) {
    fun checkpoint(id: String?): Ch2L3Checkpoint? = checkpoints.firstOrNull { it.id == id }

    fun crt(id: String?): Ch2L3Crt? = crts.firstOrNull { it.id == id }

    /**
     * The anchor a death or CONTINUE brings the player back to for what the snapshot saved at [id]: a checkpoint's anchor, or a CRT's own (its id
     * is the anchor's name); null if neither (an id the level no longer has).
     */
    fun restartAnchor(id: String?): String? = checkpoint(id)?.anchor ?: crt(id)?.id

    /** The checkpoint ahead of [current] (null: none taken) whose zone the player is in ([inZone]), the furthest one; null if none. */
    fun checkpointAhead(current: String?, inZone: (String) -> Boolean): Ch2L3Checkpoint? {
        val taken = checkpoints.indexOfFirst { it.id == current }
        return checkpoints.withIndex().lastOrNull { (i, c) -> i > taken && c.zone != null && inZone(c.zone) }?.value
    }

    /** Every anchor and zone the file names, to check against the anchors. */
    fun anchorNames(): List<String> = checkpoints.map { it.anchor } + crts.map { it.id } + hunters.posts.flatMap { listOf(it.anchor) + it.patrol } + redWalls.walls + hiding.spots + unknownGuard.anchor + clouds + whiteArea.anchorNames() + garages.anchorNames() + (chase?.anchorNames() ?: emptyList()) + (exit?.anchorNames() ?: emptyList())
    fun zoneNames(): List<String> = (lights.keys + checkpoints.mapNotNull { it.zone } + garages.zoneNames() + (chase?.zoneNames() ?: emptyList()) + (exit?.zoneNames() ?: emptyList())).distinct()

    class Result(val level: Ch2L3Level, val problems: List<String>)

    companion object {
        val LIGHT_MODES = setOf("on", "flicker", "off")

        /** The maze's two clouds, as the jar names them. */
        val DEFAULT_CLOUDS = listOf("cloud_maze_1", "cloud_maze_2")

        /** What the level does without a usable file: the reception's checkpoint only. */
        val DEFAULT = Ch2L3Level(
            flashlight = true, noise = true, startBattery = 1.0, startThirst = 1.0, startStamina = 1.0, lights = emptyMap(),
            checkpoints = listOf(Ch2L3Checkpoint("reception", "reception_wake", "zone_reception")),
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

            val checkpoints = if (!f.has("checkpoints")) d.checkpoints else (f.array("checkpoints")?.toList() ?: emptyList()).mapIndexedNotNull { i, e ->
                if (!e.isJsonObject) {
                    f.problems += "checkpoints[$i]: expected an object"
                    return@mapIndexedNotNull null
                }
                val c = JsonFields(e.asJsonObject, "checkpoints[$i]", f.problems)
                val id = c.requiredString("id")
                val anchor = c.requiredString("anchor")
                val zone = if (c.has("zone")) c.string("zone", "") else null
                c.reportUnknownKeys()
                if (id == null || anchor == null) null else Ch2L3Checkpoint(id, anchor, zone)
            }

            val o = f.child("objects")
            val od = Ch2L3ObjectRules.DEFAULT
            val objects = Ch2L3ObjectRules(
                pickupReach = o.double("pickupReach", od.pickupReach, min = 1.0, max = 6.0),
                lootNoiseRadius = o.double("lootNoiseRadius", od.lootNoiseRadius, min = 1.0, max = 64.0),
                lootCooldownTicks = o.int("lootCooldownTicks", od.lootCooldownTicks, min = 0, max = 200),
                lootThrowSpeed = o.double("lootThrowSpeed", od.lootThrowSpeed, min = 0.1, max = 3.0),
                lootGravity = o.double("lootGravity", od.lootGravity, min = 0.0, max = 0.2),
                wrongPlaceNoiseRadius = o.double("wrongPlaceNoiseRadius", od.wrongPlaceNoiseRadius, min = 1.0, max = 64.0),
                wrenchUses = o.int("wrenchUses", od.wrenchUses, min = 1, max = 20),
            )
            o.reportUnknownKeys()

            // The pillars: the id of the object each takes. A list with anything wrong in it is reported and the plan's order is used.
            var pillars = ArchivePillars.DEFAULT_ORDER
            if (f.has("pillars")) {
                val ids = f.array("pillars")?.toList()?.map { e -> if (e.isJsonPrimitive && e.asJsonPrimitive.isString) e.asString else null } ?: emptyList()
                val found = ids.map { id -> id?.let { ArchiveObject.byId(it) } }
                if (found.any { it == null }) {
                    f.problems += "pillars: ${ids.filterIndexed { i, _ -> found[i] == null }.joinToString { "\"$it\"" }} is not an object (${ArchiveObject.entries.filter { !it.loot }.joinToString { it.id }})"
                } else {
                    val order = found.filterNotNull()
                    val bad = ArchivePillars.problems(order)
                    if (bad.isEmpty()) pillars = order else f.problems += bad
                }
            }

            // The CRT screens: [{"id": "crt_theater", "saves": true}, ...]. A bad entry is reported and left out.
            val crts = ArrayList<Ch2L3Crt>()
            if (f.has("crts")) {
                (f.array("crts")?.toList() ?: emptyList()).forEachIndexed { i, e ->
                    if (!e.isJsonObject) {
                        f.problems += "crts[$i]: expected an object"
                        return@forEachIndexed
                    }
                    val c = JsonFields(e.asJsonObject, "crts[$i]", f.problems)
                    val id = c.requiredString("id")
                    val saves = c.boolean("saves", true)
                    c.reportUnknownKeys()
                    if (id == null) return@forEachIndexed
                    if (crts.any { it.id == id }) f.problems += "crts[$i]: \"$id\" is listed twice" else crts += Ch2L3Crt(id, saves)
                }
            }
            val hunters = Ch2L3HunterRules.parse(f)
            val redWalls = Ch2L3RedWallRules.parse(f)
            val hiding = Ch2L3HidingRules.parse(f)
            val unknownGuard = Ch2L3UnknownGuardRules.parse(f)
            val clouds = if (f.has("clouds")) f.stringList("clouds") else DEFAULT_CLOUDS
            val whiteArea = Ch2L3WhiteArea.parse(f)
            val garages = Ch2L3GarageRules.parse(f)
            val chase = Ch2L3ChaseRules.parse(f)
            val exit = Ch2L3ExitRules.parse(f)
            f.reportUnknownKeys()

            val problems = f.problems.toMutableList()
            if (checkpoints.isEmpty()) problems += "checkpoints: none; at least the reception's is needed"
            if (checkpoints.map { it.id }.toSet().size != checkpoints.size) problems += "checkpoints: two have the same id"
            val level = Ch2L3Level(flashlight, noise, battery, thirst, stamina, lights, checkpoints.ifEmpty { d.checkpoints }, objects, pillars, crts, hunters, redWalls, hiding, unknownGuard, clouds, whiteArea, garages, chase, exit)
            return Result(level, problems)
        }
    }
}
