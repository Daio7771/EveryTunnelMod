package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import java.util.UUID

/**
 * A part of the game's ending that plays over the screen after the one before it. The player is held where they are; the scene watched or
 * skipped is remembered, and until it is, entering the level again plays it.
 *
 * @param name the scene's name, and the level counter that remembers it was seen.
 * @param before the counter that says the part before is over: not 0 once it is.
 * @param waitsFor whether the part before is still on screen.
 * @param next what follows this part.
 */
class Ch2L4EndingPart(
    private val name: String,
    timeline: () -> Timeline,
    private val before: String,
    private val waitsFor: () -> Boolean,
    private val next: (ServerPlayerEntity) -> Unit,
) {

    val scene = Ch2L2GuardScene(
        name, { timeline() },
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    ) { _, player -> done(player) }

    private class Run(val player: UUID) {
        var waited = 0
        var playing = false
    }

    private var run: Run? = null

    fun register() {
        scene.register()
        TickProfiler.endServerTick.register(::tick)
        Ch2L4.onStart { player, _ -> started(player) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> if (run?.player == handler.player.uuid) run = null }
        ServerLifecycleEvents.SERVER_STOPPED.register { run = null }
    }

    /** This part begins for [player] as soon as the one before is off the screen. */
    fun begin(player: ServerPlayerEntity) {
        Ch2Progress.setCh2L4Counter(player, name, 0)
        run = Run(player.uuid)
    }

    private fun done(player: ServerPlayerEntity) {
        // Once: the scene may report its end and this also see that it is no longer running.
        if (run?.player != player.uuid) return
        run = null
        Ch2Progress.setCh2L4Counter(player, name, 1)
        next(player)
    }

    /** The level (re)started: the part before over and this one not yet seen, it begins. */
    private fun started(player: ServerPlayerEntity) {
        run = null
        val counters = Ch2Progress.ch2L4Counters(player)
        if ((counters[before] ?: 0) != 0 && (counters[name] ?: 0) == 0) begin(player)
    }

    private fun tick(server: MinecraftServer) {
        val me = run ?: return
        val player = server.playerManager.getPlayer(me.player)
        if (player == null || !player.isAlive) {
            run = null
            return
        }
        if (me.playing) {
            if (!scene.running) done(player)
            return
        }
        if (waitsFor() || me.waited++ < SETTLE) return
        me.playing = true
        if (!scene.start(player, SceneFrame(player.x, player.y, player.z, player.yaw.toDouble()))) done(player)
    }

    private companion object {
        /** Ticks after the part before has ended. */
        const val SETTLE = 4
    }
}
