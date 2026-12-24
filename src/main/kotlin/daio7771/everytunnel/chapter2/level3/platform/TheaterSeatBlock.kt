package daio7771.everytunnel.chapter2.level3.platform

import net.minecraft.block.BlockState
import net.minecraft.block.StairsBlock

/**
 * The seats of the Archives' theatre (Chapter 2, Level 3): the velvet seat and back the audience sits in, in the shape of a stair (a seat to
 * step up by, as the vanilla stair it replaces). [StairsBlock]'s constructor is protected, so the block is a subclass of its own; the map
 * places it as `every_tunnel:theater_seat[facing=south,half=bottom]`.
 */
class TheaterSeatBlock(base: BlockState, settings: Settings) : StairsBlock(base, settings)
