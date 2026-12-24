package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Solid
import net.minecraft.block.Block
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.math.BlockPos

/** The world as `core.Ch2L4Bodies` and `core.Ch2L4Camera` see it. */
object Ch2L4Solids {

    /** What a body bumps into or a camera cannot see through in [world]; blocks of [ignored] (the crane's container, gone in a moment) do not count, an unloaded chunk does. */
    fun of(world: ServerWorld, ignored: Block? = null): Ch2L4Solid = Ch2L4Solid { x, y, z ->
        val pos = BlockPos(x, y, z)
        if (!world.isChunkLoaded(pos)) return@Ch2L4Solid true
        val state = world.getBlockState(pos)
        !state.isAir && (ignored == null || !state.isOf(ignored)) && (state.isOpaque || !state.getCollisionShape(world, pos).isEmpty)
    }
}
