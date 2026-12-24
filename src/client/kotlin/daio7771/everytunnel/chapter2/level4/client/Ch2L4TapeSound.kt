package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tape
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Dock
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.util.math.BlockPos

/**
 * The emergency call of the cassette ([Ch2L4Tape]), played here and not by the world: the server tells the client the recorder was started
 * ([Ch2L4Dock.TAPE_PLAY], the recorder's block) and the recording runs from then on at the recorder, its volume following the player's distance to it
 * (full within the radius, falling to nothing at its edge). Away it runs on silent; coming back the player hears what is playing then. The server's
 * `StopSoundS2CPacket` (a death, leaving the level) stops it.
 */
object Ch2L4TapeSound {

    private var playing: Tape? = null

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L4Dock.TAPE_PLAY) { client, _, buf, _ ->
            val at = buf.readBlockPos()
            client.execute { start(client, at) }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { stop(client) } }
    }

    private fun start(client: MinecraftClient, at: BlockPos) {
        stop(client)
        val tape = Tape(at)
        playing = tape
        client.soundManager.play(tape)
    }

    private fun stop(client: MinecraftClient) {
        playing?.let { client.soundManager.stop(it) }
        playing = null
    }

    /** The recording: no attenuation of its own (the volume is [Ch2L4Tape.gain] of the distance, set every tick), so that it can be heard anywhere within the radius. */
    private class Tape(private val at: BlockPos) : MovingSoundInstance(Ch2Sounds.CH2L4_CALL, SoundCategory.BLOCKS, SoundInstance.createRandom()) {

        init {
            attenuationType = SoundInstance.AttenuationType.NONE
            relative = true
            repeat = false
            volume = 0f
        }

        override fun shouldAlwaysPlay(): Boolean = true

        override fun tick() {
            val player = MinecraftClient.getInstance().player
            if (player == null) {
                setDone()
                return
            }
            val distance = Math.sqrt(player.squaredDistanceTo(at.x + 0.5, at.y + 0.5, at.z + 0.5))
            volume = Ch2L4Tape.gain(distance).toFloat()
        }
    }
}
