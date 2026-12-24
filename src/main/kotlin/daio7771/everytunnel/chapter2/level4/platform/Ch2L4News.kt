package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import net.minecraft.server.network.ServerPlayerEntity

/** The game's ending, part 2: the newspapers (`core.Ch2L4NewsScript`, drawn by `client.Ch2L4NewsView`), right after the scene outside. */
object Ch2L4News {

    private val part = Ch2L4EndingPart(
        Ch2L4Tasks.NEWS, { Ch2L4NewsScript.timeline() }, Ch2L4Tasks.ARREST,
        waitsFor = { Ch2L4Exit.SCENE.running },
    ) { Ch2L4Origins.begin(it) }

    val SCENE: Ch2L2GuardScene get() = part.scene

    fun register() = part.register()

    fun begin(player: ServerPlayerEntity) = part.begin(player)
}
