package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4SurvivorPlaces
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.world.ServerWorld

/**
 * Puts the survivors in their corridor ([Ch2L4SurvivorPlaces]) while the player of the level is near it, and takes them away when they are not.
 * Server thread only.
 */
object Ch2L4Survivors {

    private val data get() = Ch2L4DataLoader.data

    /** How often (ticks) it looks. */
    private const val EVERY = 20

    /** They are there with the player this near the corridor (blocks on the plane, and in height). */
    private const val NEAR = 32.0
    private const val NEAR_HEIGHT = 8.0

    private val standing = ArrayList<SurvivorEntity>()

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        Ch2L4.onStart { _, _ -> clear() }
        ServerLifecycleEvents.SERVER_STOPPED.register { standing.clear() }
    }

    private fun tick(server: MinecraftServer) {
        if (server.ticks % EVERY != 0) return
        val start = data.anchors.point(Ch2L4Props.SURVIVORS_START)?.position ?: return
        val end = data.anchors.point(Ch2L4Props.SURVIVORS_END)?.position ?: return
        val world = Ch2L4.levelWorld(server) ?: return
        val near = server.playerManager.playerList.any {
            Ch2L4.active(it) && Math.abs(it.y - start.y) < NEAR_HEIGHT && it.x > start.x - NEAR && it.x < end.x + NEAR && Math.abs(it.z - start.z) < NEAR
        }
        when {
            !near -> clear()
            standing.isEmpty() || standing.any { it.isRemoved } -> {
                clear()
                stand(world, start, end)
            }
        }
    }

    private fun stand(world: ServerWorld, start: Position, end: Position) {
        val nooks = (1..Ch2L4SurvivorPlaces.NOOKS).map {
            val point = data.anchors.point(Ch2L4Props.survivorNook(it)) ?: return
            Ch2L4SurvivorPlaces.Nook(point.position, point.yaw)
        }
        for (spot in Ch2L4SurvivorPlaces.all(nooks, start, end)) {
            val entity = Ch2Entities.SURVIVOR.create(world) ?: continue
            entity.refreshPositionAndAngles(spot.at.x, spot.at.y, spot.at.z, spot.yaw, 0f)
            entity.variant = spot.variant
            entity.sign = spot.sign
            entity.size = spot.scale
            if (world.spawnEntity(entity)) standing += entity
        }
    }

    private fun clear() {
        standing.forEach { it.discard() }
        standing.clear()
    }
}
