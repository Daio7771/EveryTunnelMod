package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level2.platform.ObservantGuardEntity
import daio7771.everytunnel.chapter2.level3.core.ArchiveGarages
import daio7771.everytunnel.chapter2.level3.core.Ch2L3GarageGuard
import daio7771.everytunnel.chapter2.level3.core.Ch2L3GarageHunters
import daio7771.everytunnel.chapter2.level3.core.Ch2L3GarageScientist
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.prologue.platform.ScientistEntity
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DistortionHooks
import daio7771.everytunnel.common.platform.LightMode
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.entity.Entity
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import java.util.UUID

/**
 * What happens in the later garages (F7.5c, F7.5d, `level.json` `garages`): the tesseract's halls are no longer quite what they were. Each event happens once
 * a game's attempt (a death, or CONTINUE, puts it back: [Ch2L3.onStart]) and begins when the player walks into its hall's zone, so that nothing stands in a
 * hall the player is not near:
 * - **Garage 5, the hunters** ([hunters]): three small black hunters ([DistortionHooks.putIn], Level 2's mechanism) appear at the far end of the hall
 *   and run at the player, who is told to them for as long as they are in the hall. They do no harm: reaching the player they ignore them
 *   ([daio7771.everytunnel.common.platform.HunterEntity.ignoresOnContact]) and wander.
 * - **Garage 6, the scientist** ([scientist]): he stands at the far end with his back turned. When the player comes within `triggerDistance` of him every lamp of
 *   the hall goes out for `blackoutSeconds` and he is gone when they come on again.
 * - **Garage 7, the window** ([guard]): behind the glass, in a sealed cell, the broken Observant Guard ([ObservantGuardEntity.display]) stands still, staring
 *   into the hall. It does nothing else.
 *
 * The entities are never saved; the state here (what has happened, who stands where) is the server's and is forgotten when the server stops. Singleplayer
 * game: the first player to walk into a hall begins its event. Server thread only.
 */
object Ch2L3Garages {

    /** The level id the hunters are put in under ([DistortionHooks.discard] takes them away). */
    const val LEVEL_ID = "chapter2_level3_garages"

    /** The scientist's scene. */
    private enum class Scene { WAITING, STANDING, DARK, DONE }

    private var huntersOut = false
    private var scene = Scene.WAITING
    private var scientist: UUID? = null
    private var darkLeft = 0
    private var guard: UUID? = null

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Told whenever the level is (re)started for a player (a death's restart, CONTINUE, the first time): every event is put back.
        Ch2L3.onStart { player, _ -> reset(player.server) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            huntersOut = false
            scene = Scene.WAITING
            scientist = null
            guard = null
            darkLeft = 0
        }
    }

    /** Every event is as it was before anyone came: the hunters, the scientist and the Guard gone, the scientist's hall lit as `level.json` says. */
    private fun reset(server: MinecraftServer) {
        huntersOut = false
        scene = Scene.WAITING
        darkLeft = 0
        val world = Ch2L3Objects.levelWorld(server)
        if (world != null) {
            DistortionHooks.discard(world, LEVEL_ID)
            entity(world, scientist)?.discard()
            strayGuards(world).forEach { it.discard() }
            data.level.garages.scientist?.let { relight(world, it) }
        }
        scientist = null
        guard = null
    }

