package daio7771.everytunnel.chapter2.level3.core

import kotlin.math.hypot

/**
 * The lift at the end of The Archives' last corridor (F8d) as plain code: its door is three gates of the map ([GATES]) that open one after the other from the middle as
 * a player nears, and shut the same way from the edges once a player is in the cab; then the ending's timeline runs (the door shut, the wall's blow on it, the screen going
 * white, the hand-over to the Past hall). All distances are on the floor plane; every number is a placeholder to tune in the test. The world (the blocks, the sounds, the fade, the hand-over) is
 * `platform.Ch2L3Lift`.
 */
object ArchiveLift {

    /** The door's gates, in the order they open (the middle first); they shut in the opposite order. */
    val GATES = listOf("lift_door_mid", "lift_door_mid2", "lift_door_edge")

    /** The anchor in front of the door, and the one in the middle of the cab. */
    const val DOOR_ANCHOR = "lift_door"
    const val CAB_ANCHOR = "end"

    /** A player this close to [DOOR_ANCHOR] (blocks) has the door open for them. */
    const val OPEN_DISTANCE = 6.0

    /** A player this close to [CAB_ANCHOR] (blocks) is in the cab, and the ending begins. */
    const val CAB_RADIUS = 2.0

    /** Ticks between one gate moving and the next. */
    const val STEP_TICKS = 4

    // The ending's timeline, in ticks from the player stepping into the cab.
    const val SHUT_AT = 12
    const val BOOM_AT = 44
    const val WHITE_AT = 64
    const val WHITE_SECONDS = 2.5f

    /**
     * The tick the player is taken to the Past hall: the screen is whole white at `WHITE_AT + WHITE_SECONDS * 20` (114) and stays so until now. The first playtest asked
     * for more time between the lift and the Past (F13): 180, three seconds (60 ticks) more than the 120 it was (a placeholder; one number to move).
     */
    const val HAND_OVER_AT = 180

    /** How long the screen takes to clear again, in seconds, once the player stands in the Past hall (a placeholder). */
    const val ARRIVAL_FADE_SECONDS = 3f

    /** Where the player is taken: the Past hall's anchor (`ArchivePast.ARRIVAL_ANCHOR`). */
    const val HAND_OVER_ANCHOR = "past_arrival"

    /** The card that closes the level for now (until the library's end, F12B/C, replaces it): its length in ticks and its lang key. */
    const val CARD_TICKS = 100

    /** The anchor of the floor indicator in the cab (a `wall_text` block of the plan), the floor it shows as built, and the ticks between two floors while the cab goes down. */
    const val INDICATOR_ANCHOR = "lift_indicator"
    const val FLOOR_START = 3
    const val FLOOR_STEP_TICKS = 2

    /** How hard the cab trembles from the door's shutting to the blow (the blow itself shakes at full strength). */
    const val TREMOR_STRENGTH = 0.35f

    /** The lang key of the card. */
    const val CARD_KEY = "every_tunnel.ch2.l3.to_be_continued"

    /** Whether a player [distance] blocks from the door's anchor has it open for them. */
    fun shouldOpen(distance: Double): Boolean = distance <= OPEN_DISTANCE

    /** Whether a player at ([x], [z]) is in the cab whose anchor is ([cabX], [cabZ]). */
    fun inCab(x: Double, z: Double, cabX: Double, cabZ: Double): Boolean = hypot(x - cabX, z - cabZ) <= CAB_RADIUS

    /** How many of the [GATES] have moved [ticks] after the door began to move (0 before it begins; the first moves at once). */
    fun moved(ticks: Int): Int = if (ticks < 0) 0 else minOf(GATES.size, ticks / STEP_TICKS + 1)

    /** The gates that are open [ticks] after the door began to open: the middle first. */
    fun openGates(ticks: Int): List<String> = GATES.take(moved(ticks))

    /** The gates still open [ticks] after the door began to shut: the edges go first. */
    fun stillOpen(ticks: Int): List<String> = GATES.take(GATES.size - moved(ticks))

    /** The ticks the door takes to move all its gates. */
    val DOOR_TICKS: Int get() = (GATES.size - 1) * STEP_TICKS + 1

    /**
     * What the floor indicator shows [ticks] after the cab was entered: the floor the lift is at ([FLOOR_START]) until the door is shut, then a count down every [FLOOR_STEP_TICKS]
     * ticks through zero into floors the Archives do not have, until the wall strikes; "??" from the blow on.
     */
    fun floorAt(ticks: Int): String = when {
        ticks <= SHUT_AT -> FLOOR_START.toString()
        ticks < BOOM_AT -> (FLOOR_START - (ticks - SHUT_AT) / FLOOR_STEP_TICKS).toString()
        else -> "??"
    }

    /** Where the ending is [ticks] after the cab was entered, as the one thing that happens at exactly that tick, or null. */
    fun eventAt(ticks: Int): Event? = when (ticks) {
        SHUT_AT -> Event.SHUT
        BOOM_AT -> Event.BOOM
        WHITE_AT -> Event.WHITE
        HAND_OVER_AT -> Event.HAND_OVER
        else -> null
    }

    enum class Event { SHUT, BOOM, WHITE, HAND_OVER }
}
