package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.platform.PaleMan14Entity
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.client.render.entity.EntityRendererFactory
import net.minecraft.util.Identifier
import software.bernie.geckolib.model.DefaultedEntityGeoModel
import software.bernie.geckolib.renderer.GeoEntityRenderer
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer

/**
 * Draws Pale Man 14 with GeckoLib (`geo/entity/pale_man_14.geo.json`, made by `tools/entity/chapter2/pale_man_14.py`), larger than any Pale man; his
 * eyes and the gem on his back glow, so the gem reads from across the studio.
 */
class PaleMan14Renderer(context: EntityRendererFactory.Context) :
    GeoEntityRenderer<PaleMan14Entity>(context, DefaultedEntityGeoModel(Identifier(EveryTunnel.MOD_ID, "pale_man_14"))) {

    init {
        shadowRadius = 1.0f
        withScale(SCALE)
        addRenderLayer(AutoGlowingGeoLayer(this))
    }

    private companion object {
        const val SCALE = 1.3f
    }
}
