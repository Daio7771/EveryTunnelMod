package daio7771.everytunnel.chapter2.level3.client

import daio7771.everytunnel.chapter2.level3.platform.ArchiveHunterEntity
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.client.render.EyesGlowLayer
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.util.Identifier
import software.bernie.geckolib.model.DefaultedEntityGeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer

/**
 * Draws the Archivist (an Archives hunter, F5.5) with GeckoLib from `geo/entity/archive_hunter.geo.json`, `animations/entity/archive_hunter.animation.json`
 * and `textures/entity/archive_hunter.png` (all made by `tools/entity/chapter2/archive_hunter.py` from the user's sketch), with the lens of its
 * headlamp glowing from `archive_hunter_glowmask.png` ([EyesGlowLayer]).
 */
class ArchiveHunterRenderer(context: EntityRendererFactory.Context) :
    GeoEntityRenderer<ArchiveHunterEntity>(context, DefaultedEntityGeoModel(Identifier(EveryTunnel.MOD_ID, "archive_hunter"))) {

    init {
        shadowRadius = 0.5f
        addRenderLayer(EyesGlowLayer(this))
    }
}
