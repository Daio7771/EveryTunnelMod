package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Files
import daio7771.everytunnel.chapter2.platform.MapBuild
import daio7771.everytunnel.common.platform.FluorescentLightBlock
import daio7771.everytunnel.common.platform.LightMode
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.block.LightBlock
import net.minecraft.server.MinecraftServer
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.math.BlockPos

/**
 * Puts Chapter 2's Level 3, The Archives, in the world: the chapter's [MapBuild] for the plan `tools/map/chapter2/ch2l3/generate.py`
 * writes ([MapPlan], at [Ch2L3Files.PLAN]), at its origin (1024, 64, 1536), south of Level 2's, in the anchors' dimension. The world
 * remembers the fingerprint of the plan it was built from (`data/every_tunnel_ch2_l3.dat`). F1's map, geometry only (`tools/map/chapter2/ch2l3/`); the Big Door is a pair of [MapPlan.gates]
 * ([BIG_DOOR_GATES]), built shut; F3 opens it when the six pillars have their objects (`Ch2L3Objects.sync`, `Ch2L3Pillars`). Its own on top: [setGate], and [zoneLights], the lamps of a zone on, flickering or off (`level.json`, `lights`), as Level 2's.
 */
object Ch2L3Build {

    /**
     * The level of the invisible light blocks of the wooden rooms (`styles.wood.light.level`; the ventilation's are 12 and the white area's 15, as the
     * plan has them), and while their room's lamps flicker. [zoneLights] in `ON` sets every fill block of its zone to this level: F1 lists only
     * the reception in `level.json`'s `lights`, so the others keep the plan's.
     */
    private const val FILL_LEVEL = 14
    private const val FILL_LEVEL_FLICKER = 6

    private val build = MapBuild("Chapter 2 Level 3", "every_tunnel_ch2_l3", Ch2L3Files.PLAN) { Ch2L3DataLoader.data.anchors.dimension }

    /** The plan's gates that make up the Big Door: the two leaves, and the seam between them. Shut as built; the six pillars open them ([Ch2L3Pillars]). */
    const val BIG_DOOR_LEAVES = "big_door"
    const val BIG_DOOR_SEAM = "big_door_seam"
    val BIG_DOOR_GATES = listOf(BIG_DOOR_LEAVES, BIG_DOOR_SEAM)

    /** The plan, read once. */
    val plan: MapPlan get() = build.plan

    /** The block the plan puts at the world cell [pos], or null where no fill of the plan reaches (the chase puts its corridor back with it). */
    fun planState(pos: BlockPos) = build.planState(pos)

    /** Why the last [MapBuild.Asked.FAILED] failed. */
    val lastProblem: String? get() = build.lastProblem

    fun register() = build.register()

    /** Builds the level if it is not built (or, with [rebuild], again), then calls [whenDone] on the server thread. */
    fun ask(server: MinecraftServer, rebuild: Boolean, whenDone: () -> Unit): MapBuild.Asked = build.ask(server, rebuild, whenDone)

    /** The plan's gate [gateId] set to its state [state] ("shut", "open"); false if the plan has no such gate or state. */
    fun setGate(world: ServerWorld, gateId: String, state: String): Boolean {
        val gate = plan.gate(gateId) ?: return false
        val block = build.state(gate.states[state] ?: return false)
        for (cell in gate.cells) {
            val pos = BlockPos(plan.worldX(cell.x), plan.worldY(cell.y), plan.worldZ(cell.z))
            if (world.getBlockState(pos) != block) world.setBlockState(pos, block, Block.NOTIFY_ALL)
        }
        return true
    }

    /** Every cell of the plan's gate [gateId] is in a loaded chunk (so that [setGate] loads nothing); false if the plan has no such gate. */
    fun gateLoaded(world: ServerWorld, gateId: String): Boolean {
        val gate = plan.gate(gateId) ?: return false
        return gate.cells.all { world.isChunkLoaded(BlockPos(plan.worldX(it.x), plan.worldY(it.y), plan.worldZ(it.z))) }
    }

    /** The plan's lamps and invisible light blocks in the zone [zoneId] in [mode]; how many lamps changed. */
    fun zoneLights(world: ServerWorld, zoneId: String, mode: LightMode): Int {
        val box = Ch2L3DataLoader.data.anchors.zone(zoneId)?.box ?: return 0
        var changed = 0
        for (cell in plan.lights) {
            val pos = BlockPos(plan.worldX(cell.x), plan.worldY(cell.y), plan.worldZ(cell.z))
            if (!box.contains(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)) continue
            val state = world.getBlockState(pos)
            val block = state.block as? FluorescentLightBlock ?: continue
            if (state.get(FluorescentLightBlock.MODE) == mode) continue
            world.setBlockState(pos, FluorescentLightBlock.withMode(state, mode), Block.NOTIFY_ALL)
            if (mode == LightMode.FLICKER) world.scheduleBlockTick(pos, block, 20 + world.random.nextInt(40))
            changed++
        }
        // The room's invisible light blocks go with its lamps: full, half while they flicker, none.
        val level = when (mode) {
            LightMode.ON -> FILL_LEVEL
            LightMode.FLICKER -> FILL_LEVEL_FLICKER
            LightMode.OFF -> 0
        }
        for (cell in plan.dim) {
            val pos = BlockPos(plan.worldX(cell.x), plan.worldY(cell.y), plan.worldZ(cell.z))
            if (!box.contains(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)) continue
            val state = world.getBlockState(pos)
            if (!state.isOf(Blocks.LIGHT) || state.get(LightBlock.LEVEL_15) == level) continue
            world.setBlockState(pos, state.with(LightBlock.LEVEL_15, level), Block.NOTIFY_ALL)
        }
        return changed
    }
}
