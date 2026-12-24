package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveHiding
import daio7771.everytunnel.common.core.level.Position
import net.minecraft.server.network.ServerPlayerEntity

/**
 * The maze's hiding places in the world (F5 revision): which players are hidden from the hunters right now. The places are the anchors named by
 * `level.json` `hiding.spots`; [ArchiveHiding] decides (inside one and still for a moment). Asked by [ArchiveHunterEntity] every tick; server thread only.
 */
object Ch2L3Hiding {

    private val data get() = Ch2L3DataLoader.data
    private val rules get() = data.level.hiding
    private val stillness = ArchiveHiding.Stillness()

    /** The middle of every hiding place whose anchor exists. */
    fun spots(): List<Position> = rules.spots.mapNotNull { data.anchors.point(it)?.position }

    /** [player] is hidden at tick [now]. Asking twice in a tick is harmless. */
    fun hidden(player: ServerPlayerEntity, now: Long): Boolean =
        ArchiveHiding.hidden(rules, spots(), stillness, player.uuid, now, Position(player.x, player.y, player.z))

    /** A noise at ([x], [z]) is made in or at a hiding place and is not heard. */
    fun muffled(x: Double, z: Double): Boolean = ArchiveHiding.muffled(rules, spots(), x, z)

    /** Nobody remembers anything (the level started again). */
    fun reset() = stillness.clear()
}
