package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.UnknownGuardWatch
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld

/**
 * The Unknown Guard easter egg in the world (F5.5): the first time a game's level starts the dice are rolled once (`unknownGuard.chance`, 1 in 6) and
 * remembered in the player's counter [COUNTER]; if it came up, the guard is put at `unknownGuard.anchor` whenever the level starts (a death, CONTINUE)
 * until a player has seen it vanish ([seen]). Every start takes the guard there was away first. Server thread only.
 */
object UnknownGuards {

    /** The player's counter: 0 not rolled yet, 1 it is there this game, 2 it is not, 3 it has been seen (and is gone for good). */
    const val COUNTER = "unknown_guard"
    private const val ROLLED_IN = 1
    private const val ROLLED_OUT = 2
    private const val SEEN = 3

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        Ch2L3.onStart { player, _ -> Ch2L3Objects.levelWorld(player.server)?.let { start(it, player) } }
    }

    /** The level starts for [player]: rolls the dice if this game has not, then puts the guard or takes it away. */
    private fun start(world: ServerWorld, player: ServerPlayerEntity) {
        clear(world)
        val rules = data.level.unknownGuard
        var state = Ch2Progress.ch2L3Counter(player, COUNTER)
        if (state == 0) {
            val roll = world.random.nextDouble()
            state = if (UnknownGuardWatch.appears(roll, rules)) ROLLED_IN else ROLLED_OUT
            Ch2Progress.setCh2L3Counter(player, COUNTER, state)
            EveryTunnel.LOGGER.info("Chapter 2 Level 3: Unknown Guard dice {} against {}: {}", "%.3f".format(roll), "%.3f".format(rules.chance), if (state == ROLLED_IN) "it is there" else "not this game")
        }
        if (state == ROLLED_IN) put(world)
    }

    /** [player] saw it vanish: it does not come back this game. */
    fun seen(player: ServerPlayerEntity) {
        Ch2Progress.setCh2L3Counter(player, COUNTER, SEEN)
    }

    /** The guard of [world]'s level, if there is one. */
    fun all(world: ServerWorld): List<UnknownGuardEntity> =
        world.getEntitiesByType(Ch2Entities.UNKNOWN_GUARD) { true }

    /** Takes the guard there was away and puts one at its anchor; false if the anchor is missing or the world refuses it. */
    fun put(world: ServerWorld): Boolean {
        clear(world)
        val anchor = data.anchors.point(data.level.unknownGuard.anchor) ?: return false
        val guard = UnknownGuardEntity(Ch2Entities.UNKNOWN_GUARD, world)
        guard.refreshPositionAndAngles(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw, 0f)
        guard.headYaw = anchor.yaw
        guard.bodyYaw = anchor.yaw
        val put = world.spawnEntity(guard)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: Unknown Guard {}", if (put) "put at its anchor" else "NOT put (the world refused it)")
        return put
    }

    fun clear(world: ServerWorld) {
        all(world).forEach { it.discard() }
    }

    /** One line for the developer command. */
    fun describe(world: ServerWorld): List<String> {
        val list = all(world)
        if (list.isEmpty()) return listOf("The Unknown Guard is not there.")
        return list.map { "The Unknown Guard is at (${it.blockX}, ${it.blockY}, ${it.blockZ})." }
    }
}
