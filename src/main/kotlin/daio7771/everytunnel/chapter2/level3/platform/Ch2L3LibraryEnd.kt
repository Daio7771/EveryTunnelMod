package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveLibrary
import daio7771.everytunnel.chapter2.level3.core.ArchiveLibraryEnd
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket
import net.minecraft.network.packet.s2c.play.TitleS2CPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.text.Text
import net.minecraft.util.math.BlockPos
import java.util.UUID

/**
 * The library's ending (F12C, rules in [ArchiveLibraryEnd]): when the fifth book lies on the desk ([Ch2L3Library.onCompleted]) the white spreads from the desk in a ring
 * ([ArchiveLibraryEnd.WHITE_TICKS]), every block of the library (floor, walls, ceiling, shelves, books; not what has an inventory or the like, nor the invisible lights, nor the door's
 * frame) becoming the white area's own `white_void`, the Stone Maw standing still ([Ch2L3PaleMan.freeze]) until the ring reaches him and takes him, and a drone (a synthesized sound,
 * `event.ch2l3.library_white`) rising with it and stopping short when the white is complete. A moment later the plug in the north wall goes (the plan's gates
 * [ArchiveLibraryEnd.PLUG_GATES] open: wall until then, air after), the hall behind shows with the "Final Level" door shut in its far wall, and the door's name shows as a title.
 * When a player comes near the door (F13) its plain leaf (3 wide, 4 high) slides open, column by column from the west (the plan's gates `final_door_<column>_<material>`).
 * A player who steps into the doorway goes into the white behind and is handed over to the listeners of [onFinished] (Level 4's offices); with none, or if one refuses, the card
 * follows ([Ch2L3Lift.card]).
 *
 * Nothing is saved: the library starting afresh ([Ch2L3Library.begin]) calls [reset], which puts back what the white took (from the plan: [Ch2L3Build.planState]) and shuts the door.
 * Server thread only.
 */
object Ch2L3LibraryEnd {

    /** No neighbour updates (a bookshelf next to a white block is still a bookshelf) and the state forced. */
    private const val FLAGS = Block.NOTIFY_LISTENERS or Block.FORCE_STATE

    /** A block the white will take: where and when (the white's share, 0 to 1). */
    private class Pending(val pos: BlockPos, val threshold: Double)

    /** The ending running: when it began, the desk it spreads from, the blocks it takes, how many it has taken, and how far the door and the card have got. */
    private class Run(val start: Long, val originX: Double, val originZ: Double, val farthest: Double, val queue: List<Pending>, val leaf: Leaf?) {
        var taken = 0
        var paleGone = false
        var doorOpen = false         // the plug is gone and the hall shows
        var slidingSince = -1L       // the tick the door began to open, or -1
        var rings = 0                // how many rings of columns have opened
        var leaving: UUID? = null
        var leaveAt = 0L
    }

    /** Where the door's leaf stands in the world: its blocks' x range and the z of its face on the hall's side. */
    private class Leaf(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int, val wallZ: Int) {
        val faceZ: Double get() = wallZ + 1.0
    }

    private var run: Run? = null

    private val data get() = Ch2L3DataLoader.data

    /** The hall of the door (a zone of the plan) and the place in it a player has to be near for the door to open. */
    private const val GATE_ZONE = "zone_library_gate"
    private const val GATE_ANCHOR = "library_gate_door"

    /** Who takes the player on through the door (Level 4); it returns false if it cannot, and the card is shown instead. */
    private val finished = ArrayList<(ServerPlayerEntity) -> Boolean>()

    /** Registers a hand-over: called, on the server thread, for the player who has gone through the door. */
    fun onFinished(listener: (ServerPlayerEntity) -> Boolean) {
        finished += listener
    }

    /** True from the fifth book to the next [reset]. */
    val running: Boolean get() = run != null

