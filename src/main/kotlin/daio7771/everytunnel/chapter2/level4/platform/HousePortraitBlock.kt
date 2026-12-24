package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.state.StateManager
import net.minecraft.state.property.IntProperty

/** A portrait of the dining room of Rowan's house: its [EYES] are shut (0), half open (1) or open (2) (`Ch2L4House`). */
class HousePortraitBlock(settings: Settings, boxes: List<BlockShapes.Box>) : PropBlock(settings, boxes) {

    init {
        defaultState = defaultState.with(EYES, 0)
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(EYES)
    }

    companion object {
        val EYES: IntProperty = IntProperty.of("eyes", 0, 2)
    }
}
