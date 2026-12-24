package daio7771.everytunnel.chapter2.level4.core

/**
 * Level 4 as it was at the last checkpoint saved ([Ch2L4Level.checkpoints]): the [checkpoint]'s id, the player's [state] and the
 * [counters] then (the tasks done, the doors: [Ch2L4Tasks]; what they carried is kept beside it, by `chapter2.platform.Ch2Progress`).
 *
 * [reached] is how far the story has got: the last checkpoint taken. The automatic checkpoints are compared with it, so that walking back
 * through an earlier zone never takes an old one again. Plain data.
 */
data class Ch2L4Snapshot(
    val checkpoint: String,
    val state: Ch2L4State,
    val counters: Map<String, Int>,
    val reached: String = checkpoint,
)