    fun register() {
        ServerLifecycleEvents.SERVER_STOPPED.register { run = null }
        TickProfiler.endServerTick.register(::tick)
        Ch2L3Library.onCompleted(::start)
    }

    /** The library and what wraps it (its floor, ceiling and walls), every cell in, as block coordinates. */
    private class Wrap(val minX: Int, val minY: Int, val minZ: Int, val maxX: Int, val maxY: Int, val maxZ: Int) {
        fun corners() = listOf(minX to minZ, minX to maxZ, maxX to minZ, maxX to maxZ)
    }

    private fun wrapBox(): Wrap? =
        data.anchors.zone(ArchiveLibrary.ZONE)?.box?.let { Wrap(it.minX - 1, it.minY - 1, it.minZ - 1, it.maxX + 1, it.maxY + 1, it.maxZ + 1) }

    /** The door's leaf, from the plan's gates, or null if the plan has none. */
    private fun leaf(): Leaf? {
        val plan = Ch2L3Build.plan
        val cells = leafGates().flatMap { plan.gate(it)?.cells ?: emptyList() }
        if (cells.isEmpty()) return null
        return Leaf(
            cells.minOf { plan.worldX(it.x) }, cells.maxOf { plan.worldX(it.x) }, cells.minOf { plan.worldY(it.y) }, cells.maxOf { plan.worldY(it.y) },
            plan.worldZ(cells.first().z),
        )
    }

    /** Every gate of the door's leaf: the columns in each material. */
    private fun leafGates(): List<String> =
        (0 until ArchiveLibraryEnd.DOOR_COLUMNS).flatMap { column -> ArchiveLibraryEnd.DOOR_MATERIALS.map { ArchiveLibraryEnd.columnGate(column, it) } }

    /** Where the door's hall is: the zone's box. */
    private fun hall() = data.anchors.zone(GATE_ZONE)?.box

    /** Where the white spreads from: the middle of the five places on the desk (x, y, z). */
    private fun origin(): Triple<Double, Double, Double>? {
        val places = (1..ArchiveLibrary.BOOKS).mapNotNull { data.anchors.point(ArchiveLibrary.returnAnchor(it))?.position }
        if (places.isEmpty()) return null
        return Triple(places.sumOf { it.x } / places.size, places.sumOf { it.y } / places.size, places.sumOf { it.z } / places.size)
    }

    /** The fifth book is on the desk: the white begins (nothing happens if it already has; also `/et ch2 l3 library end`). */
    fun start(world: ServerWorld) {
        if (run != null) return
        val box = wrapBox() ?: return
        val (ox, oy, oz) = origin() ?: return
        val leaf = leaf()
        val farthest = box.corners().maxOf { (x, z) -> ArchiveLibraryEnd.distance(x.toDouble(), z.toDouble(), ox, oz) }
        val queue = ArrayList<Pending>()
        val cursor = BlockPos.Mutable()
        for (x in box.minX..box.maxX) for (y in box.minY..box.maxY) for (z in box.minZ..box.maxZ) {
            cursor.set(x, y, z)
            val state = world.getBlockState(cursor)
            if (state.isAir || state.isOf(Blocks.LIGHT) || state.isOf(Ch2Blocks.WHITE_VOID) || world.getBlockEntity(cursor) != null) continue
            val distance = ArchiveLibraryEnd.distance(x + 0.5, z + 0.5, ox, oz)
            queue += Pending(cursor.toImmutable(), ArchiveLibraryEnd.threshold(distance, farthest, x, y, z))
        }
        queue.sortBy { it.threshold }
        Ch2L3PaleMan.freeze()
        run = Run(world.server.ticks.toLong(), ox, oz, farthest, queue, leaf)
        world.playSound(null, ox, oy, oz, Ch2Sounds.CH2L3_LIBRARY_WHITE, SoundCategory.AMBIENT, 4.0f, 1.0f)
        EveryTunnel.LOGGER.info("The library turns white from the desk: {} blocks, over {} ticks", queue.size, ArchiveLibraryEnd.WHITE_TICKS)
    }

