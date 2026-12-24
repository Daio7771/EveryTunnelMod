package daio7771.everytunnel.common.core.cutscene

/**
 * Skipping a scene by holding a key (the game's ending): [press] while it is down, [release] when it comes up; the skip is taken once
 * it has been held for [holdMs]. Times are the caller's clock in milliseconds. Plain Kotlin, unit tested.
 */
class HoldSkip(val holdMs: Long = 1500L) {

    private var since: Long? = null

    /** The key is down at [now]; a key already held keeps its start (the keyboard repeats it). */
    fun press(now: Long) {
        if (since == null) since = now
    }

    fun release() {
        since = null
    }

    /** How much of the hold is done at [now], 0 to 1. */
    fun progress(now: Long): Double = since?.let { ((now - it).toDouble() / holdMs).coerceIn(0.0, 1.0) } ?: 0.0

    fun complete(now: Long): Boolean = progress(now) >= 1.0
}
