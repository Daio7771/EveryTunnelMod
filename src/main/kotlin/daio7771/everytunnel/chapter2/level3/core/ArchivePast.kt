package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.prologue.core.PrologueLines
import daio7771.everytunnel.chapter2.prologue.core.RoomPlan
import daio7771.everytunnel.common.core.cutscene.VoiceLine
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * The Past (F12A): the lift hands the player over to the prologue's laboratory, seen from outside (`tools/map/chapter2/ch2l3/decor.py`, `past`): the hall
 * `zone_past` they arrive in (`past_arrival`) and, through the cut in its wall, the lab `zone_past_lab` where the scientist works at his bench
 * (`past_scientist`). This is the scene's plain-Kotlin part; `platform.Ch2L3Past` plays it.
 *
 * The scene (F12A-3), counted in ticks from the first one a player stands in the hall or the lab ([timeline]):
 *  1. he works, calm, and says the prologue's two quiet lines (`prologue_01`, `prologue_02`, as in the prologue: [Timeline.voices]);
 *  2. after a pause ([NOTICE_PAUSE]) he notices the player ([Timeline.noticeAt]): he turns to them ([turn], [yawToward]) and asks who they are and how they got in
 *     (`past_01`, `past_02`);
 *  3. the player has touched time, and everything is corrupted ([Timeline.corruptionAt] to [Timeline.whiteAt]): the lamps flicker more and more ([lampOn]), the
 *     white eats the lab and the hall block by block from the lab's far end towards the player ([whitenThreshold]), the camera shakes ([Timeline.shakes]) and the
 *     screen flashes ([Timeline.flashes]), while he says `past_03` and `past_04`, lost;
 *  4. the cut to white ([Timeline.whiteAt]), held a moment ([Timeline.endAt]).
 * He never becomes a Pale man here: the prologue's own scene is the one where he does, and the player prevents it. The lamps are the prologue room's own lights
 * ([RoomPlan.lights]) moved to where the lab stands in the plan: [lamps] finds them from the scientist's anchor, so this file never repeats the lab's corner.
 *
 * Every time here is a placeholder to tune by eye and ear; the voices' lengths come from the lines' files (`prologue.json`, `past.json`), so a new take moves
 * the scene by itself.
 */
object ArchivePast {

    /** The hall the player arrives in. */
    const val ZONE = "zone_past"

    /** The lab, behind the cut in the hall's wall. */
    const val LAB_ZONE = "zone_past_lab"

    /** Where the player stands on arriving. */
    const val ARRIVAL_ANCHOR = "past_arrival"

    /** Where the scientist stands, at his bench. */
    const val SCIENTIST_ANCHOR = "past_scientist"

    /** The new lines' file, written by `tools/sounds/chapter2/past_voices.py` (the prologue's own are in [PrologueLines.RESOURCE]). */
    const val LINES_RESOURCE = "assets/every_tunnel/cutscene/past.json"

    // --- the scene's times, in ticks (placeholders) -----------------------------------------------------

    /** The scene's first line begins this long after the player is there. */
    const val START = 40

    /** Between the prologue's two quiet lines. */
    const val BETWEEN_CALM = 20

    /** After the second quiet line, until he notices the player (about 3 s). */
    const val NOTICE_PAUSE = 60

    /** How long he takes to turn to the player; he speaks when he has turned. */
    const val TURN_TICKS = 10

    /** Between `past_01` and `past_02`. */
    const val BETWEEN_PAST = 10

    /** After `past_02`, until the corruption begins. */
    const val CORRUPTION_LEAD = 20

    /** How long the corruption lasts (about 11 s), the white eating the lab up to the player. */
    const val CORRUPTION_TICKS = 220

    /** `past_03` begins this long after the corruption begins; `past_04` at [PAST_04_AT]. */
    const val PAST_03_AT = 10
    const val PAST_04_AT = 130

    /** The last fade into the white takes this long: it begins this long before [Timeline.whiteAt]. */
    const val WHITE_FADE_TICKS = 30

