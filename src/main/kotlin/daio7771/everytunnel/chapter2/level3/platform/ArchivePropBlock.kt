package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.block.ShapeContext
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.state.StateManager
import net.minecraft.state.property.EnumProperty
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.StringIdentifiable
import net.minecraft.util.hit.BlockHitResult
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Direction
import net.minecraft.util.shape.VoxelShape
import net.minecraft.world.BlockView
import net.minecraft.world.World

/** Which thing a [ArchivePropBlock] shows: one value per [ArchiveObject] (both Loot desks show the same). */
enum class ArchivePropKind(val obj: ArchiveObject) : StringIdentifiable {
    BLUEPRINT(ArchiveObject.BLUEPRINT),
    HARD_HAT(ArchiveObject.HARD_HAT),
    FLASK(ArchiveObject.FLASK),
    GEIGER(ArchiveObject.GEIGER),
    GUARD_LIGHT(ArchiveObject.GUARD_LIGHT),
    WIRE_CUBE(ArchiveObject.WIRE_CUBE),
    LOOT(ArchiveObject.LOOT);

    override fun asString(): String = obj.id
}

/**
 * What stands on an office's desk in The Archives (F2): the object to pick up, one block with a `facing` and an `object` property
 * ([ArchivePropKind]) that picks its model. Small: the object itself has no collision, never an obstacle.
 *
 * A right click picks it up ([Ch2L3Objects.pickUp], server side only). Which desk it is, and so whether the click counts, is decided by
 * where it stands (the anchors `prop_<office>`), never by the block's own state, so one placed anywhere else is inert. The map builds
 * them and [Ch2L3Objects.sync] puts each back or takes it away to agree with the level's counters.
 *
 * It takes the place of its desk's middle slab: its model carries that slab (the lower half of the block) with the object on top, and the slab
 * is what collides (nothing of the object does), so the desk stays whole and walkable whether the prop is there or not.
 */
class ArchivePropBlock(settings: Settings) : PropBlock(settings, listOf(BlockShapes.box(0, 0, 0, 16, 8, 16), BlockShapes.box(4, 8, 4, 12, 17, 12))) {

    init {
        defaultState = defaultState.with(OBJECT, ArchivePropKind.BLUEPRINT)
    }

    @Deprecated("Deprecated in Java")
    override fun getCollisionShape(state: BlockState, world: BlockView, pos: BlockPos, context: ShapeContext): VoxelShape = SLAB

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(OBJECT)
    }

    @Deprecated("Deprecated in Java")
    override fun onUse(state: BlockState, world: World, pos: BlockPos, player: PlayerEntity, hand: Hand, hit: BlockHitResult): ActionResult {
        if (world.isClient) return ActionResult.SUCCESS
        val server = player as? ServerPlayerEntity ?: return ActionResult.PASS
        val level = world as? ServerWorld ?: return ActionResult.PASS
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS
        return Ch2L3Objects.pickUp(server, level, pos)
    }

    companion object {
        /** The desk's slab that the block stands in the place of: the only part of it that collides. */
        private val SLAB: VoxelShape = Block.createCuboidShape(0.0, 0.0, 0.0, 16.0, 8.0, 16.0)

        val OBJECT: EnumProperty<ArchivePropKind> = EnumProperty.of("object", ArchivePropKind::class.java)

        /** The block state of [obj]'s prop turned to [facing]. */
        fun stateOf(block: Block, obj: ArchiveObject, facing: Direction): BlockState =
            block.defaultState
                .with(PropBlock.FACING, facing)
                .with(OBJECT, ArchivePropKind.entries.first { it.obj == obj })
    }
}
