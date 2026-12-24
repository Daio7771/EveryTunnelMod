package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.platform.SurvivorEntity
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.VertexConsumerProvider
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.math.MathHelper
import net.minecraft.util.math.RotationAxis
import software.bernie.geckolib.cache.`object`.BakedGeoModel
import software.bernie.geckolib.core.animation.AnimationState
import software.bernie.geckolib.model.GeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Draws a survivor of Level 4's corridor with GeckoLib (`geo/entity/survivor.geo.json`, made by `tools/entity/chapter2/survivor.py`): the Pale man's
 * body, black, in what is left of work clothes, its purple eyes glowing. Its head follows the player's eyes; the one with the sign shows it, with the
 * words in the game's language.
 */
class SurvivorRenderer(context: EntityRendererFactory.Context) : GeoEntityRenderer<SurvivorEntity>(context, SurvivorModel()) {

    init {
        shadowRadius = 0.4f
        addRenderLayer(AutoGlowingGeoLayer(this))
    }

    override fun preRender(
        matrices: MatrixStack, animatable: SurvivorEntity, model: BakedGeoModel, bufferSource: VertexConsumerProvider?,
        buffer: net.minecraft.client.render.VertexConsumer?, isReRender: Boolean, partialTick: Float, packedLight: Int, packedOverlay: Int,
        red: Float, green: Float, blue: Float, alpha: Float,
    ) {
        model.getBone("sign").ifPresent { it.isHidden = !animatable.sign }
        super.preRender(matrices, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha)
    }

    /** It is no living entity, so GeckoLib does not turn it by itself. */
    override fun applyRotations(animatable: SurvivorEntity, poseStack: MatrixStack, ageInTicks: Float, rotationYaw: Float, partialTick: Float) {
        super.applyRotations(animatable, poseStack, ageInTicks, animatable.yaw, partialTick)
    }

    override fun render(entity: SurvivorEntity, entityYaw: Float, partialTick: Float, matrices: MatrixStack, buffers: VertexConsumerProvider, light: Int) {
        matrices.push()
        matrices.scale(entity.size, entity.size, entity.size) // round its feet
        super.render(entity, entityYaw, partialTick, matrices, buffers, light)
        matrices.pop()
        if (!entity.sign) return
        val words = Text.translatable("every_tunnel.ch2.l4.survivor.sign")
        val textRenderer = MinecraftClient.getInstance().textRenderer
        val width = textRenderer.getWidth(words).coerceAtLeast(1)
        val scale = min(0.022f, BOARD_TEXT_WIDTH / width)
        matrices.push()
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-entity.yaw))
        matrices.translate(0.0, BOARD_HEIGHT, BOARD_FRONT)
        matrices.scale(scale, -scale, scale)
        textRenderer.draw(
            words, -width / 2f, -4f, INK, false, matrices.peek().positionMatrix, buffers,
            net.minecraft.client.font.TextRenderer.TextLayerType.POLYGON_OFFSET, 0, light,
        )
        matrices.pop()
    }

    private companion object {
        /** The board's middle height and its front face, and how wide the words may be (blocks); as the model's `sign` bone. */
        const val BOARD_HEIGHT = 18.5 / 16.0
        const val BOARD_FRONT = 16.1 / 16.0
        const val BOARD_TEXT_WIDTH = 0.78f
        const val INK = 0xFF2A0D0D.toInt()
    }
}

private class SurvivorModel : GeoModel<SurvivorEntity>() {

    override fun getModelResource(animatable: SurvivorEntity): Identifier = MODEL

    override fun getTextureResource(animatable: SurvivorEntity): Identifier = TEXTURES[animatable.variant.coerceIn(0, TEXTURES.lastIndex)]

    override fun getAnimationResource(animatable: SurvivorEntity): Identifier = ANIMATION

    /** The head turns to the player's eyes, as far as a neck goes. */
    override fun setCustomAnimations(animatable: SurvivorEntity, instanceId: Long, animationState: AnimationState<SurvivorEntity>) {
        val head = animationProcessor.getBone("head") ?: return
        val eyes = MinecraftClient.getInstance().player?.getCameraPosVec(animationState.partialTick) ?: return
        val dx = eyes.x - animatable.x
        val dz = eyes.z - animatable.z
        val towards = Math.toDegrees(atan2(-dx, dz)).toFloat()
        val yaw = MathHelper.clamp(MathHelper.wrapDegrees(towards - animatable.yaw), -HEAD_TURN, HEAD_TURN)
        val pitch = MathHelper.clamp(Math.toDegrees(atan2(eyes.y - (animatable.y + FACE_HEIGHT * animatable.size), hypot(dx, dz))).toFloat(), -HEAD_TILT, HEAD_TILT)
        head.rotY = -yaw * MathHelper.RADIANS_PER_DEGREE
        head.rotX = (pitch + NECK_DROOP) * MathHelper.RADIANS_PER_DEGREE
    }

    private companion object {
        val MODEL = Identifier(EveryTunnel.MOD_ID, "geo/entity/survivor.geo.json")
        val ANIMATION = Identifier(EveryTunnel.MOD_ID, "animations/entity/survivor.animation.json")
        val TEXTURES = listOf("survivor_0", "survivor_1", "survivor_2").map { Identifier(EveryTunnel.MOD_ID, "textures/entity/$it.png") }

        const val HEAD_TURN = 80f
        const val HEAD_TILT = 35f
        /** The model's back and neck lean this far forwards; the head lifts by it to look level. */
        const val NECK_DROOP = 53f
        const val FACE_HEIGHT = 2.45
    }
}