    /**
     * The white is held this long after the cut before the scene ends, and the player is taken to the library. The first playtest asked for more time between the
     * Past and the library (F13): 120, three seconds (60 ticks) more than the 60 it was (a placeholder; one number to move).
     */
    const val WHITE_HOLD = 120

    /** How much of the whitening's order is left to chance (0: a clean wave, 1: no order at all). */
    const val SPREAD = 0.2

    /** What the first two lines are: the prologue's quiet ones. */
    val CALM_LINES = listOf("prologue_01", "prologue_02")

    /** The new ones, in order. */
    val PAST_LINES = listOf("past_01", "past_02", "past_03", "past_04")

    /** A lamp's cell in the world. */
    data class Lamp(val x: Int, val y: Int, val z: Int)

    /** A voice line starting [tick] ticks into the scene. */
    data class Spoken(val tick: Int, val id: String)

    /** The screen's white at [tick]: how covered it ends up ([darkness], 0 to 1) in [seconds]. */
    data class Flash(val tick: Int, val darkness: Float, val seconds: Float)

    /** A shake of the camera starting at [tick], [strength] (1 is the tunnel collapse's peak) for [ticks]. */
    data class Shake(val tick: Int, val strength: Float, val ticks: Int)

    /** Everything that happens in the scene and when (ticks from its start). */
    class Timeline(
        val voices: List<Spoken>,
        val noticeAt: Int,
        val corruptionAt: Int,
        val whiteAt: Int,
        val endAt: Int,
        val flashes: List<Flash>,
        val shakes: List<Shake>,
    ) {
        /** How far the corruption has gone at [tick]: 0 before it, 1 at the cut. */
        fun share(tick: Int): Double = ((tick - corruptionAt).toDouble() / (whiteAt - corruptionAt)).coerceIn(0.0, 1.0)
    }

    /** The prologue's first two lines and the new four, from the classpath. */
    fun loadLines(): List<VoiceLine> {
        fun read(path: String) = (ArchivePast::class.java.classLoader.getResourceAsStream(path)
            ?: error("$path is missing: run tools/sounds/chapter2/prologue_voices.py and past_voices.py")).use { PrologueLines.parse(it.reader().readText()) }
        val prologue = read(PrologueLines.RESOURCE)
        val past = read(LINES_RESOURCE)
        return CALM_LINES.map { prologue.line(it) } + PAST_LINES.map { past.line(it) }
    }

    /** The scene's [Timeline], for the lines in [lines] (what [loadLines] gives). */
    fun timeline(lines: List<VoiceLine>): Timeline {
        fun ticks(id: String) = (lines.first { it.id == id }.ms + 49) / 50
        val voices = ArrayList<Spoken>()
        var t = START
        voices += Spoken(t, "prologue_01")
        t += ticks("prologue_01") + BETWEEN_CALM
        voices += Spoken(t, "prologue_02")
        val noticeAt = t + ticks("prologue_02") + NOTICE_PAUSE
        t = noticeAt + TURN_TICKS
        voices += Spoken(t, "past_01")
        t += ticks("past_01") + BETWEEN_PAST
        voices += Spoken(t, "past_02")
        val corruptionAt = t + ticks("past_02") + CORRUPTION_LEAD
        voices += Spoken(corruptionAt + PAST_03_AT, "past_03")
        voices += Spoken(corruptionAt + PAST_04_AT, "past_04")
        check(PAST_03_AT + ticks("past_03") <= PAST_04_AT) { "past_03 runs into past_04" }
        check(PAST_04_AT + ticks("past_04") <= CORRUPTION_TICKS) { "past_04 outlasts the corruption" }
        val whiteAt = corruptionAt + CORRUPTION_TICKS
        // Flashes: pulses of white that grow, then the last long fade into the cut.
        val flashes = ArrayList<Flash>()
        var at = corruptionAt + 30
        while (at + 6 < whiteAt - WHITE_FADE_TICKS) {
            val share = (at - corruptionAt).toFloat() / CORRUPTION_TICKS
            flashes += Flash(at, 0.2f + 0.4f * share, 0.1f)
            flashes += Flash(at + 6, 0f, 0.4f)
            at += 40
        }
        flashes += Flash(whiteAt - WHITE_FADE_TICKS, 1f, WHITE_FADE_TICKS / 20f)
        val shakes = listOf(Shake(corruptionAt, 0.4f, CORRUPTION_TICKS / 2), Shake(corruptionAt + CORRUPTION_TICKS / 2, 0.8f, CORRUPTION_TICKS / 2))
        return Timeline(voices, noticeAt, corruptionAt, whiteAt, whiteAt + WHITE_HOLD, flashes, shakes)
    }

