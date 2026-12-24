package daio7771.everytunnel.chapter2.level4.client

import com.mojang.blaze3d.systems.RenderSystem
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsChalk as Chalk
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsScript as Script
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.render.BufferBuilder
import net.minecraft.client.render.BufferRenderer
import net.minecraft.client.render.GameRenderer
import net.minecraft.client.render.Tessellator
import net.minecraft.client.render.VertexFormat
import net.minecraft.client.render.VertexFormats
import net.minecraft.util.Identifier
import org.joml.Matrix4f
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The chalk of Chapter 2's credits ([Chalk]) on a screen: a drawing as far as it has been traced and colored, soft-edged strokes over
 * hatched color, and the loose dust. Used by [Ch2L4CreditsScreen] and [Ch2L4ThanksScreen]; everything is drawn in the coordinates of
 * [context]'s matrices.
 */
object Ch2L4CreditsPen {

    private const val CHALK_R = 0.91f
    private const val CHALK_G = 0.92f
    private const val CHALK_B = 0.89f

    /** A stroke's full half width and the soft edge beyond it, in window pixels. */
    private const val CORE = 0.27f
    private const val EDGE = 0.24f
    private const val RED_CORE = 0.42f

    /** Strokes longer than this get a second, fainter one beside them, as a hand goes over a line. */
    private const val TWICE_OVER = 260f

    /** Shorter ones are thinner: they are details. */
    private const val DETAIL = 45f

    private const val GRID_X = 16
    private const val GRID_Y = 12

    private fun texture(name: String) = Identifier(EveryTunnel.MOD_ID, "textures/gui/ch2_credits/$name.png")

    /**
     * [drawing] in [box], [s] seconds into its part of [length], traced and colored as [reveal] says, all of it faded by [alpha]. [boil]
     * changes the hand's shake; [turn] is the camera's direction; [red] fades the red strokes on their own.
     */
    fun drawing(
        context: DrawContext, data: Chalk.Data, drawing: Chalk.Drawing, box: Chalk.Box, reveal: Script.Reveal,
        s: Double, length: Double, boil: Int, alpha: Double, turn: Int = 1, red: Double = 1.0,
    ) {
        if (alpha <= 0.004) return
        context.draw()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        val matrix = context.matrices.peek().positionMatrix
        val u = (s / length).coerceIn(0.0, 1.0)
        val color = reveal.color.at(s)
        val behind = Chalk.place(box, false, u, turn, data.width, data.height)
        val before = Chalk.place(box, true, u, turn, data.width, data.height)
        if (!drawing.back.isEmpty) {
            picture(matrix, texture("${drawing.name}_back"), data, behind, color, alpha)
            lines(matrix, drawing.back, behind, reveal.back.at(s), boil, alpha, false)
        }
        // What stands in front hides what is behind it, as it is drawn.
        val front = reveal.front.at(s)
        if (front > 0.0 && !drawing.back.isEmpty) {
            picture(matrix, texture("${drawing.name}_mask"), data, before, 1.0, Script.smooth(front * 2.0) * alpha)
        }
        picture(matrix, texture("${drawing.name}_front"), data, before, color, alpha)
        lines(matrix, drawing.front, before, front, boil, alpha, false)
        lines(matrix, drawing.red, before, reveal.red.at(s), boil, alpha * red, true)
        RenderSystem.enableCull()
        RenderSystem.disableBlend()
    }

