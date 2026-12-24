package daio7771.everytunnel.chapter2.level1.client

import daio7771.everytunnel.chapter2.level1.core.Ch2L1Objectives

/**
 * The objective panel of Chapter 2's Level 1: [ObjectiveHud] showing the objective of the player's state ([Ch2L1Objectives]; the client moves it on from the
 * player's counters, [Ch2L1Client.objectiveKey]). Nothing is drawn outside the level, nor in a state with no objective (a cinematic hides the whole HUD anyway).
 * Its text is in the lang files (`every_tunnel.ch2.l1.objective.*`).
 */
object ObjectivePanel {

    private val hud = ObjectiveHud(Ch2L1Objectives.TITLE_KEY) {
        Ch2L1Client.objectiveKey()?.let { ObjectiveHud.Shown(it, Ch2L1Client.objectiveText(it)) }
    }

    fun register() = hud.register()
}
