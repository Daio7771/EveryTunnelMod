package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.state.StateManager
import net.minecraft.state.property.BooleanProperty

/** The gas valve of the kitchen of Rowan's house: its handwheel is missing until [WHEEL] (`Ch2L4House`). */
class HouseValveBlock(settings: Settings, boxes: List<BlockShapes.Box>) : PropBlock(settings, boxes) {

    init {
        defaultState = defaultState.with(WHEEL, false)
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(WHEEL)
    }

    companion object {
        val WHEEL: BooleanProperty = BooleanProperty.of("wheel")
    }
}