    private fun tick(server: MinecraftServer) {
        val current = run ?: return
        val world = Ch2L3.levelWorld(server) ?: return
        val elapsed = (server.ticks - current.start).toInt()
        spreadWhite(world, current, elapsed)
        if (!current.paleGone) takePale(server, current, elapsed)
        if (!current.doorOpen && ArchiveLibraryEnd.doorThere(elapsed) && current.taken >= current.queue.size) openHall(world, current)
        if (current.doorOpen) {
            slide(server, world, current)
            watchDoor(server, current)
        }
    }

    /** The ring goes on: every block whose time has come becomes white. */
    private fun spreadWhite(world: ServerWorld, current: Run, elapsed: Int) {
        val share = ArchiveLibraryEnd.share(elapsed)
        val white = Ch2Blocks.WHITE_VOID.defaultState
        var done = 0
        while (current.taken < current.queue.size && done < ArchiveLibraryEnd.MAX_PER_TICK &&
            (ArchiveLibraryEnd.spread(elapsed) || current.queue[current.taken].threshold <= share)
        ) {
            world.setBlockState(current.queue[current.taken++].pos, white, FLAGS)
            done++
        }
    }

    /** The Stone Maw is taken by the white when the ring reaches him. */
    private fun takePale(server: MinecraftServer, current: Run, elapsed: Int) {
        val man = Ch2L3PaleMan.find(server)
        if (man == null) {
            current.paleGone = true
            return
        }
        val depth = ArchiveLibraryEnd.distance(man.x, man.z, current.originX, current.originZ) / current.farthest
        if (ArchiveLibraryEnd.share(elapsed) >= depth) {
            Ch2L3PaleMan.clear(server)
            current.paleGone = true
        }
    }

    /** The white is complete: the plug in the north wall goes, with a rumble, and the door's name shows to whoever is in the library. */
    private fun openHall(world: ServerWorld, current: Run) {
        for (gate in ArchiveLibraryEnd.PLUG_GATES) Ch2L3Build.setGate(world, gate, "open")
        current.doorOpen = true
        val (x, y, z) = hallCentre() ?: Triple(0.0, 0.0, 0.0)
        world.playSound(null, x, y, z, Ch2Sounds.CH2L3_FLOOR_COLLAPSE, SoundCategory.BLOCKS, 2.0f, 0.6f)
        for (player in world.players) {
            if (!Ch2L3.active(player) || !Ch2L3Library.inside(player)) continue
            player.networkHandler.sendPacket(TitleFadeS2CPacket(ArchiveLibraryEnd.TITLE_FADE_IN, ArchiveLibraryEnd.TITLE_STAY, ArchiveLibraryEnd.TITLE_FADE_OUT))
            player.networkHandler.sendPacket(TitleS2CPacket(Text.translatable(ArchiveLibraryEnd.TITLE_KEY)))
        }
        EveryTunnel.LOGGER.info("The library's wall opens on the hall of the \"Final Level\" door")
    }

    /** The middle of the hall's box, or null. */
    private fun hallCentre(): Triple<Double, Double, Double>? =
        hall()?.let { Triple((it.minX + it.maxX + 1) / 2.0, it.minY + 1.0, (it.minZ + it.maxZ + 1) / 2.0) }

