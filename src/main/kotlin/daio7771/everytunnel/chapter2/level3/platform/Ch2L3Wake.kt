package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.core.ElevatorFall
import daio7771.everytunnel.chapter2.level1.core.Anchor
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import java.util.UUID

/**
 * The wake-up in the reception of Level 3, The Archives, after the lift's fall (`level2.platform.Ch2L2Ending`): [start] plays [WAKE]
 * ([ElevatorFall.wake]: out of the fall's black, on the floor, rising to the player's eyes) at the wake anchor, taking over the black the
 * fall left on screen; at its end, or at its skip, the level's first checkpoint is taken ([Ch2L3.wokeUp]) and the control is the player's.
 *
 * Until then the level has no saved game, so leaving the world mid-fall or mid-wake makes CONTINUE stand the player in the lift again and
 * play the fall from its start. A start of the level (a death, a command) drops the scene with no checkpoint. Server thread only.
 */
object Ch2L3Wake {

    val WAKE = Ch2L2GuardScene(
        "wake", { ElevatorFall.wake() }, onSkip = { _, player -> finish(player) },
        idPrefix = "ch2l3_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L3.onStart { player, _ -> drop(player) } },
    )

    /** The players waking up, and the ticks left until they have. */
    private val waking = HashMap<UUID, Int>()

    fun register() {
        WAKE.register()
        TickProfiler.endServerTick.register(::tick)
        Ch2L3.onStart { player, _ -> waking.remove(player.uuid) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> waking.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { waking.clear() }
    }

    /** The wake-up for [player], standing at [at]. False, and nothing happens, if it cannot be played (the caller takes the checkpoint). */
    fun start(player: ServerPlayerEntity, at: Anchor): Boolean {
        val frame = SceneFrame(at.position.x, at.position.y, at.position.z, at.yaw.toDouble())
        if (!WAKE.start(player, frame)) return false
        // The fall's black, held by the fade, handed over to the scene's own (it opens on black).
        DeathHooks.sendFade(player, 0f, 0f)
        waking[player.uuid] = ElevatorFall.wakeTicks
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} wakes in the reception", player.gameProfile.name)
        return true
    }

    private fun tick(server: MinecraftServer) {
        if (waking.isEmpty()) return
        val done = mutableListOf<ServerPlayerEntity>()
        for (entry in waking.entries) {
            val player = server.playerManager.getPlayer(entry.key) ?: continue
            if (entry.value > 0) entry.setValue(entry.value - 1) else done += player
        }
        done.forEach(::finish)
    }

    /** Awake (the scene played through or skipped): the first checkpoint. Idempotent. */
    private fun finish(player: ServerPlayerEntity) {
        if (waking.remove(player.uuid) == null) return
        if (Ch2L3.active(player)) Ch2L3.wokeUp(player)
    }
}
