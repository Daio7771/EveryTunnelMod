package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsStage
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext

/**
 * Masterface's broadcast, the ending's part 3, drawn over the screen: `core.Ch2L4OriginsStage` works out a frame (the poster's layers as a
 * television of 1993 shows them, the dust, the title) and `Ch2L4LayerArt` draws it. The pictures are `tools/gui/chapter2/origins_art.py`'s;
 * the title card is in the game's language (Spanish, or else English), the station's captions always in English.
 */
object Ch2L4OriginsView {

    private const val BLACK = 0xFF000000.toInt()

    /** The pictures with one version for each language. */
    private val SPOKEN = listOf("title")

    private val art = Ch2L4LayerArt("origins", repeats = setOf("noise", "scan"))

    fun release() = art.release()

    fun draw(context: DrawContext, width: Int, height: Int, t: Double) {
        val language = if (MinecraftClient.getInstance().languageManager.language.startsWith("es")) "es" else "en"
        art.preload(listOf("room", "body", "head", "table", "noise", "scan", "live", "date") + SPOKEN.map { "${it}_$language" })
        context.fill(0, 0, width, height, BLACK)
        val layers = Ch2L4OriginsStage.frame(t, width / height.toDouble())
        art.paint(context, width, height, layers.map { layer -> layer.texture?.takeIf { it in SPOKEN }?.let { layer.renamed("${it}_$language") } ?: layer })
    }
}
