package daio7771.everytunnel.chapter2.level4.core

/**
 * How far the emergency call of the cassette ([Ch2L4Tasks.CASSETTE]) carries: it keeps playing from the second the recorder is started, but is heard only within
 * [RADIUS] blocks of the recorder (and its subtitles shown only there). Out of that, it runs on silent; coming back, the player hears and reads what is playing at that
 * moment (they can miss phrases). The volume falls from 1 to 0 over the last [FADE] blocks, so that the cut is not abrupt. Plain Kotlin, unit tested;
 * `client.Ch2L4TapeSound` plays the sound, `platform.Ch2L4Dock` shows the subtitles.
 */
object Ch2L4Tape {

    /** Beyond this many blocks from the recorder the recording is not transmitted. */
    const val RADIUS = 10.0

    /** The volume falls to 0 over the last this many blocks before [RADIUS]. */
    const val FADE = 1.5

    /** The volume factor (0 to 1) at [distance] blocks from the recorder. */
    fun gain(distance: Double): Double = when {
        distance >= RADIUS -> 0.0
        distance <= RADIUS - FADE -> 1.0
        else -> (RADIUS - distance) / FADE
    }

    /** The subtitles are shown at [distance]: within [RADIUS]. */
    fun audible(distance: Double): Boolean = distance < RADIUS
}
