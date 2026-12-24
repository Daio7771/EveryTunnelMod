package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position

/**
 * Where the guide arrow of Chapter 2's Level 4 floats (`client.Ch2L4TaskArrow` draws it, in the style of Level 1's): over the next thing the
 * player has to do on the Loading Dock, so that a first-time player is never lost in the big dock. Plain Kotlin, unit tested.
 *
 * - Fuses: the loose fuses not taken yet; with all taken (and not all in), the slots of the fuse box that are still empty.
 * - The recorder on the manager's desk, once the fuses are in and until the tape has played.
 * - The cargo (the crane): the leaks not sealed yet and the crane's panel in the control cabin.
 * - The manager's terminal (the task list), once the cargo is shipped.
 * - The run: the control cabin, until the player is in it.
 * - Then, while the director is up, nothing: the fight is the player's own.
 * - Once he is down and the bunker open: the head of the stairs, down to the bunker.
 * - In the house's bedroom, after [RADIO_HINT_AFTER] wrong radios: the right one ([Ch2L4Tasks.HOUSE_RADIO_HINT]), below ground too.
 *
 * [targets] are lifted by [HEIGHT] over their anchor; [nearest] is the one the arrow shows; [hidden] says it hides when the player is on it.
 */
object Ch2L4Guide {

    /** How high over its anchor the arrow floats, and how near the player must come before it hides. */
    const val HEIGHT = 1.8
    const val HIDE_WITHIN = 2.5

    /** The bedroom's radios: how many wrong choices bring the arrow, and how high over the right one it floats. */
    const val RADIO_HINT_AFTER = 2
    const val RADIO_HEIGHT = 1.3

    /** The radio (1-4) the arrow shows, or 0: it is then drawn below ground too, and does not hide when the player is near. */
    fun radioHint(counters: Map<String, Int>): Int = counters[Ch2L4Tasks.HOUSE_RADIO_HINT] ?: 0

    /** The places the player's counters point at, lifted; [anchor] gives the position of an anchor by its id. */
    fun targets(counters: Map<String, Int>, anchor: (String) -> Position?): List<Position> {
        fun at(vararg ids: String): List<Position> = ids.mapNotNull(anchor)
        val radio = radioHint(counters)
        if (radio != 0) return at(Ch2L4Props.radio(radio)).map { Position(it.x, it.y + RADIO_HEIGHT, it.z) }
        val places: List<Position> = when {
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.FUSES) -> {
                val loose = (1..Ch2L4Tasks.FUSE_COUNT).filter { !Ch2L4Tasks.has(counters, Ch2L4Tasks.FUSES_TAKEN, it) && !Ch2L4Tasks.has(counters, Ch2L4Tasks.FUSES, it) }
                if (loose.isNotEmpty()) loose.flatMap { at(Ch2L4Props.fuse(it)) }
                else (1..Ch2L4Tasks.FUSE_COUNT).filter { !Ch2L4Tasks.has(counters, Ch2L4Tasks.FUSES, it) }.flatMap { at(Ch2L4Props.fuseSlot(it)) }
            }
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.CASSETTE) -> at(Ch2L4Props.CASSETTE)
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.CARGO) ->
                (1..Ch2L4Tasks.LEAK_COUNT).filter { !Ch2L4Tasks.has(counters, Ch2L4Tasks.LEAKS, it) }.flatMap { at(Ch2L4Props.leak(it)) } + at(Ch2L4Props.PANEL)
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.TASKLIST) -> at(Ch2L4Props.TASKLIST)
            (counters[Ch2L4Tasks.RUN_SAFE] ?: 0) == 0 && (counters[Ch2L4Tasks.DIRECTOR_DOWN] ?: 0) == 0 -> at(Ch2L4Props.CRANE_POST)
            (counters[Ch2L4Tasks.BUNKER_OPEN] ?: 0) != 0 -> at("stairs_top")
            else -> emptyList()
        }
        return places.map { Position(it.x, it.y + HEIGHT, it.z) }
    }

    /** The place in [targets] nearest to [from] (by distance on the plane and in height), or null if there is none. */
    fun nearest(targets: List<Position>, from: Position): Position? =
        targets.minByOrNull { (it.x - from.x) * (it.x - from.x) + (it.y - from.y) * (it.y - from.y) + (it.z - from.z) * (it.z - from.z) }

    /** The player is on the target: the arrow hides within [HIDE_WITHIN] blocks of it on the plane. */
    fun hidden(target: Position, from: Position): Boolean {
        val dx = target.x - from.x
        val dz = target.z - from.z
        return dx * dx + dz * dz <= HIDE_WITHIN * HIDE_WITHIN
    }
}
