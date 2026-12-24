package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.state.StateManager
import net.minecraft.state.property.BooleanProperty

/** A cupboard of the kitchen of Rowan's house: [OPEN] once searched (`Ch2L4House`). */
class HouseCabinetBlock(settings: Settings, boxes: List<BlockShapes.Box>) : PropBlock(settings, boxes) {

    init {
        defaultState = defaultState.with(OPEN, false)
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(OPEN)
    }

    companion object {
        val OPEN: BooleanProperty = BooleanProperty.of("open")
    }
}
