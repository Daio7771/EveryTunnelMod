package daio7771.everytunnel.chapter2.client

import daio7771.everytunnel.chapter2.core.Ch2HackMenu
import daio7771.everytunnel.common.platform.DevWorlds
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW

/**
 * The test menu (Chapter 2 only, test jars only): a screen of buttons ([Ch2HackMenu]) to go to a level, skip ahead in one, or fill your pockets, opened
 * with its key (default F8, Options -> Controls -> Every Tunnel; the key does not exist in a release jar: [DevWorlds.commands]).
 *
 * A button sends the debug commands it stands for as the player's own, so a world without cheats gives the usual "unknown command" (Open to LAN with
 * cheats on, as for typing them). The menu closes after the buttons that take you somewhere ([Ch2HackMenu.Section.closesScreen]) and stays open
 * after the ones that give things. The game does not pause.
 */
class Ch2HackMenuScreen : Screen(Text.translatable("every_tunnel.ch2.hack.title")) {

    private var columnWidth = 0
    private var firstColumn = 0

    private fun columnX(index: Int): Int = firstColumn + index * (columnWidth + GAP)

    override fun init() {
        val sections = Ch2HackMenu.sections
        columnWidth = ((width - MARGIN * 2 - GAP * (sections.size - 1)) / sections.size).coerceIn(MIN_COLUMN, MAX_COLUMN)
        firstColumn = (width - (columnWidth * sections.size + GAP * (sections.size - 1))) / 2
        sections.forEachIndexed { i, section ->
            section.actions.forEachIndexed { j, action ->
                addDrawableChild(
                    ButtonWidget.builder(Text.translatable(Ch2HackMenu.actionKey(action))) { press(section, action) }
                        .dimensions(columnX(i), BUTTONS_TOP + j * (BUTTON_HEIGHT + 2), columnWidth, BUTTON_HEIGHT)
                        .build(),
                )
            }
        }
    }

    override fun shouldPause(): Boolean = false

    /** Sends the button's commands, in order, as the player's own. */
    private fun press(section: Ch2HackMenu.Section, action: Ch2HackMenu.Action) {
        val handler = client?.player?.networkHandler ?: return
        for (command in action.commands) handler.sendChatCommand(command)
        if (section.closesScreen) close()
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        renderBackground(context)
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, TITLE_Y, WHITE)
        Ch2HackMenu.sections.forEachIndexed { i, section ->
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable(Ch2HackMenu.sectionKey(section)), columnX(i) + columnWidth / 2, HEADER_Y, AMBER)
        }
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("every_tunnel.ch2.hack.note"), width / 2, height - NOTE_FROM_BOTTOM, GREY)
        super.render(context, mouseX, mouseY, delta)
    }

    /** The key that opened the menu closes it too. */
    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        if (openKey.matchesKey(keyCode, scanCode)) {
            close()
            return true
        }
        return super.keyPressed(keyCode, scanCode, modifiers)
    }

    companion object {
        private const val MARGIN = 20
        private const val GAP = 8
        private const val MIN_COLUMN = 80
        private const val MAX_COLUMN = 150
        private const val BUTTON_HEIGHT = 20
        private const val TITLE_Y = 12
        private const val HEADER_Y = 34
        private const val BUTTONS_TOP = 48
        private const val NOTE_FROM_BOTTOM = 14
        private const val WHITE = 0xFFFFFF
        private const val AMBER = 0xFFB84D
        private const val GREY = 0xA0A0A0

        private lateinit var openKey: KeyBinding

        /** Registers the key, in test jars only (and in a dev run); a release jar has neither the key nor the menu. */
        fun register() {
            if (!DevWorlds.commands) return
            openKey = KeyBindingHelper.registerKeyBinding(
                KeyBinding("key.every_tunnel.hack_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, "key.categories.every_tunnel"),
            )
            ClientTickEvents.END_CLIENT_TICK.register { client ->
                while (openKey.wasPressed()) {
                    if (client.player != null && client.currentScreen == null) client.setScreen(Ch2HackMenuScreen())
                }
            }
        }
    }
}
