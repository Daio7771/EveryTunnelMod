package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Room
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Soundscape
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.Ambience
import daio7771.everytunnel.common.platform.AmbienceHooks
import daio7771.everytunnel.common.platform.DeathHooks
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
 * Tells each player in Level 4 what to hear ([Ch2L4Soundscape]): the ambience of their zone through the common [AmbienceHooks], and the music in a packet of its own
 * ([MUSIC_PACKET]: the sound's id and its volume, an empty id for silence) that `client.Ch2L4Music` plays. Looked at every [EVERY] ticks and sent only when it changes;
 * a player who leaves the level gets silence once.
 */
object Ch2L4SoundscapeHooks {

    val MUSIC_PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l4_music")

    private const val EVERY = 5

    private class Heard(var ambience: Ambience = Ambience.NONE, var music: Ch2L4Soundscape.Music? = null)

    private val heard = HashMap<UUID, Heard>()

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> heard.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { heard.clear() }
    }

    private fun tick(server: MinecraftServer) {
        if (server.ticks % EVERY != 0) return
        val anchors = Ch2L4DataLoader.data.anchors
        for (player in server.playerManager.playerList) {
            val inLevel = Ch2L4.active(player) && player.serverWorld.registryKey.value.toString() == anchors.dimension
            if (!inLevel) {
                if (heard.remove(player.uuid) != null) {
                    AmbienceHooks.offer(player, Ambience.NONE)
                    send(player, null)
                }
                continue
            }
            val zones = anchors.zones.filter { it.box.contains(player.x, player.y, player.z) }.map { it.id }.toSet()
            val now = heard.getOrPut(player.uuid) { Heard() }
            now.ambience = Ch2L4Soundscape.ambience(zones) ?: now.ambience
            // Offered every time: whoever else sends an ambience (a reload, say) is put right within a moment.
            AmbienceHooks.offer(player, now.ambience)

            val music = if (player.isAlive && !DeathHooks.isDying(player)) Ch2L4Soundscape.music(situation(player, zones)) else null
            if (music != now.music) {
                now.music = music
                send(player, music)
            }
        }
    }

    private fun situation(player: ServerPlayerEntity, zones: Set<String>): Ch2L4Soundscape.Situation {
        val state = Ch2L4.state(player)
        val room = Ch2Progress.ch2L4Counters(player)[Ch2L4Tasks.HOUSE_ROOM] ?: 0
        return Ch2L4Soundscape.Situation(
            zones = zones,
            running = state == Ch2L4State.DIRECTOR && Ch2L4Director.running(player),
            bossFighting = Ch2L4Boss.fighting(player),
            bossEnraged = Ch2L4Boss.enraged(player),
            portraits = state == Ch2L4State.BUNKER && room == Ch2L4Room.DINING.number && DINING_ZONE in zones,
        )
    }

    private fun send(player: ServerPlayerEntity, music: Ch2L4Soundscape.Music?) {
        if (!ServerPlayNetworking.canSend(player, MUSIC_PACKET)) return
        val buf = PacketByteBufs.create()
        buf.writeString(music?.id ?: "")
        buf.writeFloat(music?.volume?.toFloat() ?: 0f)
        ServerPlayNetworking.send(player, MUSIC_PACKET, buf)
    }

    private const val DINING_ZONE = "zone_house_dining"
}
