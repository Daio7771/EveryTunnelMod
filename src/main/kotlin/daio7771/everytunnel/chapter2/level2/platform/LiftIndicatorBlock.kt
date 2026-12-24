package daio7771.everytunnel.chapter2.level2.platform

import daio7771.everytunnel.chapter2.core.ElevatorFall
import daio7771.everytunnel.common.platform.BlockShapes
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.block.ShapeContext
import net.minecraft.state.StateManager
import net.minecraft.state.property.DirectionProperty
import net.minecraft.state.property.IntProperty
import net.minecraft.state.property.Properties
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Direction
import net.minecraft.util.shape.VoxelShape
import net.minecraft.world.BlockView

/**
 * The service lift's floor indicator, on the cab's wall by the gate (Level 2's map, `lift_indicator`): a small black panel showing one of
 * [ElevatorFall.LABELS] ([SHOWN]; 0 dark), lit. `Ch2L2Ending` sets it on the fall's ticks ([ElevatorFall.indicatorAt]). As built it shows B4.
 */
class LiftIndicatorBlock(settings: Settings) : Block(settings) {

    init {
        defaultState = stateManager.defaultState.with(FACING, Direction.NORTH).with(SHOWN, ElevatorFall.label("B4"))
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        builder.add(FACING, SHOWN)
    }

    @Deprecated("Deprecated in Java")
    override fun getOutlineShape(state: BlockState, world: BlockView, pos: BlockPos, context: ShapeContext): VoxelShape =
        SHAPES.getValue(state.get(FACING))

    companion object {
        val FACING: DirectionProperty = Properties.HORIZONTAL_FACING
        val SHOWN: IntProperty = IntProperty.of("shown", 0, ElevatorFall.LABELS.size - 1)

        /** Lit while it shows something. */
        fun luminance(state: BlockState): Int = if (state.get(SHOWN) > 0) 4 else 0

        private val SHAPES = BlockShapes.horizontal(listOf(BlockShapes.box(3, 4, 14, 13, 12, 16)))
    }
}
