package daio7771.everytunnel.common.client

import daio7771.everytunnel.common.EveryTunnel
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.client.tutorial.TutorialStep

/**
 * Turns Minecraft's own tutorial ("punch a tree", "open your inventory"...) off: it has nothing to teach in the mod's map, and its
 * pop-ups get in the player's way. As the client starts, if the game's options still have a tutorial step left, it is set to none and
 * saved (`tutorialStep:none` in `options.txt`), as finishing the tutorial would. The option is the game's own, so the tutorial stays
 * off in vanilla worlds too.
 */
object VanillaTutorial {

    fun register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(::turnOff)
    }

    private fun turnOff(client: MinecraftClient) {
        val step = client.options.tutorialStep
        if (step == TutorialStep.NONE) return
        client.tutorialManager.setStep(TutorialStep.NONE)
        EveryTunnel.LOGGER.info("Minecraft's tutorial was turned off (it was at {})", step)
    }
}
