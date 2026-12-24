package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.platform.DockDirectorEntity
import daio7771.everytunnel.chapter2.level4.platform.DockDirectorEntity.Engine
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory

/**
 * The director's chainsaw, heard where he is: two looping recordings (ticking over and full throttle) that follow him and cross-fade as
 * [DockDirectorEntity.engine] says, so the engine holds one unbroken note until it stops. While he raises the saw or cuts ([Engine.STRAIN]) the throttle
 * loop climbs to [STRAIN_PITCH].
 */
object Ch2L4SawSound {

    private const val STRAIN_PITCH = 1.15f
    private const val PITCH_STEP = 0.06f

    /** Volume gained and lost a tick: up in a quarter of a second, down in three tenths. */
    private const val IN_STEP = 0.2f
    private const val OUT_STEP = 0.17f

    /** Ticks a new loop is given to show up as playing before it may be started again. */
    private const val START_TICKS = 10

    private val directors = LinkedHashSet<DockDirectorEntity>()
    private val loops = HashMap<Pair<DockDirectorEntity, Boolean>, Loop>()

    fun register() {
        ClientEntityEvents.ENTITY_LOAD.register { entity, _ -> if (entity is DockDirectorEntity) directors.add(entity) }
        ClientEntityEvents.ENTITY_UNLOAD.register { entity, _ -> if (entity is DockDirectorEntity) directors.remove(entity) }
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { stop(client) } }
    }

    private fun tick(client: MinecraftClient) {
        if (client.isPaused) return
        loops.values.removeIf { loop ->
            loop.age++
            loop.isDone || (loop.age > START_TICKS && !client.soundManager.isPlaying(loop))
        }
        for (director in directors) {
            val engine = director.engine
            if (director.isRemoved || engine == Engine.OFF) continue
            val throttle = engine != Engine.IDLE
            loops.getOrPut(director to throttle) { Loop(director, throttle).also { client.soundManager.play(it) } }
        }
    }

    private fun stop(client: MinecraftClient) {
        loops.values.forEach { client.soundManager.stop(it) }
        loops.clear()
        directors.clear()
    }

    private class Loop(private val director: DockDirectorEntity, private val throttle: Boolean) : MovingSoundInstance(
        if (throttle) Ch2Sounds.CH2L4_SAW_REV else Ch2Sounds.CH2L4_SAW_IDLE,
        SoundCategory.HOSTILE,
        SoundInstance.createRandom(),
    ) {
        var age = 0

        init {
            repeat = true
            repeatDelay = 0
            volume = 0.0f
            follow()
        }

        /** Starts silent (Minecraft skips sounds at volume 0 unless they ask to always play). */
        override fun shouldAlwaysPlay(): Boolean = true

        override fun tick() {
            val engine = director.engine
            val wanted = !director.isRemoved && if (throttle) engine == Engine.REV || engine == Engine.STRAIN else engine == Engine.IDLE
            follow()
            volume = if (wanted) (volume + IN_STEP).coerceAtMost(1f) else (volume - OUT_STEP).coerceAtLeast(0f)
            if (throttle) {
                pitch = if (engine == Engine.STRAIN) (pitch + PITCH_STEP).coerceAtMost(STRAIN_PITCH) else (pitch - PITCH_STEP).coerceAtLeast(1f)
            }
            if (!wanted && volume <= 0f) setDone()
        }

        private fun follow() {
            x = director.x
            y = director.y + 1.0
            z = director.z
        }
    }
}
