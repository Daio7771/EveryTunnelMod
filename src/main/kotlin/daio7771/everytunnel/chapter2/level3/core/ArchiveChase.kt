package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.hypot

/** A box lane coming down from the ceiling across the corridor (F8c): [lanes] are the cells across its width (0 is the zone's low side) that [along] blocks from the start get a box. */
data class Ch2L3ChaseFall(val along: Double, val lanes: List<Int>)

/**
 * The chase at the end of The Archives (F8, `level.json` `chase`): when a player stands in [zone] (they arrive at [startAnchor], checkpoint 5) a wall of void
 * ([ArchiveChase.front]) starts [startDelaySeconds] later at [headStart] blocks behind them and comes along the corridor towards [endAnchor], swallowing everything it
 * passes. It starts at [speed] blocks a second and speeds up evenly to [topSpeed] over [rampSeconds] (no ramp when they are the same or the ramp is 0). A player it reaches
 * ([ArchiveChase.caught], within [killMargin] blocks of its face) dies and starts again at the checkpoint. [falls] are boxes that come down from the ceiling across some lanes
 * of the corridor as the player gets within [fallLead] blocks of them. The corridor runs from [startAnchor] to [endAnchor] on the floor plane; every number is a placeholder
 * to tune in the test.
 */
data class Ch2L3ChaseRules(
    val zone: String,
    val startAnchor: String,
    val endAnchor: String,
    val speed: Double,
    val headStart: Double,
    val startDelaySeconds: Double,
    val killMargin: Double,
    val topSpeed: Double = speed,
    val rampSeconds: Double = 0.0,
    val fallLead: Double = 9.0,
    val falls: List<Ch2L3ChaseFall> = emptyList(),
) {
    fun anchorNames(): List<String> = listOf(startAnchor, endAnchor)

    fun zoneNames(): List<String> = listOf(zone)

    companion object {
        /** Reads `chase` of the level's top-level fields [top] (problems go to its list); null if the block is missing or lacks its zone or anchors. */
        fun parse(top: JsonFields): Ch2L3ChaseRules? {
            if (!top.has("chase")) return null
            val f = top.child("chase")
            val zone = f.requiredString("zone")
            val start = f.requiredString("startAnchor")
            val end = f.requiredString("endAnchor")
            val speed = f.double("speed", 4.0, min = 0.5, max = 12.0)
            val topSpeed = f.double("topSpeed", speed, min = 0.5, max = 12.0)
            val ramp = f.double("rampSeconds", 0.0, min = 0.0, max = 600.0)
            val headStart = f.double("headStart", 9.0, min = 0.0, max = 60.0)
            val delay = f.double("startDelaySeconds", 2.0, min = 0.0, max = 30.0)
            val margin = f.double("killMargin", 0.5, min = 0.0, max = 4.0)
            val lead = f.double("fallLead", 9.0, min = 1.0, max = 40.0)
            val falls = ArrayList<Ch2L3ChaseFall>()
            (f.array("falls")?.toList() ?: emptyList()).forEachIndexed { i, e ->
                if (!e.isJsonObject) {
                    top.problems += "chase.falls[$i]: expected an object"
                    return@forEachIndexed
                }
                val g = JsonFields(e.asJsonObject, "chase.falls[$i]", top.problems)
                val along = g.double("along", -1.0, min = 0.0, max = 2000.0)
                val lanes = (g.array("lanes")?.toList() ?: emptyList()).mapNotNull { l ->
                    if (l.isJsonPrimitive && l.asJsonPrimitive.isNumber && l.asDouble == l.asInt.toDouble() && l.asInt in 0..31) l.asInt else null
                }.distinct().sorted()
                g.reportUnknownKeys()
                if (along < 0.0 || lanes.isEmpty()) top.problems += "chase.falls[$i]: needs an \"along\" and at least one lane (0 to 31)" else falls += Ch2L3ChaseFall(along, lanes)
            }
            f.reportUnknownKeys()
            return if (zone == null || start == null || end == null) null else Ch2L3ChaseRules(zone, start, end, speed, headStart, delay, margin, topSpeed, ramp, lead, falls)
        }
    }
}

/**
 * The chase as plain code (F8): where the wall of void is, who it has caught, which cells it has passed. Distances are measured along the corridor, from the start
 * anchor towards the end anchor (negative behind the start). The world (the blocks, the particles, the death) is `platform.Ch2L3Chase`.
 */
object ArchiveChase {

    /** The unit direction on the floor plane from ([sx], [sz]) to ([ex], [ez]), or null if they are the same place. */
    fun direction(sx: Double, sz: Double, ex: Double, ez: Double): Pair<Double, Double>? {
        val length = hypot(ex - sx, ez - sz)
        return if (length < 1e-6) null else Pair((ex - sx) / length, (ez - sz) / length)
    }

    /** How far along the corridor the point ([x], [z]) is: its distance from the start ([sx], [sz]) in the direction ([dx], [dz]). */
    fun along(sx: Double, sz: Double, dx: Double, dz: Double, x: Double, z: Double): Double = (x - sx) * dx + (z - sz) * dz

    /** The ticks the wall waits before it begins to move. */
    fun delayTicks(rules: Ch2L3ChaseRules): Int = ArchiveTeleports.ticks(rules.startDelaySeconds)

