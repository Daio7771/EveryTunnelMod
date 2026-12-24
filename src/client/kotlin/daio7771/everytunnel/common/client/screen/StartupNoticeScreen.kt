package daio7771.everytunnel.common.client.screen

import daio7771.everytunnel.common.core.menu.StartupNotice
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text
import net.minecraft.util.Util
import org.lwjgl.glfw.GLFW

/**
 * The notice before the main menu, once per launch of the game ([MainMenuScreen.replace] puts it there): WARNING, the
 * flashing lights and jumpscares, and that the game is still in development. Plain text on black, no sound (the menu's
 * music waits for it, `MenuMusic`) and no flicker. Any key or click closes it once its "press any key" line is there
 * ([StartupNotice]); the keys that only switch windows (Alt, the system key) do not.
 *
 * Its clock starts when Minecraft's loading overlay has gone, not before: behind it nobody could read a word.
 */
class StartupNoticeScreen : Screen(Text.translatable(TITLE)) {

    private var shownAt: Long? = null
    private var closedAt: Long? = null

    private fun secondsSince(time: Long): Double = (Util.getMeasuringTimeMs() - time) / 1000.0

    private fun age(): Double = shownAt?.let(::secondsSince) ?: 0.0

    private fun closingFor(): Double? = closedAt?.let(::secondsSince)

    override fun shouldPause(): Boolean = false

    override fun shouldCloseOnEsc(): Boolean = false

    override fun getNarratedTitle(): Text =
        Text.empty().append(title).apply { PARAGRAPHS.forEach { append(" ").append(Text.translatable(it)) } }

    override fun tick() {
        if (!StartupNotice.done(closingFor())) return
        acknowledged = true
        client?.setScreen(MainMenuScreen())
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0, 0, width, height, BLACK)
        if (client?.overlay != null) return
        if (shownAt == null) shownAt = Util.getMeasuringTimeMs()
        val age = age()
        val closing = closingFor()
        val textAlpha = StartupNotice.textAlpha(age, closing)
        val wrapWidth = minOf(MAX_TEXT_WIDTH, width - 2 * MARGIN)
        val paragraphs = PARAGRAPHS.map { textRenderer.wrapLines(Text.translatable(it), wrapWidth) }
        val textHeight = TITLE_GAP + paragraphs.sumOf { it.size } * LINE_HEIGHT + (paragraphs.size - 1) * PARAGRAPH_GAP
        var y = maxOf(MARGIN, (height - textHeight) / 2)
        if (visible(textAlpha)) context.drawCenteredTextWithShadow(textRenderer, title, width / 2, y, argb(TITLE_COLOR, textAlpha))
        y += TITLE_GAP
        for (paragraph in paragraphs) {
            for (line in paragraph) {
                if (visible(textAlpha)) context.drawCenteredTextWithShadow(textRenderer, line, width / 2, y, argb(TEXT_COLOR, textAlpha))
                y += LINE_HEIGHT
            }
            y += PARAGRAPH_GAP
        }
        val promptAlpha = StartupNotice.promptAlpha(age, closing)
        if (visible(promptAlpha)) {
            val promptY = maxOf(y, height - PROMPT_FROM_BOTTOM)
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable(PROMPT), width / 2, promptY, argb(PROMPT_COLOR, promptAlpha))
        }
    }

    private fun dismiss() {
        if (closedAt == null && shownAt != null && StartupNotice.canClose(age())) closedAt = Util.getMeasuringTimeMs()
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        if (keyCode !in WINDOW_KEYS) dismiss()
        return true
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        dismiss()
        return true
    }

    /** Minecraft draws a text with next to no alpha as opaque: below this it is not drawn at all. */
    private fun visible(alpha: Float): Boolean = alpha * 255f >= MIN_ALPHA

    private fun argb(rgb: Int, alpha: Float): Int = ((alpha * 255f).toInt().coerceIn(MIN_ALPHA, 255) shl 24) or rgb

    companion object {
        /** Whether the player has closed the notice: it is shown until then, and never again while the game runs. */
        var acknowledged = false
            private set

        private const val TITLE = "menu.every_tunnel.notice.title"
        private const val PROMPT = "menu.every_tunnel.notice.prompt"
        private val PARAGRAPHS = listOf("menu.every_tunnel.notice.flashing", "menu.every_tunnel.notice.development")
        private val WINDOW_KEYS = setOf(
            GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT, GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER,
        )

        private const val MAX_TEXT_WIDTH = 320
        private const val MARGIN = 16
        private const val LINE_HEIGHT = 12
        private const val TITLE_GAP = 24
        private const val PARAGRAPH_GAP = 10
        private const val PROMPT_FROM_BOTTOM = 36
        private const val MIN_ALPHA = 4
        private const val BLACK = 0xFF000000.toInt()
        private const val TITLE_COLOR = 0xE8E8E4
        private const val TEXT_COLOR = 0xD6D6D0
        private const val PROMPT_COLOR = 0x6E737A
    }
}
