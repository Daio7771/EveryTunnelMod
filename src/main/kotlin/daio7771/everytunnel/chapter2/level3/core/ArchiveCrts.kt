package daio7771.everytunnel.chapter2.level3.core

/**
 * A CRT screen of the level (F4, `level.json` `crts`): [id] is the name of the anchor standing in front of it (`crt_reception`, `crt_theater`,
 * `crt_maze_1..9`), the place a death or the menu's CONTINUE brings the player back to when they saved there. A screen that [saves] saves the
 * game when it is used; one that does not only shows its hint. Its text is the translation `every_tunnel.ch2.l3.crt.<id>`.
 */
data class Ch2L3Crt(val id: String, val saves: Boolean) {
    /** The translation key of its hint (the client translates it, so the screen follows the player's language). */
    val textKey: String get() = textKey(id)

    companion object {
        fun textKey(id: String): String = "every_tunnel.ch2.l3.crt.$id"
    }
}

/**
 * Using a CRT screen, as plain rules (F4): what a click means, and which screen a clicked block is. The world (the click, the save, the screen)
 * is `platform.Ch2L3Crts`.
 */
object ArchiveCrts {

    /** What using a screen does. */
    enum class Use {
        /** The game is saved here, and the hint is shown. */
        SAVED,

        /** Only the hint is shown (a screen that does not save). */
        HINT_ONLY,
    }

    fun use(crt: Ch2L3Crt): Use = if (crt.saves) Use.SAVED else Use.HINT_ONLY

    /** A screen's anchor: its [id] and where the player stands in front of it. */
    data class Spot(val id: String, val x: Double, val y: Double, val z: Double)

    /** How far the block of a screen is from the anchor in front of it, at most: the block's middle to the anchor, with some slack. */
    const val MAX_DISTANCE = 2.5

    /**
     * The screen whose anchor is nearest to the block whose middle is at ([x], [y], [z]), if one lies within [maxDistance]; null otherwise. The
     * screens stand far apart (the nearest two are eight blocks away), so the nearest within the slack is the one clicked.
     */
    fun nearest(spots: List<Spot>, x: Double, y: Double, z: Double, maxDistance: Double = MAX_DISTANCE): String? =
        spots.map { it to dist2(it, x, y, z) }
            .filter { (_, d) -> d <= maxDistance * maxDistance }
            .minByOrNull { (_, d) -> d }
            ?.first?.id

    private fun dist2(s: Spot, x: Double, y: Double, z: Double): Double {
        val dx = s.x - x
        val dy = s.y - y
        val dz = s.z - z
        return dx * dx + dy * dy + dz * dz
    }
}