    /** A color picture swept in from its top left as [color] goes from 0 to 1. */
    private fun picture(matrix: Matrix4f, id: Identifier, data: Chalk.Data, place: Chalk.Place, color: Double, alpha: Double) {
        if (color <= 0.0 || alpha <= 0.004) return
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram)
        // Smoothed: the pictures are not shown at their own size, and the hatching would shimmer otherwise.
        MinecraftClient.getInstance().textureManager.getTexture(id).setFilter(true, false)
        RenderSystem.setShaderTexture(0, id)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val buffer = Tessellator.getInstance().buffer
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR)
        fun corner(i: Int, j: Int) {
            val u = i.toDouble() / GRID_X
            val v = j.toDouble() / GRID_Y
            val swept = ((color * 1.25 - (u * 0.35 + v * 0.65)) / 0.2).coerceIn(0.0, 1.0)
            buffer.vertex(matrix, (place.left + u * data.width * place.scale).toFloat(), (place.top + v * data.height * place.scale).toFloat(), 0f)
                .texture(u.toFloat(), v.toFloat())
                .color(1f, 1f, 1f, (swept * alpha).toFloat().coerceIn(0f, 1f))
                .next()
        }
        for (i in 0 until GRID_X) {
            for (j in 0 until GRID_Y) {
                corner(i, j)
                corner(i, j + 1)
                corner(i + 1, j + 1)
                corner(i + 1, j)
            }
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end())
    }

    private fun lines(matrix: Matrix4f, layer: Chalk.Layer, place: Chalk.Place, progress: Double, boil: Int, alpha: Double, red: Boolean) {
        if (progress <= 0.0 || alpha <= 0.004 || layer.isEmpty) return
        RenderSystem.setShader(GameRenderer::getPositionColorProgram)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val buffer = Tessellator.getInstance().buffer
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR)
        val r = if (red) 0.84f else CHALK_R
        val g = if (red) 0.24f else CHALK_G
        val b = if (red) 0.19f else CHALK_B
        var piece = 0
        layer.trace(progress) { x0, y0, x1, y1, stroke, length ->
            val seed = boil * 1.9 + stroke * 0.7
            // The chalk's grain: no two pieces lay down the same.
            val grain = (0.72 + 0.28 * Chalk.hashed(piece++, 5)).toFloat()
            val core = when {
                red -> RED_CORE
                length < DETAIL -> CORE * 0.75f
                else -> CORE
            }
            segment(buffer, matrix, place, x0, y0, x1, y1, seed, 1.3, core, EDGE, r, g, b, alpha.toFloat() * grain)
            if (!red && length > TWICE_OVER) {
                segment(buffer, matrix, place, x0, y0, x1, y1, boil * 1.9 + stroke * 2.9 + 3.0, 2.6, 0.08f, EDGE, r, g, b, alpha.toFloat() * grain * 0.35f)
            }
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end())
    }

    /** A piece of a stroke: a solid middle and two edges that fade. */
    private fun segment(
        buffer: BufferBuilder, matrix: Matrix4f, place: Chalk.Place, x0: Float, y0: Float, x1: Float, y1: Float,
        seed: Double, shake: Double, core: Float, edge: Float, r: Float, g: Float, b: Float, alpha: Float,
    ) {
        val ax = (place.left + (x0 + Chalk.wobbleX(x0, y0, seed, shake)) * place.scale).toFloat()
        val ay = (place.top + (y0 + Chalk.wobbleY(x0, y0, seed, shake)) * place.scale).toFloat()
        val bx = (place.left + (x1 + Chalk.wobbleX(x1, y1, seed, shake)) * place.scale).toFloat()
        val by = (place.top + (y1 + Chalk.wobbleY(x1, y1, seed, shake)) * place.scale).toFloat()
        val long = hypot(bx - ax, by - ay)
        if (long < 1e-3f) return
        val nx = -(by - ay) / long
        val ny = (bx - ax) / long

        fun strip(from: Float, to: Float, alphaFrom: Float, alphaTo: Float) {
            buffer.vertex(matrix, ax + nx * from, ay + ny * from, 0f).color(r, g, b, alphaFrom).next()
            buffer.vertex(matrix, ax + nx * to, ay + ny * to, 0f).color(r, g, b, alphaTo).next()
            buffer.vertex(matrix, bx + nx * to, by + ny * to, 0f).color(r, g, b, alphaTo).next()
            buffer.vertex(matrix, bx + nx * from, by + ny * from, 0f).color(r, g, b, alphaFrom).next()
        }
        val a = alpha.coerceIn(0f, 1f)
        strip(-core - edge, -core, 0f, a)
        strip(-core, core, a, a)
        strip(core, core + edge, a, 0f)
    }

    /** Loose motes of chalk, each a small square at (x, y) with its own strength. */
    fun motes(context: DrawContext, count: Int, mote: (Int) -> Triple<Double, Double, Double>, half: Float = 0.45f) {
        context.draw()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        RenderSystem.setShader(GameRenderer::getPositionColorProgram)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val matrix = context.matrices.peek().positionMatrix
        val buffer = Tessellator.getInstance().buffer
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR)
        for (i in 0 until count) {
            val (px, py, strength) = mote(i)
            val a = strength.toFloat().coerceIn(0f, 1f)
            val x = px.toFloat()
            val y = py.toFloat()
            buffer.vertex(matrix, x - half, y - half, 0f).color(CHALK_R, CHALK_G, CHALK_B, a).next()
            buffer.vertex(matrix, x - half, y + half, 0f).color(CHALK_R, CHALK_G, CHALK_B, a).next()
            buffer.vertex(matrix, x + half, y + half, 0f).color(CHALK_R, CHALK_G, CHALK_B, a).next()
            buffer.vertex(matrix, x + half, y - half, 0f).color(CHALK_R, CHALK_G, CHALK_B, a).next()
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end())
        RenderSystem.enableCull()
        RenderSystem.disableBlend()
    }

    /** A faint warm light on the black behind a drawing, round (x, y), [wide] by [high] each way. */
    fun light(context: DrawContext, x: Double, y: Double, wide: Double, high: Double, alpha: Double) {
        if (alpha <= 0.004) return
        context.draw()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        RenderSystem.setShader(GameRenderer::getPositionColorProgram)
        val matrix = context.matrices.peek().positionMatrix
        val buffer = Tessellator.getInstance().buffer
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR)
        fun corner(ring: Int, spoke: Int) {
            val k = ring.toDouble() / LIGHT_RINGS
            val angle = spoke * Math.PI * 2 / LIGHT_SPOKES
            val a = (alpha * LIGHT_ALPHA * Math.pow(1.0 - k, 1.6)).toFloat()
            buffer.vertex(matrix, (x + kotlin.math.cos(angle) * wide * k).toFloat(), (y + sin(angle) * high * k).toFloat(), 0f)
                .color(1f, 0.95f, 0.85f, a).next()
        }
        for (ring in 0 until LIGHT_RINGS) {
            for (spoke in 0 until LIGHT_SPOKES) {
                corner(ring, spoke)
                corner(ring + 1, spoke)
                corner(ring + 1, spoke + 1)
                corner(ring, spoke + 1)
            }
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end())
        RenderSystem.enableCull()
        RenderSystem.disableBlend()
    }

    private const val LIGHT_RINGS = 6
    private const val LIGHT_SPOKES = 32
    private const val LIGHT_ALPHA = 0.085
}
