package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d

/**
 * The white area's two doors (F7.5, `level.json` `whiteArea.doors`): the one that leaves the White Room and the one at the end of the last room. Each is a
 * plan gate (`tools/map/chapter2/ch2l3/decor.py`, `white_doors`) built shut, a leaf of the mod's `white_door` block, two blocks wide and three high. A click on its leaf opens
 * it (the whole gate becomes air); the way on is a teleport at the end of the hall behind ([Ch2L3Teleports]).
 *
 * A door shuts again by itself once nobody who is playing the level is within [FAR] blocks of it (checked once a second, and only where its chunks are
 * loaded, so a door left open after a death or a jump is shut by the time the player is back at the start). The click's sound is its own (`event.ch2l3.white_door`, F9). Server thread only.
 */
object Ch2L3WhiteDoors {

    /** How near the player must be to open a door (blocks, from the eye to the block's middle). */
    private const val REACH = 5.0

    /** How far from every player a door must be to shut itself (blocks). */
    private const val FAR = 10.0

    /** Ticks between two checks for a door to shut. */
    private const val CHECK_EVERY = 20

    private var ticks = 0

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND || world.isClient) return@register ActionResult.PASS
            if (data.level.whiteArea.doors.isEmpty() || !world.getBlockState(hit.blockPos).isOf(Ch2Blocks.WHITE_DOOR)) return@register ActionResult.PASS
            val server = player as? ServerPlayerEntity ?: return@register ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            if (!Ch2L3Objects.canAct(server) || level.registryKey.value.toString() != data.anchors.dimension) return@register ActionResult.PASS
            val gate = gateAt(hit.blockPos) ?: return@register ActionResult.PASS
            if (server.eyePos.distanceTo(Vec3d.ofCenter(hit.blockPos)) <= REACH) open(level, gate, hit.blockPos)
            ActionResult.SUCCESS
        }
        TickProfiler.endServerTick.register(::tick)
    }

    /** The id of the door whose leaf has a cell at [pos], or null. */
    private fun gateAt(pos: BlockPos): String? {
        val plan = Ch2L3Build.plan
        return data.level.whiteArea.doors.firstOrNull { id ->
            plan.gate(id)?.cells?.any { plan.worldX(it.x) == pos.x && plan.worldY(it.y) == pos.y && plan.worldZ(it.z) == pos.z } == true
        }
    }

    private fun open(world: ServerWorld, gate: String, at: BlockPos) {
        if (!Ch2L3Build.setGate(world, gate, "open")) return
        world.playSound(null, at.x + 0.5, at.y + 0.5, at.z + 0.5, Ch2Sounds.CH2L3_WHITE_DOOR, SoundCategory.BLOCKS, 1.0f, 1.0f)
    }

    private fun tick(server: MinecraftServer) {
        if (++ticks % CHECK_EVERY != 0) return
        val doors = data.level.whiteArea.doors
        if (doors.isEmpty()) return
        val playing = server.playerManager.playerList.filter { Ch2L3.active(it) }
        if (playing.isEmpty()) return
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val plan = Ch2L3Build.plan
        for (id in doors) {
            val cell = plan.gate(id)?.cells?.firstOrNull() ?: continue
            val x = plan.worldX(cell.x) + 0.5
            val y = plan.worldY(cell.y) + 0.5
            val z = plan.worldZ(cell.z) + 0.5
            val near = playing.any { it.serverWorld == world && it.squaredDistanceTo(x, y, z) <= FAR * FAR }
            if (!near && Ch2L3Build.gateLoaded(world, id)) Ch2L3Build.setGate(world, id, "shut")
        }
    }
}
