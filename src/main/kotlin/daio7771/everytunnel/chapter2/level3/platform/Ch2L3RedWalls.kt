package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveRedWalls
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.TickProfiler
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory

/**
 * The maze's three red walls (F6): iron bars that close an opening of the maze behind the player once they have crossed it
 * ([ArchiveRedWalls.crossed]), so the way back is shut and the only way is on. Each is a gate of the plan named like its anchor (`redwall_1..3`),
 * open as built. As the pillars and the Big Door are, a wall is derived from the level's counters (`redwall_<n>_closed`): the world follows them
 * ([syncWorld], from `Ch2L3Objects.sync` and again every [SYNC_TICKS] for the player's loaded chunks), so a death before the ventilation (the
 * counters go back to checkpoint 2's) opens the walls again and one after it (checkpoint 3's) keeps them shut. The close is a placeholder
 * sound (the Big Door's mechanism, higher) until the level's sound design (F9). Server thread only.
 */
object Ch2L3RedWalls {

    /** How often (ticks) each player's place is compared with the open walls. */
    private const val CHECK_TICKS = 4

    /** How often (ticks) the world is made to agree with the counters again, for chunks that were not loaded the last time. */
    private const val SYNC_TICKS = 40

    private val data get() = Ch2L3DataLoader.data
    private val rules get() = data.level.redWalls

    fun register() {
        TickProfiler.endServerTick.register(::tick)
    }

    /** Sets every wall's gate as [counters] say, in the chunks that are loaded. Idempotent. */
    fun syncWorld(world: ServerWorld, counters: Map<String, Int>) {
        for (wall in rules.walls) {
            if (!Ch2L3Build.gateLoaded(world, wall)) continue
            Ch2L3Build.setGate(world, wall, if (ArchiveRedWalls.isClosed(counters, wall)) "shut" else "open")
        }
    }

    private fun tick(server: MinecraftServer) {
        if (server.ticks % CHECK_TICKS != 0) return
        val syncNow = server.ticks % SYNC_TICKS == 0
        for (player in server.playerManager.playerList) {
            if (!Ch2L3Objects.canAct(player)) continue
            val world = player.serverWorld
            if (world.registryKey.value.toString() != data.anchors.dimension) continue
            for (wall in rules.walls) {
                if (ArchiveRedWalls.isClosed(Ch2Progress.ch2L3Counters(player), wall)) continue
                val anchor = data.anchors.point(wall) ?: continue
                if (ArchiveRedWalls.crossed(rules, anchor.position.x, anchor.position.z, anchor.yaw, player.x, player.z)) close(player, world, wall)
            }
            if (syncNow) syncWorld(world, Ch2Progress.ch2L3Counters(player))
        }
    }

    /** Wall [wall] closes behind [player]: counted, the bars come down, and the mechanism is heard. */
    private fun close(player: ServerPlayerEntity, world: ServerWorld, wall: String) {
        Ch2Progress.setCh2L3Counter(player, ArchiveRedWalls.counter(wall), 1)
        syncWorld(world, Ch2Progress.ch2L3Counters(player))
        data.anchors.point(wall)?.let {
            world.playSound(null, it.position.x, it.position.y + 1.5, it.position.z, Ch2Sounds.CH2L3_DOOR_OPEN, SoundCategory.BLOCKS, 2.0f, 1.8f)
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the red wall {} closes behind {}", wall, player.gameProfile.name)
    }

    // --- the developer commands ([Ch2L3Commands]) ------------------------------------------------------

    /** One line per wall: closed or open by the counters, and the gate's state in the world. */
    fun describe(player: ServerPlayerEntity): List<String> {
        val counters = Ch2Progress.ch2L3Counters(player)
        val world = Ch2L3Objects.levelWorld(player.server)
        return rules.walls.map { wall ->
            val gate = Ch2L3Build.plan.gate(wall)
            val where = data.anchors.point(wall)?.let { "(%.0f, %.0f, %.0f)".format(it.position.x, it.position.y, it.position.z) } ?: "no anchor"
            val loaded = if (world != null && gate != null) (if (Ch2L3Build.gateLoaded(world, wall)) "loaded" else "not loaded") else "no gate"
            "$wall at $where: ${if (ArchiveRedWalls.isClosed(counters, wall)) "closed" else "open"} by the counters ($loaded)"
        }
    }

    /** Counts wall [wall] closed ([closed]) or open, and the world follows; false if the level has no such wall. */
    fun set(player: ServerPlayerEntity, wall: String, closed: Boolean): Boolean {
        if (wall !in rules.walls) return false
        Ch2Progress.setCh2L3Counter(player, ArchiveRedWalls.counter(wall), if (closed) 1 else 0)
        Ch2L3Objects.levelWorld(player.server)?.let { syncWorld(it, Ch2Progress.ch2L3Counters(player)) }
        return true
    }

    /** Every wall open again. */
    fun reset(player: ServerPlayerEntity) {
        for (wall in rules.walls) Ch2Progress.setCh2L3Counter(player, ArchiveRedWalls.counter(wall), 0)
        Ch2L3Objects.levelWorld(player.server)?.let { syncWorld(it, Ch2Progress.ch2L3Counters(player)) }
    }
}
