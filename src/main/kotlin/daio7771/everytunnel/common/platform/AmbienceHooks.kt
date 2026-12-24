package daio7771.everytunnel.common.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.LevelManager
import daio7771.everytunnel.common.core.PlayerLocation
import daio7771.everytunnel.common.core.PlayerLocationTracker
import daio7771.everytunnel.common.core.level.LevelDefinition
import daio7771.everytunnel.common.core.level.Ambience
import daio7771.everytunnel.common.core.level.RandomSound
import daio7771.everytunnel.common.world.LevelTriggers
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.network.PacketByteBuf
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Identifier
import java.util.UUID

/**
 * Sends each player the ambience of where they are (see `common.core.level.Ambience`): their level's,
 * or that of a zone with its own ([LevelDefinition.ambienceIn]; Level 3's library and bunker).
 * Sent whenever it changes as they move (including joining), and after `/reload`, since that
 * can change the level files. Outside every level they get [Ambience.NONE]. The client plays it
 * (`common.client.effects.AmbiencePlayer`), because looping and random positioned sounds are
 * per player and need no server work. A level that does not come from the level files sends its
 * own through [offer].
 */
object AmbienceHooks {

    val PACKET_ID = Identifier(EveryTunnel.MOD_ID, "ambience")

    @Volatile
    private var server: MinecraftServer? = null

    // Server thread only. Player -> the ambience last sent to them.
    private val sent = mutableMapOf<UUID, Ambience>()

    fun register() {
        ServerLifecycleEvents.SERVER_STARTED.register { server = it }
        // A player who comes back starts in silence on their side, so what was last sent no longer counts.
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> sent.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            server = null
            sent.clear()
        }
        LevelTriggers.register { change ->
            val player = server?.playerManager?.getPlayer(change.playerId) ?: return@register
            val ambience = ambienceAt(change.current)
            if (change.levelChanged || sent[player.uuid] != ambience) send(player, ambience)
        }
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { server, _, success ->
            if (success) {
                for (player in server.playerManager.playerList) {
                    send(player, ambienceAt(PlayerLocationTracker.locationOf(player.uuid)))
                }
            }
        }
    }

    /** Sends [ambience] to [player] unless it is already what they were last sent: for a level with ambiences of its own. */
    fun offer(player: ServerPlayerEntity, ambience: Ambience) {
        if (sent[player.uuid] != ambience) send(player, ambience)
    }

    private fun ambienceAt(location: PlayerLocation): Ambience {
        val level = location.levelId?.let { LevelManager.get(it) } ?: return Ambience.NONE
        return level.ambienceIn(location.zones.filter { it.levelId == level.id }.map { it.zoneId }.toSet())
    }

    private fun send(player: ServerPlayerEntity, ambience: Ambience) {
        if (!ServerPlayNetworking.canSend(player, PACKET_ID)) return
        sent[player.uuid] = ambience
        val buf = PacketByteBufs.create()
        write(buf, ambience)
        ServerPlayNetworking.send(player, PACKET_ID, buf)
    }

    fun write(buf: PacketByteBuf, ambience: Ambience) {
        buf.writeString(ambience.loop ?: "")
        buf.writeDouble(ambience.loopVolume)
        buf.writeVarInt(ambience.randomSounds.size)
        for (sound in ambience.randomSounds) {
            buf.writeString(sound.sound)
            buf.writeDouble(sound.minInterval)
            buf.writeDouble(sound.maxInterval)
            buf.writeDouble(sound.minDistance)
            buf.writeDouble(sound.maxDistance)
            buf.writeDouble(sound.volume)
        }
    }

    fun read(buf: PacketByteBuf): Ambience {
        val loop = buf.readString().ifEmpty { null }
        val loopVolume = buf.readDouble()
        val sounds = List(buf.readVarInt()) {
            RandomSound(buf.readString(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble())
        }
        return Ambience(loop, loopVolume, sounds)
    }
}
