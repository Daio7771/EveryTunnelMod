package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsChalk as Chalk
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsScript as Script
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.text.OrderedText
import net.minecraft.text.Text
import net.minecraft.util.Util

/**
 * The thank-you window of Chapter 2, over the main menu once the credits have ended or been skipped ([Ch2L4CreditsScreen]): a black panel edged in chalk
 * white, the scientist drawing himself (one of the credits' own drawings, [Ch2L4CreditsPen]), the thanks and a button. Chapter 1's own window is another.
 */
class Ch2L4ThanksScreen(private val parent: Screen?, private val art: Chalk.Data) : Screen(Text.translatable("screen.every_tunnel.ch2.thanks.title")) {

    private val openedAt = Util.getMeasuringTimeMs()

    private var lines: List<OrderedText> = emptyList()
    private var left = 0
    private var top = 0
    private var panelWidth = 0
    private var panelHeight = 0
    private var artSize = 0

    override fun init() {
        panelWidth = minOf(PANEL_WIDTH, width - 2 * EDGE).coerceAtLeast(120)
        lines = Text.translatable("screen.every_tunnel.ch2.thanks.text").string.split("\n")
            .flatMap { textRenderer.wrapLines(Text.literal(it), panelWidth - 2 * PAD) }
        val words = TITLE_HEIGHT + lines.size * LINE + BUTTON_GAP + BUTTON_HEIGHT + 2 * PAD
        // The picture as big as the window leaves room for, in whole steps; in a very small one it is left out.
        artSize = (2 downTo 1).map { it * ART }.firstOrNull { words + it + ART_GAP <= height - 2 * EDGE } ?: 0
        panelHeight = words + if (artSize == 0) 0 else artSize + ART_GAP
        left = (width - panelWidth) / 2
        top = ((height - panelHeight) / 2).coerceAtLeast(EDGE / 2)
        addDrawableChild(
            ButtonWidget.builder(Text.translatable("screen.every_tunnel.ch2.thanks.close")) { close() }
                .dimensions((width - BUTTON_WIDTH) / 2, top + panelHeight - PAD - BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build(),
        )
    }

    override fun close() {
        client?.setScreen(parent)
    }

    /** The menu drawn behind is laid out again with the window. */
    override fun resize(client: MinecraftClient, width: Int, height: Int) {
        parent?.resize(client, width, height)
        super.resize(client, width, height)
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        parent?.render(context, -1, -1, delta)
        context.matrices.push()
        context.matrices.translate(0f, 0f, 400f)
        context.fill(0, 0, width, height, DIM)
        context.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, EDGE_LINE)
        context.fill(left, top, left + panelWidth, top + panelHeight, PANEL)

        var y = top + PAD
        if (artSize > 0) {
            picture(context, y)
            y += artSize + ART_GAP
        }
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, y, EDGE_LINE)
        y += TITLE_HEIGHT
        for (line in lines) {
            context.drawCenteredTextWithShadow(textRenderer, line, width / 2, y, INK)
            y += LINE
        }
        super.render(context, mouseX, mouseY, delta)
        context.matrices.pop()
    }

    /** The scientist drawing himself, [artSize] tall with its top at [y]. */
    private fun picture(context: DrawContext, y: Int) {
        val t = (Util.getMeasuringTimeMs() - openedAt) / 1000.0
        val wide = artSize.toDouble() * art.width / art.height
        val box = Chalk.Box(width / 2.0 - wide / 2, y.toDouble(), wide, artSize.toDouble())
        // The camera stays still: only the chalk moves.
        Ch2L4CreditsPen.drawing(context, art, art.drawing("thanks"), box, Script.THANKS_REVEAL, t, Double.MAX_VALUE, (t * 6).toInt() % 3, 1.0)
    }

    private companion object {
        const val ART = 64
        const val PANEL_WIDTH = 280
        const val EDGE = 10
        const val PAD = 14
        const val LINE = 12
        const val TITLE_HEIGHT = 20
        const val ART_GAP = 10
        const val BUTTON_GAP = 10
        const val BUTTON_WIDTH = 100
        const val BUTTON_HEIGHT = 20
        const val INK = 0xE9EAE2
        const val EDGE_LINE = 0xFFE9EAE2.toInt()
        const val PANEL = 0xFF000000.toInt()
        const val DIM = 0xB0000000.toInt()
    }
}
