package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Files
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
 * Puts Chapter 2's Level 4, the Loading Dock and the bunker under it, in the world: the chapter's [MapBuild] for the plan
 * `tools/map/chapter2/ch2l4/generate.py` writes ([MapPlan], at [Ch2L4Files.PLAN]), at its origin (1024, 64, 1792), south of Level 3's, in
 * the anchors' dimension. The whole level (offices, dock, manager's office, stairs, bunker, chamber, studio) is one plan, built once as
 * Level 3 builds its own: the bunker is "loaded" with the rest, and what lives in each zone is set going by the zone's own phase. The
 * world remembers the fingerprint of the plan it was built from (`data/every_tunnel_ch2_l4.dat`). Its own on top: [setGate] (the dock's
 * industrial door, [DOCK_DOOR_GATES], built shut) and [zoneLights].
 */
object Ch2L4Build {

    /** The level of the invisible light blocks of a zone while its lamps are on or flicker (the plan's own for the fill blocks). */
    private const val FILL_LEVEL = 9
    private const val FILL_LEVEL_FLICKER = 4

    private val build = MapBuild("Chapter 2 Level 4", "every_tunnel_ch2_l4", Ch2L4Files.PLAN) { Ch2L4DataLoader.data.anchors.dimension }

    /** The plan's gates that make up the industrial door between the two docks: its two leaves, shut as built. */
    val DOCK_DOOR_GATES = listOf("dock_door_a", "dock_door_b")

    /** The plan, read once. */
    val plan: MapPlan get() = build.plan

    /** The block the plan puts at the world cell [pos], or null where no fill of the plan reaches. */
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

    /** The lowest [rows] rows of the plan's gate [gateId] opened, the rest as they are: a shutter on its way up. */
    fun raiseGate(world: ServerWorld, gateId: String, rows: Int) {
        val gate = plan.gate(gateId) ?: return
        val open = build.state(gate.states["open"] ?: return)
        val floor = gate.cells.minOfOrNull { it.y } ?: return
        for (cell in gate.cells) {
            if (cell.y >= floor + rows) continue
            val pos = BlockPos(plan.worldX(cell.x), plan.worldY(cell.y), plan.worldZ(cell.z))
            if (world.getBlockState(pos) != open) world.setBlockState(pos, open, Block.NOTIFY_ALL)
        }
    }

    /** The plan's lamps and invisible light blocks in the zone [zoneId] in [mode]; how many lamps changed. */
    fun zoneLights(world: ServerWorld, zoneId: String, mode: LightMode): Int {
        val box = Ch2L4DataLoader.data.anchors.zone(zoneId)?.box ?: return 0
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
