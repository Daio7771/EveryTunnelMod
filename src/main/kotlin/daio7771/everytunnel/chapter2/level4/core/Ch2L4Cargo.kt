package daio7771.everytunnel.chapter2.level4.core

/**
 * The last shipment of the Loading Dock (the long task of Phase 3): the crane lifts containers whose weights are [weights] (tonnes), and
 * the panel only accepts a load of exactly [target]. The player hooks and unhooks containers (the bits of the counter
 * [Ch2L4Tasks.CONTAINERS]; container n is bit n-1) and then asks the panel to check. Plain Kotlin, unit tested.
 */
data class Ch2L4Cargo(val weights: List<Int>, val target: Int) {

    /** What the panel says of a load. */
    enum class Verdict { EMPTY, UNDER, OVER, EXACT }

    /** The weight of the containers hooked in [counters]. */
    fun load(counters: Map<String, Int>): Int =
        weights.withIndex().sumOf { (i, w) -> if (Ch2L4Tasks.has(counters, Ch2L4Tasks.CONTAINERS, i + 1)) w else 0 }

    fun verdict(counters: Map<String, Int>): Verdict {
        val load = load(counters)
        return when {
            load == 0 -> Verdict.EMPTY
            load < target -> Verdict.UNDER
            load > target -> Verdict.OVER
            else -> Verdict.EXACT
        }
    }

    /** At least one choice of containers weighs exactly [target], so that the task can be done. */
    fun solvable(): Boolean = (1 until (1 shl weights.size)).any { mask ->
        weights.withIndex().sumOf { (i, w) -> if (mask and (1 shl i) != 0) w else 0 } == target
    }

    companion object {
        /** What the level does without a usable `cargo` section: three containers, the first two make the target (placeholders to tune). */
        val DEFAULT = Ch2L4Cargo(weights = listOf(4, 7, 9), target = 11)
    }
}