    /** How fast the wall goes [seconds] after it began to move, in blocks a second: [Ch2L3ChaseRules.speed], rising evenly to [Ch2L3ChaseRules.topSpeed] over the ramp. */
    fun speedAt(rules: Ch2L3ChaseRules, seconds: Double): Double = when {
        rules.rampSeconds <= 0.0 -> rules.speed
        seconds >= rules.rampSeconds -> rules.topSpeed
        else -> rules.speed + (rules.topSpeed - rules.speed) * seconds / rules.rampSeconds
    }

    /** Where the face of the wall is [ticks] after it began to move: [Ch2L3ChaseRules.headStart] behind the start, then the blocks the speed (and its ramp) cover. */
    fun front(rules: Ch2L3ChaseRules, ticks: Int): Double {
        val s = ticks / 20.0
        val ramp = rules.rampSeconds
        if (ramp <= 0.0 || rules.topSpeed == rules.speed) return -rules.headStart + rules.speed * s
        val rising = minOf(s, ramp)
        val covered = rules.speed * rising + (rules.topSpeed - rules.speed) * rising * rising / (2.0 * ramp) + rules.topSpeed * (s - rising)
        return -rules.headStart + covered
    }

    /** The falls whose time has come for a player [playerAlong] the corridor: those [Ch2L3ChaseRules.fallLead] blocks or less ahead, not yet done (their indices in [Ch2L3ChaseRules.falls]). */
    fun fallsDue(rules: Ch2L3ChaseRules, playerAlong: Double, done: Set<Int>): List<Int> =
        rules.falls.indices.filter { it !in done && playerAlong >= rules.falls[it].along - rules.fallLead }

    /** Whether a player [playerAlong] along the corridor is caught by a wall whose face is at [front]. */
    fun caught(rules: Ch2L3ChaseRules, front: Double, playerAlong: Double): Boolean = playerAlong <= front + rules.killMargin

    /** Whether the cell whose centre is [cellAlong] along the corridor has been passed by a wall at [front] and not by one at [last]. */
    fun newlySwallowed(cellAlong: Double, last: Double, front: Double): Boolean = cellAlong > last && cellAlong <= front

    // --- what the player feels (F8c-2): plain numbers for the client's effects ----------------------------------------------------------------------------------------

    /** The lead a player has: how many blocks their position [playerAlong] is ahead of the wall's face at [front]. */
    fun lead(front: Double, playerAlong: Double): Double = playerAlong - front

    /** The share (0 to 1) of the way from "far" ([far] blocks of lead or more) to "on top of you" ([near] blocks or less) that a [lead] is. */
    private fun closeness(lead: Double, far: Double, near: Double): Double = ((far - lead) / (far - near)).coerceIn(0.0, 1.0)

    /** The camera's tremor, 0 (none, [SHAKE_FAR] blocks of lead or more) to [SHAKE_MAX] (the wall at [SHAKE_NEAR] blocks or less), growing evenly with the closeness. */
    fun shake(lead: Double): Double = SHAKE_MAX * closeness(lead, SHAKE_FAR, SHAKE_NEAR)

    /** The heartbeat in beats a minute: [BPM_FAR] with the wall [HEART_FAR] blocks behind or more, up to [BPM_NEAR] at [HEART_NEAR] or less. */
    fun heartbeatBpm(lead: Double): Double = BPM_FAR + (BPM_NEAR - BPM_FAR) * closeness(lead, HEART_FAR, HEART_NEAR)

    /** The heartbeat's volume, [HEART_QUIET] to [HEART_LOUD], with the same closeness as its pace. */
    fun heartbeatVolume(lead: Double): Double = HEART_QUIET + (HEART_LOUD - HEART_QUIET) * closeness(lead, HEART_FAR, HEART_NEAR)

    /** Whether the player is winded enough ([stamina] of [staminaMax] under [WINDED_BELOW]) for the breathing to be heard while they run (the exhausted breathing is the base game's). */
    fun winded(stamina: Float, staminaMax: Float): Boolean = staminaMax > 0f && stamina < staminaMax * WINDED_BELOW

    /** How far, in blocks, the SPACE prompt shows before a jump's anchor and after it (the obstacle itself is a few blocks past the anchor). */
    const val PROMPT_BEFORE = 3.0
    const val PROMPT_AFTER = 3.0

    /** Whether a player [playerAlong] the corridor should be shown the SPACE prompt: they are within the prompt's reach of one of the jumps' anchors ([jumpAlongs], their distances along). */
    fun jumpPrompt(playerAlong: Double, jumpAlongs: List<Double>): Boolean = jumpAlongs.any { playerAlong >= it - PROMPT_BEFORE && playerAlong <= it + PROMPT_AFTER }

    // Placeholders to tune in the test (F9 may change them).
    const val SHAKE_MAX = 0.7
    const val SHAKE_FAR = 6.0
    const val SHAKE_NEAR = 1.0
    const val BPM_FAR = 70.0
    const val BPM_NEAR = 150.0
    const val HEART_FAR = 12.0
    const val HEART_NEAR = 1.0
    const val HEART_QUIET = 0.5
    const val HEART_LOUD = 1.0
    const val WINDED_BELOW = 0.5f
}
