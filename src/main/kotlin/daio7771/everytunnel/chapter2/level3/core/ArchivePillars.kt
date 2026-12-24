package daio7771.everytunnel.chapter2.level3.core

/**
 * The Pillars room's puzzle (F3), worked out from Level 3's counters alone, as [ArchiveObjects] does for the offices: six pillars, one per puzzle
 * object, in the order `level.json` `pillars` gives; the player puts each object on its own pillar, and with the six placed the Big Door is open.
 *
 * Nothing here is state of its own. A placement is `placed_<object>` = 1 ([ArchiveObject.placedCounter]), a counter that is inside the checkpoint's
 * snapshot, so a death takes back what was placed since, and the pockets (the object is owed again), the pillars (the prop is gone) and the door
 * (shut again) follow the counters through `Ch2L3Objects.sync`. Pillars are numbered 1 to [COUNT], as the plaques on them are.
 *
 * Plain Kotlin, no Minecraft types. Unknown or odd counters are read as the nearest sane value.
 */
object ArchivePillars {

    /** The pillars in the room, and the puzzle objects. */
    const val COUNT = 6

    /** The order the objects go on the pillars when `level.json` does not say: the plan's. */
    val DEFAULT_ORDER: List<ArchiveObject> = listOf(
        ArchiveObject.BLUEPRINT, ArchiveObject.HARD_HAT, ArchiveObject.FLASK, ArchiveObject.GEIGER, ArchiveObject.GUARD_LIGHT, ArchiveObject.WIRE_CUBE,
    )

    /** The anchor (`anchors.json`) of pillar [pillar]'s slot: the cell on its top where the placed object stands. */
    fun slotAnchor(pillar: Int): String = "pillar_slot_$pillar"

    /** What a right click on a pillar with an object does. */
    sealed interface Result {
        /** The object goes on the pillar: the caller writes [change]. */
        data class Placed(val change: CounterChange) : Result

        /** The object is not this pillar's. */
        data object Wrong : Result

        /** The pillar has its object already. */
        data object Already : Result

        /** It is this pillar's object but the counters say the player never picked it up (a stray item): nothing is placed. */
        data object NotOwed : Result
    }

    /** What [order] gets wrong, one line each: not six objects, one twice, the Loot (it is thrown, never placed). Empty when it is good. */
    fun problems(order: List<ArchiveObject>): List<String> {
        val out = mutableListOf<String>()
        if (order.size != COUNT) out += "pillars: expected $COUNT objects, found ${order.size}"
        for (obj in order) if (obj.loot) out += "pillars: ${obj.id} is thrown, it cannot be placed on a pillar"
        val twice = order.groupBy { it }.filterValues { it.size > 1 }.keys
        for (obj in twice) out += "pillars: ${obj.id} is on more than one pillar"
        return out
    }

    /** The object that goes on pillar [pillar] (1 to [COUNT]), or null for a number the room does not have. */
    fun objectOf(order: List<ArchiveObject>, pillar: Int): ArchiveObject? = order.getOrNull(pillar - 1)

    /** The pillar (1 to [COUNT]) that takes [obj], or null for one that goes on none (the Loot). */
    fun pillarOf(order: List<ArchiveObject>, obj: ArchiveObject): Int? = order.indexOf(obj).takeIf { it >= 0 }?.plus(1)

    /** Whether pillar [pillar] has its object. */
    fun isPlaced(counters: Map<String, Int>, order: List<ArchiveObject>, pillar: Int): Boolean =
        objectOf(order, pillar)?.let { ArchiveObjects.placed(counters, it) } ?: false

    /** How many pillars have their object, 0 to [COUNT]. */
    fun placedCount(counters: Map<String, Int>, order: List<ArchiveObject>): Int = (1..COUNT).count { isPlaced(counters, order, it) }

    /** The Big Door is open: every pillar has its object. */
    fun doorOpen(counters: Map<String, Int>, order: List<ArchiveObject>): Boolean = placedCount(counters, order) == COUNT

    /**
     * What a click on pillar [pillar] holding [held] does. A wrong object is [Result.Wrong] whatever the counters say, a pillar already done
     * is [Result.Already], and an object the player is not owed (never picked up, or placed already) is [Result.NotOwed]. The Loot and a
     * pillar the room does not have are [Result.Wrong]: the caller leaves the Loot alone anyway (a click with it throws it).
     */
    fun place(counters: Map<String, Int>, order: List<ArchiveObject>, pillar: Int, held: ArchiveObject): Result {
        val wanted = objectOf(order, pillar) ?: return Result.Wrong
        if (held.loot || held != wanted) return Result.Wrong
        if (ArchiveObjects.placed(counters, held)) return Result.Already
        if ((ArchiveObjects.owed(counters)[held] ?: 0) <= 0) return Result.NotOwed
        return Result.Placed(CounterChange(held.placedCounter, 1))
    }

    /**
     * Which pillar a block at ([x], [y], [z]) belongs to, given each pillar's slot cell ([slots]: the top cell nearest the aisle, in pillar order):
     * a pillar is a 2 x 2 desk one block high with its top, and its plaque and its chalk frame are on the aisle side of it, so a block in the
     * slot's own row and column and the one next to them, on the slot's level or the one under it, is that pillar's. Null for any other block.
     */
    fun pillarAt(slots: List<Triple<Int, Int, Int>>, x: Int, y: Int, z: Int): Int? {
        for ((i, slot) in slots.withIndex()) {
            val (sx, sy, sz) = slot
            if (kotlin.math.abs(x - sx) <= 1 && kotlin.math.abs(z - sz) <= 1 && y - sy in -1..0) return i + 1
        }
        return null
    }
}
