package daio7771.everytunnel.chapter2.level3.core

/**
 * Level 3 as it was at the last [checkpoint] saved: either one of the level's checkpoints ([Ch2L3Checkpoint], taken by walking into its zone)
 * or a CRT screen the player saved at ([Ch2L3Crt], F4: its id, which is also the name of the anchor in front of it). The player's [state]
 * and [counters] then (what they carried is kept beside it, by `chapter2.platform.Ch2Progress`), and the [seed] of the level's random
 * choices, so that CONTINUE does not deal them again (0 while the level draws nothing).
 *
 * [reached] is how far the story has got: the last *checkpoint* (never a CRT) taken. The automatic checkpoints are compared with it, so that
 * saving at a CRT, then walking back through an earlier zone, does not take an old checkpoint again. A snapshot with no [reached] (saved
 * before F4) reads it as [checkpoint]. Plain data.
 */
data class Ch2L3Snapshot(
    val checkpoint: String,
    val state: Ch2L3State,
    val counters: Map<String, Int>,
    val seed: Long = 0,
    val reached: String = checkpoint,
)
