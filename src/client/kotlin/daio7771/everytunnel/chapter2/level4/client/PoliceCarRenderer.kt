package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.platform.PoliceCarEntity
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.util.Identifier
import net.minecraft.util.math.MathHelper
import software.bernie.geckolib.core.animation.AnimationState
import software.bernie.geckolib.model.GeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer

/**
 * Draws a patrol car with GeckoLib (`geo/entity/police_car.geo.json`, made by `tools/entity/chapter2/police_car.py`): the model turns,
 * swings and flashes the bones as [PoliceCarEntity] says; its light bar and lamps glow.
 */
class PoliceCarRenderer(context: EntityRendererFactory.Context) : GeoEntityRenderer<PoliceCarEntity>(context, PoliceCarModel()) {

    init {
        shadowRadius = 1.4f
        addRenderLayer(AutoGlowingGeoLayer(this))
    }

    /** It is no living entity, so GeckoLib does not turn it by itself. */
    override fun applyRotations(animatable: PoliceCarEntity, poseStack: MatrixStack, ageInTicks: Float, rotationYaw: Float, partialTick: Float) {
        super.applyRotations(animatable, poseStack, ageInTicks, MathHelper.lerpAngleDegrees(partialTick, animatable.prevYaw, animatable.yaw), partialTick)
    }
}

private class PoliceCarModel : GeoModel<PoliceCarEntity>() {

    override fun getModelResource(animatable: PoliceCarEntity): Identifier = MODEL

    override fun getTextureResource(animatable: PoliceCarEntity): Identifier = TEXTURE

    override fun getAnimationResource(animatable: PoliceCarEntity): Identifier = ANIMATION

    override fun setCustomAnimations(animatable: PoliceCarEntity, instanceId: Long, animationState: AnimationState<PoliceCarEntity>) {
        val delta = animationState.partialTick
        val spin = animatable.wheelSpin(delta)
        for (name in WHEELS) animationProcessor.getBone(name)?.let { it.rotX = -spin }
        // Outwards from the driver's side.
        animationProcessor.getBone("door_front_left")?.let { it.rotY = -DOOR_SWING * animatable.frontOpen(delta) }
        animationProcessor.getBone("door_rear_left")?.let { it.rotY = -DOOR_SWING * animatable.rearOpen(delta) }
        // The bar: red and blue in turns.
        val redTurn = (animatable.age / FLASH_TICKS) % 2 == 0
        animationProcessor.getBone("light_red")?.isHidden = !(animatable.lights && redTurn)
        animationProcessor.getBone("light_blue")?.isHidden = !(animatable.lights && !redTurn)
    }

    private companion object {
        val MODEL = Identifier(EveryTunnel.MOD_ID, "geo/entity/police_car.geo.json")
        val TEXTURE = Identifier(EveryTunnel.MOD_ID, "textures/entity/police_car.png")
        val ANIMATION = Identifier(EveryTunnel.MOD_ID, "animations/entity/police_car.animation.json")
        val WHEELS = listOf("wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr")
        const val DOOR_SWING = 62f * MathHelper.RADIANS_PER_DEGREE
        const val FLASH_TICKS = 5
    }
}