    // --- the clock -------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        val rules = data.level.garages
        if (rules.isEmpty) return
        val players = server.playerManager.playerList.filter {
            Ch2L3Objects.canAct(it) && it.serverWorld.registryKey.value.toString() == data.anchors.dimension
        }
        if (players.isEmpty()) return
        val world = Ch2L3Objects.levelWorld(server) ?: return
        rules.hunters?.let { tickHunters(world, players, it, server.ticks.toLong()) }
        rules.scientist?.let { tickScientist(world, players, it) }
        rules.guard?.let { tickGuard(world, players, it) }
    }

    private fun inZone(player: ServerPlayerEntity, zone: String): Boolean = data.anchors.zone(zone)?.box?.contains(player.x, player.y, player.z) == true

    private fun entity(world: ServerWorld, id: UUID?): Entity? = id?.let { world.getEntity(it) }

    // --- garage 5: the hunters ----------------------------------------------------------------------

    private fun tickHunters(world: ServerWorld, players: List<ServerPlayerEntity>, rules: Ch2L3GarageHunters, now: Long) {
        for (player in players) {
            if (!inZone(player, rules.zone)) continue
            if (!huntersOut) {
                val anchor = data.anchors.point(rules.anchor) ?: return
                DistortionHooks.putIn(world, DistortionHooks.HUNTERS_TAG, anchor.position, anchor.yaw, LEVEL_ID, ignoresOnContact = true)
                huntersOut = true
                EveryTunnel.LOGGER.info("Chapter 2 Level 3: the hunters of garage 5 appear for {}", player.gameProfile.name)
            }
            // Told where the player is while they are in the hall: they run at them from the far end (they would not see them from there).
            DistortionHooks.mark(player, now)
        }
    }

    // --- garage 6: the scientist ---------------------------------------------------------------------

    private fun tickScientist(world: ServerWorld, players: List<ServerPlayerEntity>, rules: Ch2L3GarageScientist) {
        when (scene) {
            Scene.WAITING -> {
                if (players.none { inZone(it, rules.zone) }) return
                val anchor = data.anchors.point(rules.anchor) ?: return
                val man = Ch2Entities.SCIENTIST.create(world) ?: return
                man.refreshPositionAndAngles(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw, 0f)
                man.headYaw = anchor.yaw
                man.bodyYaw = anchor.yaw
                man.stage = ScientistEntity.WORKING
                if (!world.spawnEntity(man)) return
                scientist = man.uuid
                scene = Scene.STANDING
            }
            Scene.STANDING -> {
                val man = entity(world, scientist)
                if (man == null) {
                    // Gone with its chunk: put back when a player is in the hall again.
                    scientist = null
                    scene = Scene.WAITING
                    return
                }
                val near = players.any { inZone(it, rules.zone) && ArchiveGarages.scientistTriggered(rules, ArchiveGarages.distance(it.x, it.z, man.x, man.z)) }
                if (!near) return
                man.discard()
                scientist = null
                Ch2L3Build.zoneLights(world, rules.zone, LightMode.OFF)
                darkLeft = ArchiveGarages.blackoutTicks(rules)
                scene = Scene.DARK
                EveryTunnel.LOGGER.info("Chapter 2 Level 3: the lamps of garage 6 go out and the scientist with them")
            }
            Scene.DARK -> {
                if (--darkLeft > 0) return
                relight(world, rules)
                scene = Scene.DONE
            }
            Scene.DONE -> Unit
        }
    }

    /** The scientist's hall's lamps as `level.json`'s `lights` say (on if it does not name it). */
    private fun relight(world: ServerWorld, rules: Ch2L3GarageScientist) {
        val mode = data.level.lights[rules.zone]?.let { name -> LightMode.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } } ?: LightMode.ON
        Ch2L3Build.zoneLights(world, rules.zone, mode)
    }

    // --- garage 7: the window ------------------------------------------------------------------------

    private fun tickGuard(world: ServerWorld, players: List<ServerPlayerEntity>, rules: Ch2L3GarageGuard) {
        // Put in its cell once a player is in the hall, and left there (put back if its chunk lost it): it never moves.
        if (entity(world, guard) is ObservantGuardEntity) return
        put(world, players, rules)
    }

    /** The Guard put in its cell once a player is in the hall (null: nobody is, or it cannot be); any other there was is taken away first. */
    private fun put(world: ServerWorld, players: List<ServerPlayerEntity>, rules: Ch2L3GarageGuard): ObservantGuardEntity? {
        if (players.none { inZone(it, rules.zone) }) return null
        val anchor = data.anchors.point(rules.anchor) ?: return null
        strayGuards(world).forEach { it.discard() }
        val made = Ch2Entities.OBSERVANT_GUARD.create(world) ?: return null
        made.display = true
        made.anim = ObservantGuardEntity.Anim.STILL
        made.setAiDisabled(true) // belt and braces with `display`: nothing about it ever moves, not even a nudge
        made.refreshPositionAndAngles(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw, 0f)
        made.headYaw = anchor.yaw
        made.bodyYaw = anchor.yaw
        if (!world.spawnEntity(made)) return null
        guard = made.uuid
        return made
    }

    /** The window's Guards there are in [world], whoever made them: only one stands behind the glass. */
    private fun strayGuards(world: ServerWorld): List<ObservantGuardEntity> =
        world.iterateEntities().filterIsInstance<ObservantGuardEntity>().filter { it.display }.toList()
}
