package daio7771.everytunnel.chapter2.level3.client

import daio7771.everytunnel.chapter2.level3.platform.UnknownGuardEntity
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.client.render.EyesGlowLayer
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.util.Identifier
import software.bernie.geckolib.model.DefaultedEntityGeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer

/**
 * Draws the Unknown Guard (the F5.5 easter egg) with GeckoLib from `geo/entity/unknown_guard.geo.json`, `animations/entity/unknown_guard.animation.json`
 * and `textures/entity/unknown_guard.png` (all made by `tools/entity/chapter2/unknown_guard.py`), with its eyes and grin glowing from
 * `unknown_guard_glowmask.png` ([EyesGlowLayer]).
 */
class UnknownGuardRenderer(context: EntityRendererFactory.Context) :
    GeoEntityRenderer<UnknownGuardEntity>(context, DefaultedEntityGeoModel(Identifier(EveryTunnel.MOD_ID, "unknown_guard"))) {

    init {
        shadowRadius = 0.0f
        addRenderLayer(EyesGlowLayer(this))
    }
}
