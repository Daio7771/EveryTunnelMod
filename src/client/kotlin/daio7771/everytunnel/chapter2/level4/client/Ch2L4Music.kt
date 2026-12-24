package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Speakers
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4SoundscapeHooks
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.util.Identifier

/**
 * Plays Level 4's music as the server asks (`platform.Ch2L4SoundscapeHooks`): one looping piece at a time, not positioned, in the Music volume category. A new piece
 * fades in over [IN_SECONDS] while the old one fades out over [OUT_SECONDS], so Pale Man 14's rage takes over from the calm without a gap.
 * While Rowan speaks through the studio's speakers it goes down to make room for him ([Ch2L4Speakers.duck]).
 */
object Ch2L4Music {

    private const val IN_SECONDS = 0.8f
    private const val OUT_SECONDS = 1.5f

    private var playing: Track? = null
    private var id = ""

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L4SoundscapeHooks.MUSIC_PACKET) { client, _, buf, _ ->
            val next = buf.readString()
            val volume = buf.readFloat()
            client.execute { play(client, next, volume) }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { stop(client) } }
    }

    private fun play(client: MinecraftClient, next: String, volume: Float) {
        if (next == id) return
        playing?.fadeOut()
        id = next
        playing = next.takeIf { it.isNotEmpty() }?.let { Track(Identifier(it), volume).also { track -> client.soundManager.play(track) } }
    }

    private fun stop(client: MinecraftClient) {
        playing?.let { client.soundManager.stop(it) }
        playing = null
        id = ""
    }

    private class Track(sound: Identifier, private val full: Float) :
        MovingSoundInstance(SoundEvent.of(sound), SoundCategory.MUSIC, SoundInstance.createRandom()) {

        private var fadingOut = false

        /** The fade's own volume, and the room it makes for Rowan: the sound's volume is both. */
        private var level = 0.0f
        private var duck = 1.0f

        init {
            repeat = true
            repeatDelay = 0
            volume = 0.0f
            relative = true
            attenuationType = SoundInstance.AttenuationType.NONE
        }

        fun fadeOut() {
            fadingOut = true
        }

        /** Starts silent (Minecraft skips sounds at volume 0 unless they ask to always play). */
        override fun shouldAlwaysPlay(): Boolean = true

        override fun tick() {
            level = if (fadingOut) {
                (level - full / (OUT_SECONDS * 20f)).coerceAtLeast(0f)
            } else {
                (level + full / (IN_SECONDS * 20f)).coerceAtMost(full)
            }
            duck = Ch2L4Speakers.duck(duck, Ch2L4RowanSpeakers.speaking)
            volume = level * duck
            if (fadingOut && level <= 0f) setDone()
        }
    }
}
