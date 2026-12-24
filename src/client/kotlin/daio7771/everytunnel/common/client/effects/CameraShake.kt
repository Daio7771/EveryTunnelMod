package daio7771.everytunnel.common.client.effects

import daio7771.everytunnel.common.platform.CollapseHooks
import daio7771.everytunnel.common.systems.CollapseSchedule
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.util.math.RotationAxis
import kotlin.math.sin

/**
 * The camera shaking with Level 3's tunnel collapse ([CollapseHooks.SHAKE_PACKET_ID]): the view
 * jolts round all three axes, a mix of uneven wobbles up to [MAX_DEGREES], as strong as
 * [CollapseSchedule.shake] says at that moment. Only the picture moves; where the player looks
 * does not. Applied by `GameRendererMixin` after the hurt tilt.
 *
 * The packet's payload is optional: with none it is the collapse's six seconds; a level may send its own, a strength ([Float], 1 is the
 * collapse's peak) and a length in ticks ([Int]), for a shorter tremor that dies away (a gate slamming, a pipe bursting).
 */
object CameraShake {

    private const val MAX_DEGREES = 1.6f
    /** World time (ticks) the shake started, or null. */
    private var startedAt: Long? = null

    /** Strength and length (ticks) of a shake with its own payload; length 0: the collapse's own curve. */
    private var scale = 1f
    private var length = 0

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(CollapseHooks.SHAKE_PACKET_ID) { client, _, buf, _ ->
            val own = buf.readableBytes() > 0
            val strength = if (own) buf.readFloat() else 1f
            val ticks = if (own) buf.readVarInt() else 0
            client.execute {
                startedAt = client.world?.time
                scale = strength
                length = ticks
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            startedAt = null
            ambient = 0f
        }
    }

    /**
     * A tremor that stays for as long as a level keeps it set (0 for none), apart from the shakes the server starts: a chase's wall closing in sets it from its distance.
     * The view shakes with the stronger of the two. Client thread only.
     */
    @JvmStatic
    var ambient = 0f

    @JvmStatic
    fun apply(matrices: MatrixStack, tickDelta: Float) {
        val world = MinecraftClient.getInstance().world ?: return
        val start = startedAt
        // With a shake started, its own clock; with none, the world's (wrapped so a float keeps its fractions).
        val t = if (start != null) (world.time - start) + tickDelta else (world.time % 100000L) + tickDelta
        var strength = ambient
        if (start != null) {
            val own = if (length > 0) scale * (1f - t / length).coerceAtLeast(0f).let { it * it } else CollapseSchedule.shake(t)
            if (own <= 0f && t >= (if (length > 0) length else CollapseSchedule.LENGTH).toFloat()) startedAt = null
            strength = maxOf(strength, own)
        }
        if (strength <= 0f) return
        val a = MAX_DEGREES * strength
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(a * (0.6f * sin(t * 1.9f) + 0.4f * sin(t * 4.3f + 1f))))
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(a * (0.5f * sin(t * 2.3f + 2f) + 0.5f * sin(t * 5.1f))))
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(a * 0.6f * sin(t * 3.7f + 0.5f)))
    }
}
