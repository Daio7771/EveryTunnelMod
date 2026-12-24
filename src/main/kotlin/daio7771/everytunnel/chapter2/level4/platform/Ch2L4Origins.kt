package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import net.minecraft.server.network.ServerPlayerEntity

/** The game's ending, part 3: Masterface's broadcast (`core.Ch2L4OriginsScript`, drawn by `client.Ch2L4OriginsView`), after the newspapers. */
object Ch2L4Origins {

    private val part = Ch2L4EndingPart(
        Ch2L4Tasks.ORIGINS, { Ch2L4OriginsScript.timeline() }, Ch2L4Tasks.NEWS,
        waitsFor = { Ch2L4News.SCENE.running },
    ) { Ch2L4Credits.begin(it) }

    val SCENE: Ch2L2GuardScene get() = part.scene

    fun register() = part.register()

    fun begin(player: ServerPlayerEntity) = part.begin(player)
}
