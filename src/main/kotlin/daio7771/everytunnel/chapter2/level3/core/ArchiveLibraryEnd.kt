package daio7771.everytunnel.chapter2.level3.core

import kotlin.math.sqrt

/**
 * The library's ending (F12C), the rules without Minecraft: what happens once the fifth book lies on the desk.
 *
 *  1. **The white spreads** ([WHITE_TICKS], 15 s): from the desk outwards, a ring that grows until the whole library, its floor, walls, ceiling, shelves and books, is white
 *     ([threshold] says when a block goes: by its distance from the desk, with a little chance in it so the edge is not a clean circle). The Stone Maw stands still
 *     and is taken by the white when the ring reaches him.
 *  2. **The hall** ([DOOR_DELAY_TICKS] after the white is complete, 3 s): the plug in the library's north wall (the plan's gates [PLUG_GATES]) goes, a rumble, and the hall
 *     behind it shows, with the "Final Level" door shut in its far wall (a plain door); the door's name shows as a title ([TITLE_FADE_IN], [TITLE_STAY], [TITLE_FADE_OUT]).
 *  3. **The door opens** when a player comes within [DOOR_OPEN_DISTANCE] of it (F13): after [OPEN_DELAY_TICKS] the plain leaf (3 wide, 4 high) slides open, column by column
 *     from the west ([ringsOpen], [columnOpen]: the plan's gates `final_door_<column>_<material>`, [RING_TICKS] for each column).
 *  4. **Through it** ([entersDoorway]): whoever steps into the doorway goes into the white behind, and Level 4 follows (the hand-over, [Ch2L3LibraryEnd.onFinished]).
 *
 * Every time and number is a placeholder to tune in the test.
 */
object ArchiveLibraryEnd {

    /** How long the ring takes to cover the library (15 s). The drone ([SOUND_EVENT]) is as long. Placeholder. */
    const val WHITE_TICKS = 300

    /** How long after the white is complete the door appears (3 s). Placeholder. */
    const val DOOR_DELAY_TICKS = 60

    /** How much of the ring's order is left to chance (0: a clean circle, 1: no order at all). Placeholder. */
    const val SPREAD = 0.15

    /** The most blocks the white takes in one tick, so that a ring that has fallen behind catches up without a pause. Placeholder. */
    const val MAX_PER_TICK = 500

    /** The title of the door's name: how long it fades in, stays and fades out (ticks). Placeholder. */
    const val TITLE_FADE_IN = 10
    const val TITLE_STAY = 70
    const val TITLE_FADE_OUT = 20

    /** How near the door a player must be (blocks on the floor plan from the anchor `library_gate_door`) for it to open. Placeholder. */
    const val DOOR_OPEN_DISTANCE = 10.0

    /** A player comes near; the door waits this long (0.5 s) before the leaf starts to slide. Placeholder. */
    const val OPEN_DELAY_TICKS = 10

    /** How long each column takes to open, from the west (0.5 s; the three columns take 1.5 s). Placeholder. */
    const val RING_TICKS = 10

    /** The door's leaf: 3 columns (west to east, 0..2) of 4 blocks, one gate each. Placeholder: the look is the generator's (`decor.py`, `library_gate`). */
    const val DOOR_COLUMNS = 3
    val DOOR_MATERIALS = listOf("door")

    /** How long the screen takes to cover in white once the leaf is touched (seconds), before the card. Placeholder. */
    const val DOOR_FADE_SECONDS = 1.0f

    /** The drone that rises with the white and stops short when it is complete (a synthesized sound, 15 s). */
    const val SOUND_EVENT = "event.ch2l3.library_white"

    /** The gates of the plug in the library's north wall, in the plan: wall when shut, air when open. */
    val PLUG_GATES = listOf("library_gate_plug_dado", "library_gate_plug_trim", "library_gate_plug_upper")

    /** The plan's gate of the door's column [column] in [material]. */
    fun columnGate(column: Int, material: String): String = "final_door_${column}_$material"

    /** The ring of the column [column]: the columns open one after the other, from the west (0) to the east (2). */
    fun ring(column: Int): Int = column

    /** How many rings have opened [since] ticks after the door began to open (0 to [DOOR_COLUMNS]). */
    fun ringsOpen(since: Int): Int = if (since < OPEN_DELAY_TICKS) 0 else ((since - OPEN_DELAY_TICKS) / RING_TICKS + 1).coerceAtMost(DOOR_COLUMNS)

    /** Whether the column [column] has opened [since] ticks after the door began to open. */
    fun columnOpen(column: Int, since: Int): Boolean = ring(column) < ringsOpen(since)

    /** True once every column has opened. */
    fun slideDone(since: Int): Boolean = ringsOpen(since) >= DOOR_COLUMNS

    /** Whether a player at ([px], [pz]) is near enough the door, standing at ([cx], [cz]) in front of it, to open it. */
    fun near(px: Double, pz: Double, cx: Double, cz: Double): Boolean = distance(px, pz, cx, cz) <= DOOR_OPEN_DISTANCE

    /** The lang key of the door's name. */
    const val TITLE_KEY = "title.every_tunnel.ch2.l3.final_level"

    /** How far along the white is [elapsed] ticks after the fifth book, 0 to 1. */
    fun share(elapsed: Int): Double = (elapsed.toDouble() / WHITE_TICKS).coerceIn(0.0, 1.0)

    /** True once the white is complete. */
    fun spread(elapsed: Int): Boolean = elapsed >= WHITE_TICKS

    /** True once the door is there ([DOOR_DELAY_TICKS] after the white is complete). */
    fun doorThere(elapsed: Int): Boolean = elapsed >= WHITE_TICKS + DOOR_DELAY_TICKS

    /**
     * At what [share] of the white the block at ([x], [y], [z]), [distance] blocks from the desk (of [farthest] at the most), goes white: the nearer, the sooner;
     * a little chance ([SPREAD]) makes the ring's edge uneven.
     */
    fun threshold(distance: Double, farthest: Double, x: Int, y: Int, z: Int): Double {
        val depth = if (farthest <= 0.0) 1.0 else (distance / farthest).coerceIn(0.0, 1.0)
        return depth * (1.0 - SPREAD) + (hash(x, y, z) % 1000) / 1000.0 * SPREAD
    }

    /** The distance on the floor plan between ([ax], [az]) and ([bx], [bz]). */
    fun distance(ax: Double, az: Double, bx: Double, bz: Double): Double = sqrt((ax - bx) * (ax - bx) + (az - bz) * (az - bz))

    /**
     * Whether a player at ([px], [pz]) has stepped into the open doorway: the leaf fills the blocks [minX]..[maxX] (inclusive) of its row and [faceZ] is the z of its
     * face on the hall's side; the doorway is the row itself and what lies beyond it (the player is north of the face).
     */
    fun entersDoorway(px: Double, pz: Double, minX: Int, maxX: Int, faceZ: Double): Boolean =
        px >= minX && px <= maxX + 1.0 && pz < faceZ

    private fun hash(a: Int, b: Int, c: Int): Int {
        var h = a * 73856093 xor b * 19349663 xor c * 83492791
        h = h xor (h ushr 13)
        h *= 1274126177
        return (h xor (h ushr 16)) and 0x7fffffff
    }
}
