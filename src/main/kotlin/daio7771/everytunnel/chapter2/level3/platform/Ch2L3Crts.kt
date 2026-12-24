package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveCrts
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d

/**
 * The level's CRT screens in the world (F4): a right click on a `crt_screen` block, the main hand, within reach, by a player playing the level
 * (a sneaking one too). The screen that was clicked is the one whose anchor stands in front of that block ([ArchiveCrts.nearest]; the ids are
 * `level.json` `crts`). Then, by [ArchiveCrts.use]:
 *
 * - a screen that saves ([Ch2L3.saveAtCrt]): the game is saved at it, a death or CONTINUE brings the player back in front of it;
 * - one that does not (the maze's): only its hint is shown.
 *
 * Either way the screen switches on (a sound) and the client opens its hint ([PACKET_ID]: the screen's id and whether it saved; the text is the
 * translation of the id, so it follows the client's language). Using a screen has no limit and makes no noise: saving again at any screen just
 * saves again. Singleplayer's world; server thread only.
 */
object Ch2L3Crts {

    /** To the client: the screen's id (a string) and whether the game was saved (a boolean). */
    val PACKET_ID = Identifier(EveryTunnel.MOD_ID, "ch2l3_crt")

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        // Before vanilla's use of a held item on a block, so that a block in the hand is not placed against the screen.
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND || !world.getBlockState(hit.blockPos).isOf(Ch2Blocks.CRT_SCREEN)) return@register ActionResult.PASS
            if (world.isClient) {
                // Only in the level's own dimension (the client shares the data in a single-player game).
                return@register if (world.registryKey.value.toString() == data.anchors.dimension && spotId(hit.blockPos) != null) ActionResult.SUCCESS else ActionResult.PASS
            }
            val server = player as? ServerPlayerEntity ?: return@register ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            use(server, level, hit.blockPos)
        }
    }

    /** The screens' anchors, as the core looks them up. */
    private fun spots(): List<ArchiveCrts.Spot> =
        data.level.crts.mapNotNull { crt -> data.anchors.point(crt.id)?.position?.let { ArchiveCrts.Spot(crt.id, it.x, it.y, it.z) } }

    /** The id of the screen whose block is at [pos], or null. */
    private fun spotId(pos: BlockPos): String? {
        val middle = Vec3d.ofCenter(pos)
        return ArchiveCrts.nearest(spots(), middle.x, middle.y, middle.z)
    }

    /** A right click of [player] on the screen block at [pos]. PASS when it means nothing here (not playing the level, out of reach, a block that is no screen of the level). */
    private fun use(player: ServerPlayerEntity, world: ServerWorld, pos: BlockPos): ActionResult {
        if (!Ch2L3Objects.canAct(player) || world.registryKey.value.toString() != data.anchors.dimension) return ActionResult.PASS
        if (!Ch2L3Objects.withinReach(player, pos)) return ActionResult.PASS
        val id = spotId(pos) ?: return ActionResult.PASS
        return if (activate(player, id)) ActionResult.CONSUME else ActionResult.PASS
    }

    /**
     * Uses the screen [id] for [player]: saves if it saves, switches on, sends the hint. [range] is not checked (the developer command uses this
     * from anywhere). False if the level has no such screen.
     */
    fun activate(player: ServerPlayerEntity, id: String): Boolean {
        val crt = data.level.crt(id) ?: return false
        val saved = ArchiveCrts.use(crt) == ArchiveCrts.Use.SAVED
        if (saved) Ch2L3.saveAtCrt(player, crt)
        val at = data.anchors.point(id)?.position?.let { Vec3d(it.x, it.y + 1.0, it.z) } ?: player.pos
        player.serverWorld.playSound(null, at.x, at.y, at.z, Ch2Sounds.CH2L3_CRT_ON, SoundCategory.BLOCKS, 0.8f, 1.0f)
        send(player, crt.id, saved)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} uses the CRT screen {} ({})", player.gameProfile.name, crt.id, if (saved) "saved" else "hint only")
        return true
    }

    private fun send(player: ServerPlayerEntity, id: String, saved: Boolean) {
        if (!ServerPlayNetworking.canSend(player, PACKET_ID)) return
        val buf = PacketByteBufs.create()
        buf.writeString(id)
        buf.writeBoolean(saved)
        ServerPlayNetworking.send(player, PACKET_ID, buf)
    }

    /** What the screens say, for the developer command: each id, whether it saves, and where the player's game is saved. */
    fun describe(player: ServerPlayerEntity): String {
        val lines = data.level.crts.joinToString("\n") { "  ${it.id}: ${if (it.saves) "saves" else "hint only"}" }
        val at = Ch2Progress.ch2L3Snapshot(player)?.let { "${it.checkpoint} (story reached: ${it.reached})" } ?: "nothing"
        return "CRT screens (${data.level.crts.size}):\n$lines\nSaved at: $at"
    }
}
