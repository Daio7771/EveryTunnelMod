package daio7771.everytunnel.chapter2.level3.client

import daio7771.everytunnel.chapter2.level3.core.ArchiveChase
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Chase
import daio7771.everytunnel.common.client.ClientResources
import daio7771.everytunnel.common.client.effects.CameraShake
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.util.Util

/**
 * What the player feels in the chase of Level 3's last corridor (F8c-2): the server says every other tick how far ahead of the wall the player is and whether a jump is
 * coming ([Ch2L3Chase.PACKET]); from that, here:
 *  - the camera's tremor ([CameraShake.ambient]), none with a long lead and strong when the wall is close ([ArchiveChase.shake]);
 *  - the heartbeat (the chase's own, `event.ch2l3.chase_heartbeat`), quicker and louder as the wall closes in ([ArchiveChase.heartbeatBpm]);
 *  - the breathing (the chase's own, `event.ch2l3.chase_breath`), heard while the player is winded (under half their stamina, [ArchiveChase.winded]) and not yet exhausted, as the exhausted breathing
 *    is the base game's own;
 *  - the SPACE prompt: the jump key, pressed and released, low in the middle of the screen while a jump is coming and the player is on the ground.
 * The packet's silence is the end: without one for [STALE_TICKS] ticks (or after a packet saying it is over) all of it stops. The sounds are in the player's head, not
 * positioned. Client thread only.
 */
object Ch2L3ChaseFeel {

    /** Ticks without a packet after which the chase is taken as over (the server sends every other tick). */
    private const val STALE_TICKS = 10L

    private var active = false
    private var lead = 99.0
    private var jump = false
    private var lastTick = 0L

    /** Ticks until the next beat, counting down. */
    private var untilBeat = 0.0
    private var breathing: SoundInstance? = null

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L3Chase.PACKET) { client, _, buf, _ ->
            val on = buf.readBoolean()
            val ahead = buf.readFloat().toDouble()
            val prompt = buf.readBoolean()
            client.execute {
                active = on
                lead = ahead
                jump = on && prompt
                lastTick = client.world?.time ?: 0L
                if (!on) stop()
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> stop() }
        HudRenderCallback.EVENT.register { context, _ -> renderPrompt(context) }
    }

    private fun stop() {
        active = false
        jump = false
        untilBeat = 0.0
        breathing = null
        CameraShake.ambient = 0f
    }

    private fun tick(client: MinecraftClient) {
        val world = client.world
        val player = client.player
        if (world == null || player == null || client.isPaused) return
        if (active && world.time - lastTick > STALE_TICKS) stop()
        if (!active) return
        CameraShake.ambient = ArchiveChase.shake(lead).toFloat()
        beat(client)
        breathe(client)
    }

    /** One beat at a time, at the pace the lead asks for. */
    private fun beat(client: MinecraftClient) {
        untilBeat -= 1.0
        if (untilBeat > 0.0) return
        untilBeat = 20.0 * 60.0 / ArchiveChase.heartbeatBpm(lead)
        client.soundManager.play(
            PositionedSoundInstance(
                Ch2Sounds.CH2L3_CHASE_HEARTBEAT.id, SoundCategory.PLAYERS, ArchiveChase.heartbeatVolume(lead).toFloat(), 1.0f, SoundInstance.createRandom(),
                false, 0, SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true,
            ),
        )
    }

    /** The breathing, one at a time, while the player is winded and not exhausted (the exhausted one plays itself); a tired player breathes a little higher. */
    private fun breathe(client: MinecraftClient) {
        val res = ClientResources.current
        if (!res.active || res.exhausted || !ArchiveChase.winded(res.stamina, res.staminaMax)) return
        val current = breathing
        if (current != null && client.soundManager.isPlaying(current)) return
        val tired = 1f - (res.stamina / res.staminaMax).coerceIn(0f, 1f)
        val sound = PositionedSoundInstance(
            Ch2Sounds.CH2L3_CHASE_BREATH.id, SoundCategory.PLAYERS, 0.5f + 0.3f * tired, 1.0f + 0.15f * tired, SoundInstance.createRandom(),
            false, 0, SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true,
        )
        client.soundManager.play(sound)
        breathing = sound
    }

    /** The jump key as a little keycap, low in the middle, pressed for 250 ms and let go for 250 ms while the prompt is due. */
    private fun renderPrompt(context: DrawContext) {
        val client = MinecraftClient.getInstance()
        val player = client.player ?: return
        if (!active || !jump || !player.isOnGround || client.options.hudHidden) return
        val font = client.textRenderer
        val label = client.options.jumpKey.boundKeyLocalizedText.string.uppercase()
        val width = font.getWidth(label) + 20
        val height = 20
        val pressed = (Util.getMeasuringTimeMs() / 250L) % 2L == 0L
        val x = (context.scaledWindowWidth - width) / 2
        val y = context.scaledWindowHeight - 72 - (if (pressed) 0 else 3)
        // The keycap's side (its thickness) shows only while the key is up.
        if (!pressed) context.fill(x, y + height, x + width, y + height + 3, 0xFF4A4A4A.toInt())
        context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF000000.toInt())
        context.fill(x, y, x + width, y + height, if (pressed) 0xFFB8B8B8.toInt() else 0xFFE8E8E8.toInt())
        context.drawText(font, label, x + 10, y + (height - font.fontHeight) / 2 + 1, 0xFF1A1A1A.toInt(), false)
    }
}
