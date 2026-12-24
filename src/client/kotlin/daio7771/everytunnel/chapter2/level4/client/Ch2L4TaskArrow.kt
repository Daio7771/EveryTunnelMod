package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level1.client.TaskArrow
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Guide
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4DataLoader
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.client.cutscene.CutsceneView
import daio7771.everytunnel.common.core.level.Position
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.MinecraftClient

/**
 * The guide arrow of Chapter 2's Level 4: Level 1's blue arrow ([TaskArrow.drawAt]) over the next thing to do on the Loading Dock
 * ([Ch2L4Guide.targets]: the fuses, the fuse box, the recorder, the leaks and the crane's panel, the stairs once the bunker is open), for a player who does
 * not know the dock. Hidden within [Ch2L4Guide.HIDE_WITHIN] of the target, in a cinematic, with the HUD hidden (F1) and below ground (the bunker).
 */
object Ch2L4TaskArrow {

    fun register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(::render)
    }

    private fun render(context: WorldRenderContext) {
        val client = MinecraftClient.getInstance()
        val player = client.player ?: return
        if (client.options.hudHidden || CutsceneView.active() || !Ch2Progress.ch2L4Active(player)) return
        val anchors = Ch2L4DataLoader.data.anchors
        val ground = anchors.point("stairs_top")?.position?.y ?: return
        val counters = Ch2Progress.ch2L4Counters(player)
        val radio = Ch2L4Guide.radioHint(counters) != 0
        if (!radio && player.y < ground - 1.0) return
        val targets = Ch2L4Guide.targets(counters) { anchors.point(it)?.position }
        val from = Position(player.x, player.eyeY, player.z)
        val target = Ch2L4Guide.nearest(targets, from) ?: return
        if (!radio && Ch2L4Guide.hidden(target, from)) return
        TaskArrow.drawAt(context, target)
    }
}
