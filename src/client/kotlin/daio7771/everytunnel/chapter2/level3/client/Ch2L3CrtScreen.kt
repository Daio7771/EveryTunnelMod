package daio7771.everytunnel.chapter2.level3.client

import daio7771.everytunnel.chapter2.level3.core.Ch2L3Crt
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Crts
import daio7771.everytunnel.common.platform.ModSounds
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.text.Text
import net.minecraft.util.Util

/**
 * A CRT screen's hint (Level 3, F4, [Ch2L3Crts]): green letters on a dark glass in a frame, with scanlines, typed out a character at a time with soft
 * key clicks, a cursor blinking at the end. The text is the translation of the screen's id (`every_tunnel.ch2.l3.crt.<id>`, lines split by `\n`); a screen
 * that saved the game shows `every_tunnel.ch2.l3.crt.saved` under it. A click or a key shows the rest at once; Esc, or a click once it is all there, closes
 * it. The game does not pause (the level is real-time: a hunter does not wait for a hint).
 */
class Ch2L3CrtScreen(private val lines: List<String>, private val savedLine: String?) : Screen(Text.translatable("every_tunnel.ch2.l3.crt.title")) {

    private val openedMs = Util.getMeasuringTimeMs()
    private var shownAll = false
    private var clicked = 0
    private val total = lines.sumOf { it.length + 1 }

    override fun shouldPause(): Boolean = false

    private fun typed(): Int = if (shownAll) total else ((Util.getMeasuringTimeMs() - openedMs) * CHARS_PER_SECOND / 1000).toInt().coerceAtMost(total)

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0, 0, width, height, DIM)
        val w = minOf(WIDTH, width - 20)
        val h = minOf(HEIGHT, height - 20)
        val x0 = (width - w) / 2
        val y0 = (height - h) / 2
        context.fill(x0 - 8, y0 - 8, x0 + w + 8, y0 + h + 8, FRAME)
        context.fill(x0, y0, x0 + w, y0 + h, GLASS)
        var left = typed()
        if (left >= total) shownAll = true
        val keys = left / CHARS_PER_CLICK
        while (clicked < keys && !shownAll) {
            clicked++
            client?.soundManager?.play(PositionedSoundInstance.master(ModSounds.TERMINAL_KEY, 1f, 0.25f))
        }
        var y = y0 + 12
        var lastX = x0 + 12
        for (line in lines) {
            if (left <= 0) break
            val shown = line.take(left)
            for (part in textRenderer.wrapLines(Text.literal(shown), w - 24)) {
                context.drawText(textRenderer, part, x0 + 12, y, GREEN, false)
                lastX = x0 + 12 + textRenderer.getWidth(part)
                y += 12
            }
            if (shown.isEmpty()) y += 12
            left -= line.length + 1
        }
        if ((Util.getMeasuringTimeMs() / 500) % 2 == 0L) context.fill(lastX + 1, y - 12, lastX + 6, y - 3, GREEN)
        // What the screen did, when it is all shown: the game saved.
        if (shownAll && savedLine != null) context.drawText(textRenderer, savedLine, x0 + 12, y0 + h - 16, DIM_GREEN, false)
        // Scanlines over the glass.
        var line = y0
        while (line < y0 + h) {
            context.fill(x0, line, x0 + w, line + 1, SCAN)
            line += 3
        }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (shownAll) close() else shownAll = true
        return true
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        if (super.keyPressed(keyCode, scanCode, modifiers)) return true
        shownAll = true
        return true
    }

    companion object {
        private const val CHARS_PER_SECOND = 40L
        private const val CHARS_PER_CLICK = 3
        private const val WIDTH = 340
        private const val HEIGHT = 200
        private const val DIM = 0xB0000000.toInt()
        private const val FRAME = 0xFF4A4C48.toInt()
        private const val GLASS = 0xFF050C07.toInt()
        private const val GREEN = 0xFF5CE07A.toInt()
        private const val DIM_GREEN = 0xFF2F8C45.toInt()
        private const val SCAN = 0x30000000

        fun register() {
            ClientPlayNetworking.registerGlobalReceiver(Ch2L3Crts.PACKET_ID) { client, _, buf, _ ->
                val id = buf.readString()
                val saved = buf.readBoolean()
                client.execute {
                    val text = Text.translatable(Ch2L3Crt.textKey(id)).string.split("\n")
                    val savedLine = if (saved) Text.translatable("every_tunnel.ch2.l3.crt.saved").string else null
                    MinecraftClient.getInstance().setScreen(Ch2L3CrtScreen(text, savedLine))
                }
            }
        }
    }
}
