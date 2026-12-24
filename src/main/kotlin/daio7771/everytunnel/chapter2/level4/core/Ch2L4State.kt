package daio7771.everytunnel.chapter2.level4.core

/**
 * Where a player is in Chapter 2's Level 4, the Loading Dock and the bunker under it: the level's state machine, in the order the route
 * is played (offices, tasks on the dock, the director, the bunker, the studio), as Level 3's (`level3.core.Ch2L3State`). Plain Kotlin:
 * `level4.platform.Ch2L4` keeps the current one in the player's Chapter 2 progress. The order is the declaration order, so a later state
 * compares greater; the phases that play each part set the ones this skeleton only names ([DIRECTOR]).
 */
enum class Ch2L4State {
    /** The level not begun. */
    START,

    /** In the level, out of the Tesseract in the corridor of offices. */
    OFFICES,

    /** On the Loading Dock, doing the three tasks. */
    DOCK,

    /** The director's fight (Phase 4). */
    DIRECTOR,

    /** Down the stairs: the bunker (the house, the survivors and the conservation chamber). */
    BUNKER,

    /** At the studio's door and in it: Pale Man 14's fight. */
    STUDIO;

    /** The state after this one, or null at the last. */
    fun next(): Ch2L4State? = entries.getOrNull(ordinal + 1)

    companion object {
        /** The state called [text], ignoring case and treating `-` as `_`; null if there is none. */
        fun parse(text: String): Ch2L4State? {
            val key = text.trim().uppercase().replace('-', '_')
            return entries.firstOrNull { it.name == key }
        }
    }
}
