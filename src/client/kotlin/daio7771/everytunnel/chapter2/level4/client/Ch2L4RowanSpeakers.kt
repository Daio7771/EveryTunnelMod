package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Speakers
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Boss
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.util.math.Vec3d

/**
 * Rowan's voice in Pale Man 14's studio, out of every wall speaker at once, as the server says (`platform.Ch2L4Boss.ROWAN_PACKET`). Each
 * speaker is a sound of its own at its place, with no falloff by distance: what tells them apart is its share of the line's volume
 * ([Ch2L4Speakers.shares]), kept up to date from the camera, so a cinematic's camera hears him as well as the player does.
 */
object Ch2L4RowanSpeakers {

    /** Ticks a new line is given to show up as playing before it counts as over. */
    private const val START_TICKS = 10

    private val horns = ArrayList<Horn>()
    private var age = 0

    /** True while a line of his is coming out of the speakers (the music makes room for it, [Ch2L4Music]). */
    val speaking: Boolean get() = horns.isNotEmpty()

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L4Boss.ROWAN_PACKET) { client, _, buf, _ ->
            val line = buf.readVarInt()
            val speakers = List(buf.readVarInt()) { Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble()) }
            client.execute { say(client, line, speakers) }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { stop(client) } }
    }

    /** Line [line] (1 to 9) out of [speakers]; any other number only cuts what is being said. */
    private fun say(client: MinecraftClient, line: Int, speakers: List<Vec3d>) {
        stop(client)
        val sound = Ch2Sounds.CH2L4_ROWAN.getOrNull(line - 1) ?: return
        speakers.indices.forEach { index -> horns.add(Horn(sound, speakers, index).also { client.soundManager.play(it) }) }
    }

    private fun tick(client: MinecraftClient) {
        if (client.isPaused || horns.isEmpty()) return
        if (++age > START_TICKS) horns.removeIf { !client.soundManager.isPlaying(it) }
    }

    private fun stop(client: MinecraftClient) {
        horns.forEach { client.soundManager.stop(it) }
        horns.clear()
        age = 0
    }

    private class Horn(sound: SoundEvent, private val speakers: List<Vec3d>, private val index: Int) :
        MovingSoundInstance(sound, SoundCategory.VOICE, SoundInstance.createRandom()) {

        init {
            val at = speakers[index]
            x = at.x
            y = at.y
            z = at.z
            attenuationType = SoundInstance.AttenuationType.NONE
            volume = share()
        }

        /** A far speaker's share is small; it plays all the same, or it would stay mute when the camera comes near. */
        override fun shouldAlwaysPlay(): Boolean = true

        override fun tick() {
            volume = share()
        }

        private fun share(): Float {
            val ear = MinecraftClient.getInstance().gameRenderer.camera.pos
            return Ch2L4Speakers.shares(speakers.map { it.squaredDistanceTo(ear) })[index]
        }
    }
}
