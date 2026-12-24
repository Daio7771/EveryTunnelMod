package daio7771.everytunnel.chapter2.level3.core

/**
 * Where a player is in Chapter 2's Level 3, The Archives: the level's state machine, in the order it is played, as Level 2's
 * (`level2.core.Ch2L2State`). Plain Kotlin: `level3.platform.Ch2L3` keeps the current one in the player's Chapter 2 progress. A skeleton
 * for now: the level is one empty room; its loop's states come later.
 *
 * The order is the declaration order, so a later state compares greater.
 */
enum class Ch2L3State {
    /** The level not begun. */
    START,

    /** In the level, awake in the reception. */
    AWAKE;

    /** The state after this one, or null at the last. */
    fun next(): Ch2L3State? = entries.getOrNull(ordinal + 1)

    companion object {
        /** The state called [text], ignoring case and treating `-` as `_`; null if there is none. */
        fun parse(text: String): Ch2L3State? {
            val key = text.trim().uppercase().replace('-', '_')
            return entries.firstOrNull { it.name == key }
        }
    }
}
