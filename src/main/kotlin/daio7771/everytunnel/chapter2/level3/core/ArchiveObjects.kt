package daio7771.everytunnel.chapter2.level3.core

/**
 * The seven kinds of thing found in The Archives' offices (F2): the six puzzle objects of the pillars and the Loot, the throwable noise
 * lure. [id] names the item (`archive_<id>`), the counters and the prop's texture; [loot] marks the one that is thrown, not placed.
 */
enum class ArchiveObject(val id: String, val loot: Boolean = false) {
    BLUEPRINT("blueprint"),
    HARD_HAT("hard_hat"),
    FLASK("flask"),
    GEIGER("geiger"),
    GUARD_LIGHT("guard_light"),
    WIRE_CUBE("wire_cube"),
    LOOT("loot", loot = true);

    /** The item's registry path. */
    val itemId: String get() = "archive_$id"

    /** The counter F3 raises when this puzzle object is put in its pillar (1/0); the Loot is never placed. */
    val placedCounter: String get() = "placed_$id"

    companion object {
        fun byId(id: String): ArchiveObject? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One of the eight desks that hold an object: the six puzzle offices (one object each) and the two Loot offices. [id] is the office's id in
 * `layout.json` (so the anchor `prop_<id>` is where its prop stands); [counter] is `obj_<id>`, 1 once its prop has been picked up.
 */
enum class ArchiveOffice(val id: String, val obj: ArchiveObject) {
    BLUEPRINT("blueprint", ArchiveObject.BLUEPRINT),
    HARD_HAT("hard_hat", ArchiveObject.HARD_HAT),
    FLASK("flask", ArchiveObject.FLASK),
    GEIGER("geiger", ArchiveObject.GEIGER),
    GUARD_LIGHT("guard_light", ArchiveObject.GUARD_LIGHT),
    WIRE_CUBE("wire_cube", ArchiveObject.WIRE_CUBE),
    LOOT_A("loot_a", ArchiveObject.LOOT),
    LOOT_B("loot_b", ArchiveObject.LOOT);

    val counter: String get() = "obj_$id"

    /** The anchor (`anchors.json`) of this office's prop. */
    val anchor: String get() = "prop_$id"

    companion object {
        fun byId(id: String): ArchiveOffice? = entries.firstOrNull { it.id == id }
    }
}

/** A counter to set: what [ArchiveObjects] decides, the caller writes (`Ch2Progress.setCh2L3Counter`). */
data class CounterChange(val key: String, val value: Int)

/**
 * What the player owes and what the desks show, worked out from Level 3's counters alone (F2). The counters are the single source of
 * truth, they are inside the checkpoint's snapshot, and the world (the props) and the inventory (the items) are made to agree with
 * them (`Ch2L3Objects.sync`), so a pickup, a throw, a death, a CONTINUE and F3's placements need no other bookkeeping:
 *
 * - `obj_<office>` (1/0): the prop of that office has been picked up. A prop is on its desk exactly while this is 0.
 * - `placed_<object>` (1/0): written by F3 when the puzzle object is in its pillar (F2 only reads it).
 * - `loot_thrown` (0..2): Loot thrown; the Loot owed is the Loot picked up (the two Loot offices) minus this.
 *
 * Plain Kotlin, no Minecraft types. Unknown keys are ignored; a counter that is odd (negative, above its limit, a placement of something
 * never picked up) is read as the nearest sane value, never as a reason to give more than the offices hold.
 */
object ArchiveObjects {

    /** Loot thrown so far. */
    const val LOOT_THROWN = "loot_thrown"

    /** The Loot the two Loot offices hold in all, which is the most anyone can carry. */
    val MAX_LOOT: Int = ArchiveOffice.entries.count { it.obj.loot }

    /** Whether [office]'s prop has been picked up. */
    fun picked(counters: Map<String, Int>, office: ArchiveOffice): Boolean = (counters[office.counter] ?: 0) > 0

    /** Whether [office]'s prop stands on its desk: until it has been picked up since the last checkpoint taken or restored. */
    fun propPresent(counters: Map<String, Int>, office: ArchiveOffice): Boolean = !picked(counters, office)

    /** How many Loot have been picked up, 0 to [MAX_LOOT]. */
    fun lootPicked(counters: Map<String, Int>): Int = ArchiveOffice.entries.count { it.obj.loot && picked(counters, it) }

    /** How many Loot have been thrown, never more than were picked up. */
    fun lootThrown(counters: Map<String, Int>): Int = (counters[LOOT_THROWN] ?: 0).coerceIn(0, lootPicked(counters))

    /** Whether the puzzle object [obj] is in its pillar. */
    fun placed(counters: Map<String, Int>, obj: ArchiveObject): Boolean = !obj.loot && (counters[obj.placedCounter] ?: 0) > 0

    /**
     * What the player must hold now, item by item (kinds they owe none of are left out): a puzzle object once picked up and until it is
     * placed, and the Loot picked up and not yet thrown.
     */
    fun owed(counters: Map<String, Int>): Map<ArchiveObject, Int> {
        val out = linkedMapOf<ArchiveObject, Int>()
        for (obj in ArchiveObject.entries) {
            val count = if (obj.loot) {
                lootPicked(counters) - lootThrown(counters)
            } else {
                val picked = ArchiveOffice.entries.any { it.obj == obj && picked(counters, it) }
                if (picked && !placed(counters, obj)) 1 else 0
            }
            if (count > 0) out[obj] = count
        }
        return out
    }

    /** The counter that records a pickup of [office], or null if it was picked up already (a second click does nothing). */
    fun pickUp(counters: Map<String, Int>, office: ArchiveOffice): CounterChange? =
        if (picked(counters, office)) null else CounterChange(office.counter, 1)

    /** The counter that records a pickup of [obj] from the first office that holds it and has not been picked up, or null if there is none (the debug commands). */
    fun pickUpObject(counters: Map<String, Int>, obj: ArchiveObject): CounterChange? =
        ArchiveOffice.entries.firstOrNull { it.obj == obj && !picked(counters, it) }?.let { CounterChange(it.counter, 1) }

    /** The counter that records a throw of one Loot, or null if the player owes none. */
    fun throwLoot(counters: Map<String, Int>): CounterChange? =
        if ((owed(counters)[ArchiveObject.LOOT] ?: 0) <= 0) null else CounterChange(LOOT_THROWN, lootThrown(counters) + 1)

    /** Every counter this phase writes, to clear them all (the debug reset). */
    fun allKeys(): List<String> =
        ArchiveOffice.entries.map { it.counter } + ArchiveObject.entries.filter { !it.loot }.map { it.placedCounter } + LOOT_THROWN
}
