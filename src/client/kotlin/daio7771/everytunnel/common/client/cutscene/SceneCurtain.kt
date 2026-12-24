package daio7771.everytunnel.common.client.cutscene

import daio7771.everytunnel.common.client.effects.ScreenFade
import daio7771.everytunnel.common.client.effects.WorldHush
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW

/**
 * The black between a scene and the one that follows it ([CutsceneView.Kind.leadsOn]): once the first has ended and before the server has begun
 * the next, the screen stays black and the world silent, so that neither the player's view nor its HUD shows through. If the next one never
 * comes, the view is given back by itself after [PATIENCE_TICKS].
 */
object SceneCurtain {

    private const val PATIENCE_TICKS = 100
    private const val FADE_SECONDS = 0.6f

    private var curtain: Screen? = null
    private var waited = 0

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { lower(client) } }
    }

    fun raise(client: MinecraftClient) {
        val screen = Black()
        curtain = screen
        waited = 0
        client.setScreen(screen)
        WorldHush.set(client, true)
    }

    /** The next scene takes the screen: the curtain is forgotten. */
    fun taken() {
        curtain = null
    }

    private fun tick(client: MinecraftClient) {
        val up = curtain ?: return
        if (client.currentScreen !== up || ++waited >= PATIENCE_TICKS) lower(client)
    }

    private fun lower(client: MinecraftClient) {
        val up = curtain ?: return
        curtain = null
        WorldHush.set(client, false)
        if (client.currentScreen !== up) return
        client.setScreen(null)
        ScreenFade.fadeTo(1f, 0f)
        ScreenFade.fadeTo(0f, FADE_SECONDS)
    }

    /** Black over everything, the HUD too; no key does anything on it. */
    private class Black : Screen(Text.empty()) {
        override fun init() {
            val window = client?.window ?: return
            GLFW.glfwSetInputMode(window.handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN)
        }

        override fun shouldPause(): Boolean = false

        override fun shouldCloseOnEsc(): Boolean = false

        override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean = true

        override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
            context.fill(0, 0, width, height, 0xFF000000.toInt())
        }

        override fun renderBackground(context: DrawContext) = Unit
    }
}