    /** The door opens when a player is near it: after a short wait the leaf slides open, column by column from the west. */
    private fun slide(server: MinecraftServer, world: ServerWorld, current: Run) {
        val leaf = current.leaf ?: return
        val now = server.ticks.toLong()
        if (current.slidingSince < 0) {
            val spot = data.anchors.point(GATE_ANCHOR)?.position ?: return
            val near = server.playerManager.playerList.any { Ch2L3.active(it) && ArchiveLibraryEnd.near(it.x, it.z, spot.x, spot.z) }
            if (!near) return
            current.slidingSince = now
            world.playSound(null, (leaf.minX + leaf.maxX + 1) / 2.0, leaf.minY + 3.0, leaf.faceZ, Ch2Sounds.CH2L3_CRT_ON, SoundCategory.BLOCKS, 2.0f, 0.5f)
            return
        }
        val since = (now - current.slidingSince).toInt()
        val rings = ArchiveLibraryEnd.ringsOpen(since)
        if (rings <= current.rings) return
        if (current.rings == 0) world.playSound(null, (leaf.minX + leaf.maxX + 1) / 2.0, leaf.minY + 3.0, leaf.faceZ, Ch2Sounds.CH2L3_DOOR_OPEN, SoundCategory.BLOCKS, 3.0f, 0.7f)
        for (column in 0 until ArchiveLibraryEnd.DOOR_COLUMNS) {
            if (ArchiveLibraryEnd.ring(column) >= rings) continue
            for (material in ArchiveLibraryEnd.DOOR_MATERIALS) Ch2L3Build.setGate(world, ArchiveLibraryEnd.columnGate(column, material), "open")
        }
        current.rings = rings
    }

    /** A player who steps into the open doorway goes into the white; a moment later the hand-over (or the card). */
    private fun watchDoor(server: MinecraftServer, current: Run) {
        val now = server.ticks.toLong()
        val going = current.leaving
        if (going != null) {
            if (now >= current.leaveAt) {
                server.playerManager.getPlayer(going)?.let { player -> if (!finished.any { it(player) }) Ch2L3Lift.card(player) }
                current.leaving = null
                current.leaveAt = Long.MAX_VALUE
            }
            return
        }
        if (current.leaveAt == Long.MAX_VALUE) return   // the card has been shown once: not again
        if (!ArchiveLibraryEnd.slideDone(if (current.slidingSince < 0) 0 else (now - current.slidingSince).toInt())) return
        val leaf = current.leaf ?: return
        val hall = hall() ?: return
        for (player in server.playerManager.playerList) {
            if (!Ch2L3.active(player) || !hall.contains(player.x, player.y, player.z)) continue
            if (!ArchiveLibraryEnd.entersDoorway(player.x, player.z, leaf.minX, leaf.maxX, leaf.faceZ)) continue
            DeathHooks.sendFade(player, 1f, ArchiveLibraryEnd.DOOR_FADE_SECONDS, DeathHooks.WHITE)
            current.leaving = player.uuid
            current.leaveAt = now + (ArchiveLibraryEnd.DOOR_FADE_SECONDS * 20).toInt()
            EveryTunnel.LOGGER.info("{} steps through the \"Final Level\" door", player.gameProfile.name)
            return
        }
    }

    /**
     * The library starts afresh ([Ch2L3Library.begin]): no ending is running, every block the white took is put back as the plan has it (or as air where the plan has nothing: a
     * book), the Stone Maw's freeze is lifted when he is put, the plug is wall again and the door is shut.
     */
    fun reset(world: ServerWorld) {
        run = null
        val box = wrapBox() ?: return
        val white = Ch2Blocks.WHITE_VOID
        val cursor = BlockPos.Mutable()
        var restored = 0
        for (x in box.minX..box.maxX) for (y in box.minY..box.maxY) for (z in box.minZ..box.maxZ) {
            cursor.set(x, y, z)
            if (!world.getBlockState(cursor).isOf(white)) continue
            world.setBlockState(cursor, Ch2L3Build.planState(cursor) ?: Blocks.AIR.defaultState, FLAGS)
            restored++
        }
        for (gate in ArchiveLibraryEnd.PLUG_GATES + leafGates()) Ch2L3Build.setGate(world, gate, "shut")
        if (restored > 0) EveryTunnel.LOGGER.info("The library's white put back: {} blocks", restored)
    }
}
