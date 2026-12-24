package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level1.client.ObjectiveHud
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Objectives
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.client.cutscene.CutsceneView
import net.minecraft.client.MinecraftClient
import net.minecraft.text.Text

/**
 * The objective panel of Chapter 2's Level 4: Level 1's ([ObjectiveHud]) showing the next step of the Loading Dock ([Ch2L4Objectives], from the player's
 * counters, which the server sends with their progress). Hidden in a cinematic and while the HUD is hidden (F1). Its text is in the lang files
 * (`every_tunnel.ch2.l4.objective.*`; a step with a count has `<key>.count` as its template).
 */
object Ch2L4ObjectivePanel {

    private val hud = ObjectiveHud(Ch2L4Objectives.TITLE_KEY, ::current)

    fun register() = hud.register()

    private fun current(): ObjectiveHud.Shown? {
        val client = MinecraftClient.getInstance()
        val player = client.player ?: return null
        if (client.options.hudHidden || CutsceneView.active() || !Ch2Progress.ch2L4Active(player)) return null
        val objective = Ch2L4Objectives.of(Ch2Progress.ch2L4State(player), Ch2Progress.ch2L4Counters(player)) ?: return null
        val text = if (objective.total > 0) Text.translatable("every_tunnel.ch2.l4.objective.count", Text.translatable(objective.key), objective.done, objective.total)
        else Text.translatable(objective.key)
        return ObjectiveHud.Shown(objective.key, text)
    }
}
