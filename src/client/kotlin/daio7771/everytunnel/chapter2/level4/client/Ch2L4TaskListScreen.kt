package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Meeting
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text

/**
 * The manager's task list on his terminal ([Ch2L4Meeting]): green letters on a dark glass in a frame, in the style of Chapter 2's other screens, with
 * [Ch2L4Tasks.LIST_COUNT] boxes (`every_tunnel.ch2.l4.tasklist.item_<n>`) the player ticks by clicking a row. A click sends the box to the server ([Ch2L4Meeting.LIST_TICK]), which keeps
 * it and answers with the boxes ticked ([Ch2L4Meeting.LIST_OPEN]); the screen only draws what the server says, so a tick is never shown that did not happen. With all four
 * ticked the server starts the meeting's scene and this screen closes. The game does not pause. Esc closes it.
 */
class Ch2L4TaskListScreen(private var bits: Int) : Screen(Text.translatable("every_tunnel.ch2.l4.tasklist.title")) {

    override fun shouldPause(): Boolean = false

    private fun left() = (width - minOf(WIDTH, width - 20)) / 2
    private fun top() = (height - minOf(HEIGHT, height - 20)) / 2
    private fun rowTop(n: Int) = top() + HEAD + (n - 1) * ROW

    fun update(newBits: Int) {
        bits = newBits
        if (ticked(bits) >= Ch2L4Tasks.LIST_COUNT) close()
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        context.fill(0, 0, width, height, DIM)
        val w = minOf(WIDTH, width - 20)
        val h = minOf(HEIGHT, height - 20)
        val x0 = left()
        val y0 = top()
        context.fill(x0 - 8, y0 - 8, x0 + w + 8, y0 + h + 8, FRAME)
        context.fill(x0, y0, x0 + w, y0 + h, GLASS)
        context.drawText(textRenderer, title, x0 + 12, y0 + 10, GREEN, false)
        context.fill(x0 + 12, y0 + 22, x0 + w - 12, y0 + 23, DIM_GREEN)
        for (n in 1..Ch2L4Tasks.LIST_COUNT) {
            val y = rowTop(n)
            val ticked = bits and (1 shl (n - 1)) != 0
            val hover = mouseX in x0 + 8..x0 + w - 8 && mouseY in y..y + ROW - 2
            if (hover && !ticked) context.fill(x0 + 8, y - 2, x0 + w - 8, y + ROW - 4, HOVER)
            // The box: an outline, with a cross when ticked.
            val bx = x0 + 14
            val by = y + 1
            context.fill(bx, by, bx + BOX, by + BOX, GREEN)
            context.fill(bx + 1, by + 1, bx + BOX - 1, by + BOX - 1, GLASS)
            if (ticked) context.drawText(textRenderer, "x", bx + 3, by + 2, GREEN, false)
            val text = Text.translatable("every_tunnel.ch2.l4.tasklist.item_$n")
            context.drawText(textRenderer, text, bx + BOX + 8, y + 2, if (ticked) DIM_GREEN else GREEN, false)
            if (ticked) context.fill(bx + BOX + 8, y + 6, bx + BOX + 8 + textRenderer.getWidth(text), y + 7, DIM_GREEN)
        }
        context.drawText(textRenderer, Text.translatable("every_tunnel.ch2.l4.tasklist.hint"), x0 + 12, y0 + h - 16, DIM_GREEN, false)
        var line = y0
        while (line < y0 + h) {
            context.fill(x0, line, x0 + w, line + 1, SCAN)
            line += 3
        }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val w = minOf(WIDTH, width - 20)
        val x0 = left()
        for (n in 1..Ch2L4Tasks.LIST_COUNT) {
            val y = rowTop(n)
            if (mouseX >= x0 + 8 && mouseX <= x0 + w - 8 && mouseY >= y && mouseY <= y + ROW - 2) {
                if (bits and (1 shl (n - 1)) == 0) {
                    val buf = PacketByteBufs.create()
                    buf.writeInt(n)
                    ClientPlayNetworking.send(Ch2L4Meeting.LIST_TICK, buf)
                }
                return true
            }
        }
        return super.mouseClicked(mouseX, mouseY, button)
    }

    companion object {
        private fun ticked(bits: Int): Int = Integer.bitCount(bits and Ch2L4Tasks.allBits(Ch2L4Tasks.LIST_COUNT))

        private const val WIDTH = 300
        private const val HEIGHT = 150
        private const val HEAD = 32
        private const val ROW = 22
        private const val BOX = 12
        private const val DIM = 0xB0000000.toInt()
        private const val FRAME = 0xFF4A4C48.toInt()
        private const val GLASS = 0xFF050C07.toInt()
        private const val GREEN = 0xFF5CE07A.toInt()
        private const val DIM_GREEN = 0xFF2F8C45.toInt()
        private const val HOVER = 0x302F8C45
        private const val SCAN = 0x30000000

        fun register() {
            ClientPlayNetworking.registerGlobalReceiver(Ch2L4Meeting.LIST_OPEN) { client, _, buf, _ ->
                val bits = buf.readInt()
                client.execute {
                    val open = client.currentScreen as? Ch2L4TaskListScreen
                    if (open != null) open.update(bits) else if (ticked(bits) < Ch2L4Tasks.LIST_COUNT) client.setScreen(Ch2L4TaskListScreen(bits))
                }
            }
        }
    }
}
