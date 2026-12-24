package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.state.StateManager
import net.minecraft.state.property.BooleanProperty
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.hit.BlockHitResult
import net.minecraft.util.math.BlockPos
import net.minecraft.world.World

/**
 * One of the five books of the library of the fourth dimension (F12B-2, [Ch2L3Library]): a blue-grey hardback lying flat, drawn full bright, the same as
 * Chapter 1 Level 3's office book (its own copy: the chapters share no files). Lying at its spot, a right click picks it up; [DELIVERED] on the librarian's
 * desk, it stays, and a right click on it with another book hands that one in too.
 */
class LibraryBookBlock(settings: Settings, boxes: List<BlockShapes.Box>) : PropBlock(settings, boxes) {

    init {
        defaultState = defaultState.with(DELIVERED, false)
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(DELIVERED)
    }

    @Deprecated("Deprecated in Java")
    override fun onUse(state: BlockState, world: World, pos: BlockPos, player: PlayerEntity, hand: Hand, hit: BlockHitResult): ActionResult {
        if (world.isClient) return ActionResult.SUCCESS
        val server = player as? ServerPlayerEntity ?: return ActionResult.PASS
        val used = if (state.get(DELIVERED)) Ch2L3Library.deliver(server, world as ServerWorld, pos) else Ch2L3Library.pickUp(server, pos)
        return if (used) ActionResult.CONSUME else ActionResult.PASS
    }

    companion object {
        val DELIVERED: BooleanProperty = BooleanProperty.of("delivered")
    }
}
