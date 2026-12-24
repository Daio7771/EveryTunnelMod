package daio7771.everytunnel.chapter2.level4.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.TextureUtil
import com.mojang.blaze3d.systems.RenderSystem
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsStage
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.render.BufferRenderer
import net.minecraft.client.render.GameRenderer
import net.minecraft.client.render.Tessellator
import net.minecraft.client.render.VertexFormat
import net.minecraft.client.render.VertexFormats
import net.minecraft.client.texture.AbstractTexture
import net.minecraft.client.texture.NativeImage
import net.minecraft.resource.ResourceManager
import net.minecraft.util.Identifier
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL30

/**
 * The pictures of one of the ending's scenes drawn over the screen, and the drawing of its layers (`Ch2L4NewsStage.Layer`). The pictures of
 * `textures/gui/<folder>/` are loaded for the scene alone, each with its mipmaps, which keep it from shimmering when it is small and blur it when
 * it is out of focus; [release] lets them go. Those named in [repeats] tile.
 */
class Ch2L4LayerArt(private val folder: String, private val repeats: Set<String>) {

    /** A picture with its smaller, softer copies. */
    private class Picture(private val file: Identifier, private val repeats: Boolean) : AbstractTexture() {
        override fun load(manager: ResourceManager) {
            manager.getResourceOrThrow(file).inputStream.use { NativeImage.read(it) }.use { image ->
                TextureUtil.prepareImage(getGlId(), LEVELS, image.width, image.height)
                image.upload(0, 0, 0, 0, 0, image.width, image.height, true, !repeats, true, false)
                bindTexture()
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D)
                setFilter(true, true)
            }
        }
    }

    private val loaded = HashMap<String, Identifier>()

    /** [name]'s texture, loaded if it is not yet. */
    private fun texture(name: String): Identifier = loaded.getOrPut(name) {
        val id = Identifier(EveryTunnel.MOD_ID, "ch2l4_$folder/$name")
        val file = Identifier(EveryTunnel.MOD_ID, "textures/gui/$folder/$name.png")
        MinecraftClient.getInstance().textureManager.registerTexture(id, Picture(file, repeats = name in repeats))
        id
    }

    /** Loads the first of [needed] that is not loaded yet: one a frame, so that the scene does not hitch as it opens. */
    fun preload(needed: List<String>) {
        needed.firstOrNull { it !in loaded }?.let(::texture)
    }

    fun release() {
        val textures = MinecraftClient.getInstance().textureManager
        loaded.values.forEach(textures::destroyTexture)
        loaded.clear()
    }

    /** [layers], in order, over a screen of [width] x [height]. */
    fun paint(context: DrawContext, width: Int, height: Int, layers: List<Ch2L4NewsStage.Layer>) {
        val client = MinecraftClient.getInstance()
        context.draw()
        val matrix = context.matrices.peek().positionMatrix
        val middleX = width / 2f
        val middleY = height / 2f
        RenderSystem.enableBlend()
        RenderSystem.disableDepthTest()
        RenderSystem.disableCull()
        for (layer in layers) {
            when (layer.blend) {
                Ch2L4NewsStage.Blend.ALPHA -> RenderSystem.defaultBlendFunc()
                Ch2L4NewsStage.Blend.MULTIPLY -> RenderSystem.blendFunc(GlStateManager.SrcFactor.DST_COLOR, GlStateManager.DstFactor.ZERO)
                Ch2L4NewsStage.Blend.ADD -> RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE)
            }
            val picture = layer.texture
            val textured = picture != null
            if (picture != null) {
                val id = texture(picture)
                RenderSystem.setShader(GameRenderer::getPositionTexColorProgram)
                RenderSystem.setShaderTexture(0, id)
                client.textureManager.getTexture(id).bindTexture()
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MIN_LOD, layer.softness)
            } else {
                RenderSystem.setShader(GameRenderer::getPositionColorProgram)
            }
            RenderSystem.setShaderColor(layer.exposure, layer.exposure, layer.exposure, 1f)
            val buffer = Tessellator.getInstance().buffer
            buffer.begin(VertexFormat.DrawMode.QUADS, if (textured) VertexFormats.POSITION_TEXTURE_COLOR else VertexFormats.POSITION_COLOR)
            val v = layer.vertices
            for (i in v.indices step Ch2L4NewsStage.STRIDE) {
                buffer.vertex(matrix, middleX + v[i] * height, middleY + v[i + 1] * height, 0f)
                if (textured) buffer.texture(v[i + 2], v[i + 3])
                buffer.color(v[i + 4], v[i + 5], v[i + 6], v[i + 7]).next()
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end())
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableBlend()
        RenderSystem.enableCull()
        RenderSystem.enableDepthTest()
    }

    private companion object {
        const val LEVELS = 5
    }
}
