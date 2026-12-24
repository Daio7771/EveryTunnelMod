package daio7771.everytunnel.chapter2.level3.client

import daio7771.everytunnel.chapter2.level3.core.ArchivePast
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Past
import daio7771.everytunnel.common.client.hud.SubtitleStrip
import daio7771.everytunnel.common.core.cutscene.VoiceLine
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.resource.language.I18n
import net.minecraft.util.Util

/**
 * The subtitles of the scientist's voice in the Past (F12A-3): the server says which line it started ([Ch2L3Past.PACKET]) and they are shown over the HUD, a cue at a time,
 * each from its time, as the prologue's are ([SubtitleStrip] with no name: he is nobody the game names). The cues are the lines' own
 * (`prologue.json`, `past.json`: [ArchivePast.loadLines]); the last one stays a moment after the voice ends. A packet with no line clears them.
 * They do not depend on the game's own subtitles setting. The prologue's two quiet lines are shown by this and not by a listener on their sound, because that
 * sound also plays in the prologue's own cinematic, which draws its own cues.
 */
object Ch2L3PastSubtitles {

    /** The last cue stays this long after the voice ends. */
    private const val HOLD_MS = 600L

    private val lines: Map<String, VoiceLine> by lazy { ArchivePast.loadLines().associateBy { it.id } }

    private var line: VoiceLine? = null
    private var startedMs = 0L

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L3Past.PACKET) { client, _, buf, _ ->
            val id = buf.readString()
            client.execute {
                line = lines[id]
                startedMs = Util.getMeasuringTimeMs()
            }
        }
        HudRenderCallback.EVENT.register { context, _ -> render(context) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> line = null }
    }

    private fun render(context: DrawContext) {
        val current = line ?: return
        val elapsed = Util.getMeasuringTimeMs() - startedMs
        if (elapsed > current.ms + HOLD_MS) {
            line = null
            return
        }
        val cue = current.cues.lastOrNull { it.atMs <= elapsed } ?: return
        SubtitleStrip.draw(context, null, I18n.translate(cue.key))
    }
}
