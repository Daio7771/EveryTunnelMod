package daio7771.everytunnel.chapter2.level3.core

/**
 * The wrench of The Archives (F5.5): the one weapon the level gives. It lies in the Theater (the anchor `wrench`); one blow kills an Archivist
 * and after `objects.wrenchUses` kills it breaks. As the offices' objects ([ArchiveObjects]) it is worked out from Level 3's counters alone, which
 * live inside the checkpoint's snapshot, so a death gives the wrench back as it was at the checkpoint (with the Archivists it had killed since
 * standing again) and a CONTINUE needs nothing else:
 *
 * - `wrench_taken` (1/0): the wrench has been picked up. It lies on its spot exactly while this is 0.
 * - `wrench_kills` (0..uses): Archivists killed with it. At `uses` it is broken and no longer owed.
 * - `killed_<post>` (1/0): the Archivist of that post (`level.json` `hunters.posts[].id`) is dead and is not put again until a death takes the counter back.
 *
 * Plain Kotlin, no Minecraft types. Odd counters (negative, above the limit, a kill of something never picked up) are read as the nearest sane value.
 */
object ArchiveWrench {

    const val TAKEN = "wrench_taken"
    const val KILLS = "wrench_kills"

    /** The counter that says the Archivist of [postId] is dead. */
    fun killedKey(postId: String): String = "killed_$postId"

    /** Whether the wrench has been picked up. */
    fun taken(counters: Map<String, Int>): Boolean = (counters[TAKEN] ?: 0) > 0

    /** Whether the wrench lies on its spot: until it has been picked up since the last checkpoint taken or restored. */
    fun propPresent(counters: Map<String, Int>): Boolean = !taken(counters)

    /** Kills the wrench has made so far, 0 to [uses]. */
    fun kills(counters: Map<String, Int>, uses: Int): Int = (counters[KILLS] ?: 0).coerceIn(0, uses)

    /** Kills it can still make; 0 for a wrench not picked up. */
    fun usesLeft(counters: Map<String, Int>, uses: Int): Int = if (taken(counters)) uses - kills(counters, uses) else 0

    /** Whether the player must hold the wrench now: picked up and not yet broken. */
    fun owed(counters: Map<String, Int>, uses: Int): Boolean = usesLeft(counters, uses) > 0

    /** Whether it broke on its last kill. */
    fun broken(counters: Map<String, Int>, uses: Int): Boolean = taken(counters) && kills(counters, uses) >= uses

    /** Whether the Archivist of [postId] is dead. */
    fun isKilled(counters: Map<String, Int>, postId: String): Boolean = (counters[killedKey(postId)] ?: 0) > 0

    /** The posts whose Archivist is dead, out of [postIds]. */
    fun killedPosts(counters: Map<String, Int>, postIds: Collection<String>): Set<String> = postIds.filter { isKilled(counters, it) }.toSet()

    /** The counter that records the pickup, or null if it was picked up already (a second click does nothing). */
    fun pickUp(counters: Map<String, Int>): CounterChange? = if (taken(counters)) null else CounterChange(TAKEN, 1)

    /**
     * The counters a kill of the Archivist of [postId] writes, or null if the blow kills nothing (no wrench owed, or that Archivist is dead already,
     * which a stale entity could be).
     */
    fun kill(counters: Map<String, Int>, uses: Int, postId: String): List<CounterChange>? {
        if (!owed(counters, uses) || isKilled(counters, postId)) return null
        return listOf(CounterChange(KILLS, kills(counters, uses) + 1), CounterChange(killedKey(postId), 1))
    }

    /** Every counter this writes, to clear them all (the debug reset); [postIds] are the level's hunter posts. */
    fun allKeys(postIds: Collection<String>): List<String> = listOf(TAKEN, KILLS) + postIds.map(::killedKey)
}
