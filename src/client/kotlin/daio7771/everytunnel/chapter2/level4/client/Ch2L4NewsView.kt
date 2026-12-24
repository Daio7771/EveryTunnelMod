package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsStage
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.sound.PositionedSoundInstance

/**
 * The newspapers of the game's ending, drawn over the screen: `core.Ch2L4NewsStage` works out every quad of a frame (the table, the pages as
 * bent and lit sheets, their shadows, the dust in the light) and `Ch2L4LayerArt` hands them to the graphics card, in the game's language
 * (Spanish, or else English). The pictures are `tools/gui/chapter2/news_art.py`'s.
 */
object Ch2L4NewsView {

    private const val BLACK = 0xFF000000.toInt()

    private val art = Ch2L4LayerArt("news", repeats = setOf("paper"))

    /** All the scene needs, in the order in which it shows. */
    private fun needed(language: String): List<String> =
        listOf("table", "paper") + (1..Ch2L4NewsScript.PAGES).flatMap { listOf("page_$it", "text_${it}_$language") } + "tunnel"

    fun release() = art.release()

    fun draw(context: DrawContext, width: Int, height: Int, t: Double) {
        val client = MinecraftClient.getInstance()
        val language = if (client.languageManager.language.startsWith("es")) "es" else "en"
        art.preload(needed(language))
        context.fill(0, 0, width, height, BLACK)
        if (Ch2L4NewsScript.isBlack(t)) return
        art.paint(context, width, height, Ch2L4NewsStage.frame(t, width / height.toDouble(), client.window.framebufferHeight, language))
    }

    /** The paper put down, as each page lands. */
    fun sounds(client: MinecraftClient, frame: SceneFrame, tick: Int) {
        if (Ch2L4NewsScript.pageSound(tick)) client.soundManager.play(PositionedSoundInstance.master(Ch2Sounds.CH2L4_NEWS_PAGE, 1f, 1f))
    }
}
