package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.platform.DockDirectorEntity
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.render.VertexConsumer
import net.minecraft.client.render.VertexConsumerProvider
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.util.Identifier
import software.bernie.geckolib.cache.`object`.BakedGeoModel
import software.bernie.geckolib.model.GeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer

/**
 * Draws Chapter 2 Level 4's Director with GeckoLib from `geo/entity/dock_director.geo.json`, `animations/entity/dock_director.animation.json` and
 * `textures/entity/dock_director[_n].png` (all made by `tools/entity/chapter2/dock_director.py`): the texture is the one with as many cracks in the
 * mask as containers have struck him.
 */
class DockDirectorRenderer(context: EntityRendererFactory.Context) : GeoEntityRenderer<DockDirectorEntity>(context, DockDirectorModel()) {
    init {
        shadowRadius = 0.5f
    }

    /** The saw for the crane's fight, the wrench for his return: one bone of the two is drawn. */
    override fun preRender(
        matrices: MatrixStack, animatable: DockDirectorEntity, model: BakedGeoModel, bufferSource: VertexConsumerProvider?, buffer: VertexConsumer?,
        isReRender: Boolean, partialTick: Float, packedLight: Int, packedOverlay: Int, red: Float, green: Float, blue: Float, alpha: Float,
    ) {
        model.getBone("saw").ifPresent { it.isHidden = animatable.wrench }
        model.getBone("wrench").ifPresent { it.isHidden = !animatable.wrench }
        super.preRender(matrices, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha)
    }
}

private class DockDirectorModel : GeoModel<DockDirectorEntity>() {

    override fun getModelResource(animatable: DockDirectorEntity): Identifier = MODEL

    override fun getTextureResource(animatable: DockDirectorEntity): Identifier = TEXTURES[animatable.cracks.coerceIn(0, TEXTURES.lastIndex)]

    override fun getAnimationResource(animatable: DockDirectorEntity): Identifier = ANIMATION

    private companion object {
        val MODEL = Identifier(EveryTunnel.MOD_ID, "geo/entity/dock_director.geo.json")
        val ANIMATION = Identifier(EveryTunnel.MOD_ID, "animations/entity/dock_director.animation.json")
        val TEXTURES = listOf("dock_director", "dock_director_1", "dock_director_2", "dock_director_3").map { Identifier(EveryTunnel.MOD_ID, "textures/entity/$it.png") }
    }
}