    /** The scene's timeline, from the mod's own lines. */
    val TIMELINE: Timeline by lazy { timeline(loadLines()) }

    /**
     * Is the [index]th lamp (the order of [RoomPlan.lights]) lit [tick] ticks into the scene? All are until the corruption begins; then each flickers off
     * more and more often (a fixed pseudo-random pattern, so it does the same every time) until the cut, when they stay out.
     */
    fun lampOn(timeline: Timeline, tick: Int, index: Int): Boolean {
        if (tick < timeline.corruptionAt) return true
        if (tick >= timeline.whiteAt) return false
        val offPercent = 10 + (80 * timeline.share(tick)).toInt()
        return hash(tick / 2, index, 7) % 100 >= offPercent
    }

    /**
     * The lamps' cells in the world, in the order of [plan]'s lights: the plan's room stands where its scientist's spot is the anchor's
     * ([standsX], [standsY], [standsZ]), so each light moves by the same offset.
     */
    fun lamps(plan: RoomPlan, standsX: Double, standsY: Double, standsZ: Double): List<Lamp> {
        val cornerX = (standsX - plan.scientist.x).roundToInt()
        val cornerY = (standsY - plan.scientist.y).roundToInt()
        val cornerZ = (standsZ - plan.scientist.z).roundToInt()
        return plan.lights.map { Lamp(cornerX + it.x, cornerY + it.y, cornerZ + it.z) }
    }

    // --- the white eating the place ------------------------------------------------------------------------

    /**
     * When (as the corruption's [Timeline.share], 0 to 1) the block at ([x], [y], [z]) turns white: [depth] (0 at the lab's far end, 1 at the hall's) mostly,
     * with a little chance in it ([SPREAD]) so the white does not advance as a straight wall.
     */
    fun whitenThreshold(depth: Double, x: Int, y: Int, z: Int): Double =
        depth.coerceIn(0.0, 1.0) * (1.0 - SPREAD) + (hash(x, y, z) % 1000) / 1000.0 * SPREAD

    /** How far along the scene's length ([minZ] the lab's far end to [maxZ] the hall's) the block row [z] is, 0 to 1. */
    fun depth(z: Int, minZ: Int, maxZ: Int): Double = if (maxZ <= minZ) 1.0 else ((z - minZ).toDouble() / (maxZ - minZ)).coerceIn(0.0, 1.0)

    private fun hash(a: Int, b: Int, c: Int): Int {
        var h = a * 73856093 xor b * 19349663 xor c * 83492791
        h = h xor (h ushr 13)
        h *= 1274126177
        return (h xor (h ushr 16)) and 0x7fffffff
    }

    // --- facing ----------------------------------------------------------------------------------------------

    /** The yaw (degrees, Minecraft's: 0 faces south) of someone at ([fromX], [fromZ]) looking at ([toX], [toZ]). */
    fun yawToward(fromX: Double, fromZ: Double, toX: Double, toZ: Double): Float =
        Math.toDegrees(atan2(-(toX - fromX), toZ - fromZ)).toFloat()

    /** The yaw [share] (0 to 1) of the way from [from] to [to], the short way round. */
    fun turn(from: Float, to: Float, share: Float): Float {
        var round = (to - from) % 360f
        if (round > 180f) round -= 360f
        if (round < -180f) round += 360f
        return from + round * share.coerceIn(0f, 1f)
    }
}
