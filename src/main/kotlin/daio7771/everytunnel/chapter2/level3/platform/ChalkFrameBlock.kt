package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.common.platform.BlockShapes
import daio7771.everytunnel.common.platform.PropBlock
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.state.StateManager
import net.minecraft.util.math.Direction

/**
 * The frame on a pillar of The Archives' Pillars room (F3): a flat board with a chalk drawing of the object that goes on that pillar, the only
 * clue to which is which (no text). One block with a `facing` (the side the drawing faces: the aisle) and an `object` property ([ArchivePropKind],
 * the same one as the props'), a thin plate against the pillar's side. Only to look at: nothing in the level reads it; which pillar takes which
 * object is `level.json`'s `pillars`, and a click on the frame counts as a click on its pillar ([Ch2L3Pillars], by where it is).
 */
class ChalkFrameBlock(settings: Settings) : PropBlock(settings, listOf(BlockShapes.box(0, 0, 14, 16, 16, 16))) {

    init {
        defaultState = defaultState.with(ArchivePropBlock.OBJECT, ArchivePropKind.BLUEPRINT)
    }

    override fun appendProperties(builder: StateManager.Builder<Block, BlockState>) {
        super.appendProperties(builder)
        builder.add(ArchivePropBlock.OBJECT)
    }

    companion object {
        /** The block state of [obj]'s frame, its drawing turned to [facing]. */
        fun stateOf(block: Block, obj: ArchiveObject, facing: Direction): BlockState = ArchivePropBlock.stateOf(block, obj, facing)
    }
}
