package daio7771.everytunnel.chapter2.level1.client

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.text.Text
import net.minecraft.util.Util

/**
 * An objective panel in the top right corner: [titleKey] ("OBJECTIVE") in grey and under it the objective, small, on a faint strip. [current] gives the
 * objective to show now (its lang key, which names it, and its text as written, with the count), or null for none (outside the level, in a cinematic, a state with
 * no objective). When the key changes the panel fades in over [FADE_MS] and stays; a change of the text alone (a count) does not fade it again. No sound.
 * Level 1's ([ObjectivePanel]) and Level 4's use it.
 */
class ObjectiveHud(private val titleKey: String, private val current: () -> Shown?) {

    /** What to show: [key] names the objective (a new key fades the panel in), [text] is what is written. */
    class Shown(val key: String, val text: Text)

    private var shownKey: String? = null
    private var shownAtMs = 0L

    fun register() {
        HudRenderCallback.EVENT.register { context, _ -> render(context) }
    }

    private fun render(context: DrawContext) {
        val now = current()
        if (now?.key != shownKey) {
            shownKey = now?.key
            shownAtMs = Util.getMeasuringTimeMs()
        }
        if (now == null) return
        val fade = ((Util.getMeasuringTimeMs() - shownAtMs).toFloat() / FADE_MS).coerceIn(0f, 1f)
        val alpha = (fade * 255).toInt()
        if (alpha < 8) return // below this the game draws text opaque

        val font = MinecraftClient.getInstance().textRenderer
        val screenWidth = context.scaledWindowWidth
        val lines = font.wrapLines(now.text, (screenWidth * WIDTH).toInt().coerceAtLeast(MIN_WIDTH))
        val title = Text.translatable(titleKey)
        val step = font.fontHeight + 2
        val inner = maxOf(font.getWidth(title), lines.maxOf { font.getWidth(it) })
        val width = inner + 2 * PADDING
        val height = step * (lines.size + 1) + 2 * PADDING - 2
        val left = screenWidth - MARGIN - width
        val top = MARGIN
        context.fill(left, top, left + width, top + height, ((STRIP_ALPHA * alpha).toInt() shl 24))
        var y = top + PADDING
        context.drawText(font, title, left + PADDING, y, (alpha shl 24) or TITLE_GREY, true)
        y += step
        for (line in lines) {
            context.drawText(font, line, left + PADDING, y, (alpha shl 24) or WHITE, true)
            y += step
        }
    }

    private companion object {
        const val FADE_MS = 700L
        const val MARGIN = 8
        const val PADDING = 4

        /** The panel is this much of the screen's width at most; a longer objective wraps. */
        const val WIDTH = 0.26
        const val MIN_WIDTH = 120
        const val TITLE_GREY = 0x9A9A9A
        const val WHITE = 0xFFFFFF
        const val STRIP_ALPHA = 0.45
    }
}
