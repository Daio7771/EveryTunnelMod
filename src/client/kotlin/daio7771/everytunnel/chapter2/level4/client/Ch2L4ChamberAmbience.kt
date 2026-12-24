package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4DataLoader
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.particle.ParticleTypes
import net.minecraft.registry.Registries
import net.minecraft.sound.SoundCategory
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.random.Random
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The conservation chamber's air: a low hum from the broken capsule that grows as the player comes near and cuts dead the moment they leave the
 * room, and a thin mist off the capsule's floor. Only where the capsule really stands (its base is looked at), so no other world ever hums.
 */
object Ch2L4ChamberAmbience {

    /** The chamber round the capsule's middle: this far either way (blocks), as the map's room. */
    private const val HALF_X = 10.0
    private const val HALF_Z = 8.0
    private const val HALF_Y = 5.0

    /** The hum is at its loudest within [NEAR] blocks of the capsule and at [QUIET] of that from [NEAR] + [FADE] out. */
    private const val NEAR = 3.0
    private const val FADE = 8.0
    private const val QUIET = 0.2f
    private const val LOUD = 0.9f

    private const val MIST_EVERY = 3

    private var hum: Hum? = null
    private var ticks = 0

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
    }

    private fun tick(client: MinecraftClient) {
        val distance = distance(client)
        if (distance == null) {
            hum?.stop()
            hum = null
            return
        }
        val volume = QUIET + (LOUD - QUIET) * (1.0 - (distance - NEAR) / FADE).coerceIn(0.0, 1.0).toFloat()
        val playing = hum?.takeIf { client.soundManager.isPlaying(it) } ?: Hum().also {
            hum?.stop()
            hum = it
            client.soundManager.play(it)
        }
        playing.target = volume
        if (!client.isPaused && ++ticks % MIST_EVERY == 0) mist(client)
    }

    /** How far the player is from the capsule (on the plane), or null when they are not in the chamber. */
    private fun distance(client: MinecraftClient): Double? {
        val player = client.player ?: return null
        val world = client.world ?: return null
        val anchors = Ch2L4DataLoader.data.anchors
        if (world.registryKey.value.toString() != anchors.dimension) return null
        val at = anchors.point(Ch2L4Props.CAPSULE)?.position ?: return null
        val dx = player.x - at.x
        val dz = player.z - at.z
        if (abs(dx) >= HALF_X || abs(dz) >= HALF_Z || abs(player.y - at.y) >= HALF_Y) return null
        val base = world.getBlockState(BlockPos.ofFloored(at.x, at.y - 1, at.z)).block
        if (Registries.BLOCK.getId(base) != Identifier(EveryTunnel.MOD_ID, "metal_panel")) return null
        return hypot(dx, dz)
    }

    private fun mist(client: MinecraftClient) {
        val at = Ch2L4DataLoader.data.anchors.point(Ch2L4Props.CAPSULE)?.position ?: return
        val random = client.world?.random ?: return
        client.world?.addParticle(
            ParticleTypes.CLOUD, at.x + random.nextDouble() * 8.0 - 5.0, at.y + 0.05 + random.nextDouble() * 0.2, at.z + random.nextDouble() * 6.0 - 3.0,
            -0.012, 0.001, random.nextDouble() * 0.008 - 0.004,
        )
    }

    /** The loop, played flat; its volume eases to [target] and [stop] cuts it at once. */
    private class Hum : MovingSoundInstance(Ch2Sounds.CH2L4_CHAMBER_HUM, SoundCategory.AMBIENT, Random.create()) {
        var target = QUIET

        init {
            repeat = true
            repeatDelay = 0
            volume = QUIET
            relative = true
            attenuationType = SoundInstance.AttenuationType.NONE
        }

        override fun tick() {
            volume += (target - volume) * 0.15f
        }

        fun stop() {
            setDone()
            MinecraftClient.getInstance().soundManager.stop(this)
        }
    }
}
