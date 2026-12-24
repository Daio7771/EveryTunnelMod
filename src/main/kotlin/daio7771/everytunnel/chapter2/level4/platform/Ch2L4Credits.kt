package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.platform.ContinueGame
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Identifier
import java.util.UUID

/**
 * The game's ending, part 4: the credits, after Masterface's broadcast. The server only says when: with the broadcast off the screen it marks
 * them begun, finishes the saved game (there is nothing to go on with, as at the end of Chapter 1) and sends [PACKET]; the client does the
 * rest (`client.Ch2L4CreditsScreen`), down to leaving for the main menu.
 */
object Ch2L4Credits {

    val PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l4_credits")

    /** Ticks after the broadcast has ended. */
    private const val SETTLE = 4

    private class Run(val player: UUID) {
        var waited = 0
    }

    private var run: Run? = null

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        Ch2L4.onStart { player, _ -> started(player) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> if (run?.player == handler.player.uuid) run = null }
        ServerLifecycleEvents.SERVER_STOPPED.register { run = null }
    }

    /** The credits begin for [player] as soon as the broadcast is off the screen. */
    fun begin(player: ServerPlayerEntity) {
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.CREDITS, 0)
        run = Run(player.uuid)
    }

    /** The level (re)started: the broadcast seen and the credits not, they begin. */
    private fun started(player: ServerPlayerEntity) {
        run = null
        val counters = Ch2Progress.ch2L4Counters(player)
        if ((counters[Ch2L4Tasks.ORIGINS] ?: 0) != 0 && (counters[Ch2L4Tasks.CREDITS] ?: 0) == 0) begin(player)
    }

    private fun tick(server: MinecraftServer) {
        val me = run ?: return
        val player = server.playerManager.getPlayer(me.player)
        if (player == null || !player.isAlive) {
            run = null
            return
        }
        if (Ch2L4Origins.SCENE.running || me.waited++ < SETTLE) return
        run = null
        if (!ServerPlayNetworking.canSend(player, PACKET)) return
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.CREDITS, 1)
        ContinueGame.finished(player)
        ServerPlayNetworking.send(player, PACKET, PacketByteBufs.create())
    }
}
